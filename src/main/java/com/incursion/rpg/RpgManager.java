package com.incursion.rpg;

import com.incursion.combat.ClashDirector;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dark Souls / Elden Ring-style RPG layer:
 * - Dodge-Roll / Rift-Dash with Stamina + real 0.5s i-frames
 * - Shared Rift Essence (Souls-like currency)
 * - Bonfire-style Anchor resting & attribute leveling (Vitality, Might, Endurance, Command)
 */
public final class RpgManager {
    private static final Identifier VITALITY_MOD_ID = Identifier.fromNamespaceAndPath("incursion", "rpg_vitality");
    private static final Identifier MIGHT_MOD_ID = Identifier.fromNamespaceAndPath("incursion", "rpg_might");
    private static final Map<UUID, Integer> IFRAME_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> STAMINA = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> REGEN_DELAY = new ConcurrentHashMap<>();

    public static final float ROLL_COST = 32.0f;

    private RpgManager() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp) {
                Integer iframes = IFRAME_TICKS.get(sp.getUUID());
                if (iframes != null && iframes > 0) {
                    if (sp.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.8, sp.getZ(), 4, 0.2, 0.2, 0.2, 0.04);
                    }
                    return false; // Perfect dodge i-frame!
                }
            }
            return true;
        });
    }

    public static float getMaxStamina(IncursionWorldState ws) {
        return 100.0f + ws.getEnduranceLevel() * 15.0f;
    }

    public static float getStamina(ServerPlayer sp, IncursionWorldState ws) {
        return STAMINA.computeIfAbsent(sp.getUUID(), id -> getMaxStamina(ws));
    }

    public static int getUpgradeCost(int currentLevel) {
        return 40 + currentLevel * 35;
    }

    public static void tick(MinecraftServer server) {
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        float maxStam = getMaxStamina(ws);
        float regenPerTick = 0.72f + ws.getEnduranceLevel() * 0.14f;

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            UUID id = sp.getUUID();
            int ifr = IFRAME_TICKS.getOrDefault(id, 0);
            if (ifr > 0) {
                IFRAME_TICKS.put(id, ifr - 1);
            }
            int delay = REGEN_DELAY.getOrDefault(id, 0);
            float cur = getStamina(sp, ws);
            if (delay > 0) {
                REGEN_DELAY.put(id, delay - 1);
            } else if (cur < maxStam) {
                STAMINA.put(id, Math.min(maxStam, cur + regenPerTick));
            }
            applyPlayerAttributes(sp, ws);
        }
    }

    public static void performDodgeRoll(ServerPlayer sp, float dirX, float dirZ) {
        IncursionWorldState ws = IncursionWorldState.get(sp.level().getServer().overworld());
        float cur = getStamina(sp, ws);
        if (cur < ROLL_COST) {
            return;
        }
        STAMINA.put(sp.getUUID(), cur - ROLL_COST);
        REGEN_DELAY.put(sp.getUUID(), 18);
        IFRAME_TICKS.put(sp.getUUID(), 10); // 0.5s real i-frames

        Vec3 dir;
        if (dirX * dirX + dirZ * dirZ > 0.01f) {
            dir = new Vec3(dirX, 0, dirZ).normalize();
        } else {
            Vec3 look = sp.getLookAngle();
            dir = new Vec3(look.x, 0, look.z).normalize();
        }
        sp.setDeltaMovement(dir.x * 1.15, sp.onGround() ? 0.22 : sp.getDeltaMovement().y, dir.z * 1.15);
        sp.needsSync = true;
        sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
        ServerLevel sl = sp.level();
        sl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.3, sp.getZ(), 10, 0.35, 0.15, 0.35, 0.06);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 0.5, sp.getZ(), 6, 0.25, 0.2, 0.25, 0.03);
        sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35f, 1.9f);
    }

    public static void awardEssence(ServerLevel sl, int amount, String reason) {
        IncursionWorldState ws = IncursionWorldState.get(sl.getServer().overworld());
        ws.addEssence(amount);
        for (ServerPlayer sp : sl.players()) {
            sp.sendOverlayMessage(Component.literal("§d+" + amount + " Rift Essence §7(" + reason + ")"));
        }
    }

    public static boolean isNearAnchor(ServerPlayer sp) {
        IncursionWorldState ws = IncursionWorldState.get(sp.level().getServer().overworld());
        if (sp.level().dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            return sp.position().distanceToSqr(ConvergenceDimensionManager.ARENA_CENTER_VEC) <= 14.0 * 14.0;
        }
        if (sp.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && ws.isAnchorPlaced()) {
            return sp.blockPosition().distSqr(ws.getAnchorPos()) <= 14.0 * 14.0;
        }
        return false;
    }

    public static void tryStartClash(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        if (ws.getPhase() != IncursionPhase.RECRUITING || !ws.allPrimeRecruited()) {
            sp.sendSystemMessage(Component.literal("§cRecruit all 4 Earth-Prime heroes before entering the Convergence Rift."));
            return;
        }
        if (!isNearAnchor(sp)) {
            sp.sendSystemMessage(Component.literal("§cYou must be at the Incursion Rift Anchor to stabilize the rift."));
            return;
        }
        if (!sp.isCreative()) {
            boolean consumed = false;
            for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                ItemStack st = sp.getInventory().getItem(i);
                if (st.is(ModRegistry.REALITY_STABILIZER)) {
                    st.shrink(1);
                    consumed = true;
                    break;
                }
            }
            if (!consumed) {
                sp.sendSystemMessage(Component.literal("§cYou need the §dReality Stabilizer Core §cto open the Convergence Rift."));
                return;
            }
        }
        ClashDirector.beginClash(server, sp);
    }

    public static void restAtAnchor(ServerPlayer sp) {
        IncursionWorldState ws = IncursionWorldState.get(sp.level().getServer().overworld());
        if ((ws.getPhase() == IncursionPhase.CLASH || ws.getPhase() == IncursionPhase.MEGAWAR)
            && sp.level().dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            boolean enemiesNear = !sp.level().getEntitiesOfClass(AbstractHerobrineEntity.class, sp.getBoundingBox().inflate(32.0), AbstractHerobrineEntity::isAlive).isEmpty();
            if (enemiesNear) {
                sp.sendSystemMessage(Component.literal("§cCannot rest at the Anchor while enemies are nearby!"));
                return;
            }
        }
        applyPlayerAttributes(sp, ws);
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.getFoodData().setSaturation(12.0f);
        sp.removeAllEffects();
        STAMINA.put(sp.getUUID(), getMaxStamina(ws));
        ServerLevel sl = sp.level();
        if (sl.equals(sl.getServer().overworld())) {
            sp.setRespawnPosition(new ServerPlayer.RespawnConfig(
                net.minecraft.world.level.storage.LevelData.RespawnData.of(sl.dimension(), sp.blockPosition(), sp.getYRot(), 0.0f),
                true
            ), false);
        }
        sl.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 0.8, sp.getZ(), 24, 0.8, 0.7, 0.8, 0.05);
        sl.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0, sp.getZ(), 16, 0.5, 0.9, 0.5, 0.06);
        sl.playSound(null, sp.blockPosition(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.BLOCKS, 1.0f, 1.0f);
        ServerPlayNetworking.send(sp, new IncursionPackets.BossBannerPayload("ANCHOR RESTED", "Vitality & Stamina Restored", 0xFFD24D, 50));
    }

    public static void handleSanctuaryUpgrade(ServerPlayer sp, int statIndex) {
        IncursionWorldState ws = IncursionWorldState.get(sp.level().getServer().overworld());
        int current = switch (statIndex) {
            case 0 -> ws.getVitalityLevel();
            case 1 -> ws.getMightLevel();
            case 2 -> ws.getEnduranceLevel();
            case 3 -> ws.getCommandLevel();
            default -> 999;
        };
        if (current >= 10) {
            sp.sendSystemMessage(Component.literal("§eAttribute already at max rank (10)."));
            return;
        }
        int cost = getUpgradeCost(current);
        if (ws.getEssence() < cost) {
            sp.sendSystemMessage(Component.literal("§cNeed §d" + cost + " Rift Essence §c(you have " + ws.getEssence() + ")."));
            return;
        }
        ws.addEssence(-cost);
        switch (statIndex) {
            case 0 -> ws.setVitalityLevel(current + 1);
            case 1 -> ws.setMightLevel(current + 1);
            case 2 -> ws.setEnduranceLevel(current + 1);
            case 3 -> ws.setCommandLevel(current + 1);
        }
        applyPlayerAttributes(sp, ws);
        if (statIndex == 3) {
            // Buff living allied heroes immediately
            for (ServerLevel lvl : sp.level().getServer().getAllLevels()) {
                for (AbstractHeroEntity hero : lvl.getEntitiesOfClass(AbstractHeroEntity.class, sp.getBoundingBox().inflate(256.0))) {
                    if (hero.getFaction().isAlliedWithPlayer()) {
                        hero.heal(20.0f);
                    }
                }
            }
        }
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.5f);
        openSanctuaryFor(sp);
    }

    public static void openSanctuaryFor(ServerPlayer sp) {
        IncursionWorldState ws = IncursionWorldState.get(sp.level().getServer().overworld());
        ServerPlayNetworking.send(sp, new IncursionPackets.OpenSanctuaryPayload(
            ws.getEssence(),
            ws.getVitalityLevel(),
            ws.getMightLevel(),
            ws.getEnduranceLevel(),
            ws.getCommandLevel(),
            ws.allPrimeRecruited(),
            ws.getRecruitedCount()
        ));
    }

    public static void applyPlayerAttributes(ServerPlayer sp, IncursionWorldState ws) {
        var hpAttr = sp.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            double bonus = ws.getVitalityLevel() * 4.0;
            AttributeModifier cur = hpAttr.getModifier(VITALITY_MOD_ID);
            if (cur == null || cur.amount() != bonus) {
                hpAttr.removeModifier(VITALITY_MOD_ID);
                if (bonus > 0) {
                    hpAttr.addPermanentModifier(new AttributeModifier(VITALITY_MOD_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }
        var dmgAttr = sp.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmgAttr != null) {
            double bonus = ws.getMightLevel() * 1.5;
            AttributeModifier cur = dmgAttr.getModifier(MIGHT_MOD_ID);
            if (cur == null || cur.amount() != bonus) {
                dmgAttr.removeModifier(MIGHT_MOD_ID);
                if (bonus > 0) {
                    dmgAttr.addPermanentModifier(new AttributeModifier(MIGHT_MOD_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }
    }

    public static void sendBossBanner(MinecraftServer server, String title, String subtitle, int colorRgb, int durationTicks) {
        var pkt = new IncursionPackets.BossBannerPayload(title, subtitle, colorRgb, durationTicks);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, pkt);
        }
    }
}
