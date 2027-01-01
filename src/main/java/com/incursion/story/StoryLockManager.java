package com.incursion.story;

import com.incursion.combat.RecruitmentDirector;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Enforces Story-Mode campaign rules (player-friendly):
 * - Auto-launches the Full Netherite Prologue Cutscene on fresh world entry
 * - Keeps players in SURVIVAL mode so they can mine/climb out of caves & place blocks freely
 * - Forces KEEP_INVENTORY = true across every dimension so deaths never wipe story gear
 * - Allows instant punch-shattering of Stasis Lock crystals
 * - Soft-leashes players to the Prologue Shrine until Act I begins
 */
public final class StoryLockManager {
    private static final Map<UUID, Integer> PENDING_PROLOGUE_DELAY = new ConcurrentHashMap<>();

    private StoryLockManager() {
    }

    public static void enforceKeepInventory(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            GameRules rules = level.getGameRules();
            if (!Boolean.TRUE.equals(rules.get(GameRules.KEEP_INVENTORY))) {
                rules.set(GameRules.KEEP_INVENTORY, true, server);
            }
        }
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.getPlayer();
            enforceKeepInventory(server);
            IncursionWorldState ws = IncursionWorldState.get(server.overworld());
            // Always allow mining/building (upgrades players out of Adventure mode from older versions!)
            if (!sp.isCreative() && !sp.isSpectator() && sp.gameMode() == GameType.ADVENTURE) {
                sp.setGameMode(GameType.SURVIVAL);
            }
            if (ws.isStoryLocked() && !ws.isPrologueDone() && ws.getPhase() == IncursionPhase.DORMANT) {
                PENDING_PROLOGUE_DELAY.put(sp.getUUID(), 12);
            }
            CutsceneDirector.resendCurrentCutscene(sp);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            PENDING_PROLOGUE_DELAY.remove(handler.getPlayer().getUUID())
        );

        // Players can freely mine/climb out of caves. Protect only unbreakable story objective blocks (already strength -1).
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> true);

        // Allow punching Stasis Lock crystals in ADVENTURE mode so Act II Site #3 never soft-locks!
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            if (CutsceneDirector.isCutsceneActive()) {
                return InteractionResult.FAIL;
            }
            var state = sl.getBlockState(pos);
            if (state.is(ModRegistry.STASIS_LOCK)) {
                sl.destroyBlock(pos, false, sp);
                sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 18, 0.35, 0.35, 0.35, 0.1);
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.1f, 0.7f);
                RecruitmentDirector.onStasisLockBroken(sl, sp, pos);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        // Protect cutscene participants from accidental deaths during movie shots
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (CutsceneDirector.isScriptedHitAllowed()) {
                return true;
            }
            if (CutsceneDirector.isEntityProtected(entity)) {
                return false;
            }
            return true;
        });
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 == 0) {
            enforceKeepInventory(server);
        }
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());

        // Trigger delayed opening cutscene right after client finishes loading terrain
        if (!PENDING_PROLOGUE_DELAY.isEmpty()) {
            for (var it = PENDING_PROLOGUE_DELAY.entrySet().iterator(); it.hasNext(); ) {
                var entry = it.next();
                int left = entry.getValue() - 1;
                if (left <= 0) {
                    it.remove();
                    ServerPlayer sp = server.getPlayerList().getPlayer(entry.getKey());
                    if (sp != null && ws.isStoryLocked() && !ws.isPrologueDone() && ws.getPhase() == IncursionPhase.DORMANT) {
                        if (!CutsceneDirector.isCutsceneActive()) {
                            CutsceneDirector.startPrologue(server, sp);
                        } else {
                            CutsceneDirector.resendCurrentCutscene(sp);
                        }
                    }
                } else {
                    entry.setValue(left);
                }
            }
        }

        if (!ws.isStoryLocked()) {
            return;
        }

        boolean inPrologueArena = ws.isPrologueDone()
            && ws.getPhase() == IncursionPhase.DORMANT
            && !ws.getPrologueCenter().equals(BlockPos.ZERO);

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isCreative() && !sp.isSpectator() && sp.gameMode() == GameType.ADVENTURE) {
                sp.setGameMode(GameType.SURVIVAL);
            }
            if (CutsceneDirector.isCutsceneActive()) {
                sp.getFoodData().setFoodLevel(20);
                continue;
            }
            // Soft arena boundary leash during the Prologue boss fight so player doesn't wander off
            if (inPrologueArena && sp.level().equals(server.overworld())) {
                BlockPos c = ws.getPrologueCenter();
                double dx = sp.getX() - (c.getX() + 0.5);
                double dz = sp.getZ() - (c.getZ() + 0.5);
                double distSq = dx * dx + dz * dz;
                if (distSq > 30.0 * 30.0) {
                    double dist = Math.sqrt(distSq);
                    double tx = c.getX() + 0.5 + (dx / dist) * 26.0;
                    double tz = c.getZ() + 0.5 + (dz / dist) * 26.0;
                    sp.teleportTo(server.overworld(), tx, c.getY() + 0.5, tz, Set.of(), sp.getYRot(), sp.getXRot(), false);
                    sp.sendOverlayMessage(Component.literal("§c[Story Boundary] Defeat Prime Herobrine first!"));
                }
            }
        }
    }

    public static void equipNetheriteStoryLoadout(ServerPlayer sp) {
        sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        sp.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));

        sp.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
        sp.getInventory().setItem(1, new ItemStack(Items.BOW));
        sp.getInventory().setItem(2, new ItemStack(Items.GOLDEN_APPLE, 12));
        sp.getInventory().setItem(3, new ItemStack(Items.COOKED_BEEF, 32));
        sp.getInventory().setItem(4, new ItemStack(Items.NETHERITE_PICKAXE));
        sp.getInventory().setItem(5, new ItemStack(Items.COBBLESTONE, 64));
        sp.getInventory().setItem(8, new ItemStack(Items.ARROW, 32));
        sp.getInventory().setSelectedSlot(0);

        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.getFoodData().setSaturation(14.0f);
        sp.inventoryMenu.broadcastChanges();
    }

    public static void ensureRedstoneForSite1(ServerPlayer sp) {
        int total = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack st = sp.getInventory().getItem(i);
            if (st.is(Items.REDSTONE)) {
                total += st.getCount();
            }
        }
        if (total < 3) {
            sp.getInventory().add(new ItemStack(Items.REDSTONE, 3 - total));
            sp.sendSystemMessage(Component.literal("§ePicked up §c" + (3 - total) + " Redstone Dust §efor the Arc Relay!"));
        }
    }

    public static void unlockStoryFreedom(MinecraftServer server) {
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        ws.setStoryLocked(false);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.gameMode() == GameType.ADVENTURE) {
                sp.setGameMode(GameType.SURVIVAL);
            }
            sp.sendSystemMessage(Component.literal("§a§l[STORY COMPLETE] §r§fFree-roam unlocked! The world is yours again."));
        }
    }
}
