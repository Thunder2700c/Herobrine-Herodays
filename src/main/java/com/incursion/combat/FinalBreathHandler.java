package com.incursion.combat;

import com.incursion.config.IncursionConfig;
import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Act I: The Final Breath.
 * Works for built-in incursion:herobrine_prime AND any external Herobrine ID configured in incursion.json.
 */
public final class FinalBreathHandler {
    private static final class ActiveSequence {
        final UUID entityId;
        final BlockPos origin;
        int ticksLeft;

        ActiveSequence(UUID entityId, BlockPos origin, int ticksLeft) {
            this.entityId = entityId;
            this.origin = origin;
            this.ticksLeft = ticksLeft;
        }
    }

    private static ActiveSequence pending;

    private FinalBreathHandler() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(FinalBreathHandler::onAllowDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register(FinalBreathHandler::onAllowDeath);
    }

    public static void clear() {
        pending = null;
    }

    private static boolean isEligibleCatalyst(LivingEntity entity, ServerLevel level) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        if (!IncursionConfig.get().isTargetHerobrineId(id)) {
            return false;
        }
        if (entity instanceof HerobrineEntities.HerobrinePrimeEntity prime && prime.isOvercharged()) {
            return false; // Stage 3 Final Boss dies for real!
        }
        IncursionWorldState ws = IncursionWorldState.get(level.getServer().overworld());
        return ws.getPhase() == IncursionPhase.DORMANT;
    }

    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity.level() instanceof ServerLevel sl)) {
            return true;
        }
        if (pending != null && pending.entityId.equals(entity.getUUID())) {
            return false;
        }
        if (!isEligibleCatalyst(entity, sl)) {
            return true;
        }
        float threshold = IncursionConfig.get().final_breath_hp_threshold;
        if (entity.getHealth() - amount <= threshold) {
            triggerFinalBreath(sl, entity);
            return false;
        }
        return true;
    }

    private static boolean onAllowDeath(LivingEntity entity, DamageSource source, float damageAmount) {
        if (!(entity.level() instanceof ServerLevel sl)) {
            return true;
        }
        if (!isEligibleCatalyst(entity, sl)) {
            return true;
        }
        if (pending == null) {
            triggerFinalBreath(sl, entity);
        }
        return false;
    }

    public static void triggerFinalBreath(ServerLevel sl, LivingEntity herobrine) {
        MinecraftServer server = sl.getServer();
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        float hp = Math.max(1.0f, IncursionConfig.get().final_breath_hp_threshold);
        int duration = IncursionConfig.get().final_breath_levitate_ticks;

        herobrine.setHealth(hp);
        herobrine.setPermanentlyInvulnerable(true);
        herobrine.setNoGravity(true);
        herobrine.setDeltaMovement(0, 0.14, 0);
        if (herobrine instanceof HerobrineEntities.HerobrinePrimeEntity prime) {
            prime.startFinalBreath(duration);
        }
        pending = new ActiveSequence(herobrine.getUUID(), herobrine.blockPosition(), duration);
        ws.setPhase(IncursionPhase.INCURSION_ACTIVE);
        ws.setSkyMood(1);

        // Radial shockwave knocking back nearby players
        for (ServerPlayer player : sl.players()) {
            if (player.distanceToSqr(herobrine) <= 32.0 * 32.0) {
                player.knockback(1.6, herobrine.getX() - player.getX(), herobrine.getZ() - player.getZ(), sl.damageSources().magic(), 0.0f);
            }
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(1, 1.0f, 30));
            ServerPlayNetworking.send(player, new IncursionPackets.VisualPulsePayload(0xFF1F4E, 30));
            player.sendSystemMessage(Component.literal("§4§lHerobrine: §c\"If this world survives me... let another crush it.\""));
        }
        sl.sendParticles(ParticleTypes.EXPLOSION, herobrine.getX(), herobrine.getY() + 1.0, herobrine.getZ(), 6, 1.2, 1.0, 1.2, 0.1);
        sl.playSound(null, herobrine.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 0.5f);
    }

    public static void tick(MinecraftServer server) {
        if (pending == null) {
            return;
        }
        ServerLevel overworld = server.overworld();
        LivingEntity entity = findAcrossLevels(server, pending.entityId);
        pending.ticksLeft--;

        if (entity != null && entity.level() instanceof ServerLevel sl) {
            if (pending.ticksLeft % 8 == 0) {
                LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, sl);
                bolt.snapTo(entity.getX() + (sl.getRandom().nextDouble() - 0.5) * 10.0, entity.getY(), entity.getZ() + (sl.getRandom().nextDouble() - 0.5) * 10.0);
                bolt.setVisualOnly(true);
                sl.addFreshEntity(bolt);
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, entity.getX(), entity.getY() + 1.2, entity.getZ(), 18, 0.9, 1.2, 0.9, 0.12);
            }
            entity.setDeltaMovement(0, pending.ticksLeft > 40 ? 0.08 : 0.02, 0);
        }

        if (pending.ticksLeft <= 0) {
            BlockPos origin = pending.origin;
            pending = null;
            if (entity != null) {
                entity.discard();
            }
            completeIncursionTransition(server, overworld, origin);
        }
    }

    public static void completeIncursionTransition(MinecraftServer server, ServerLevel overworld, BlockPos origin) {
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        // Place Incursion Rift Anchor ~240 blocks from origin on solid ground
        int ax = origin.getX() + 240;
        int az = origin.getZ();
        int ay = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ax, az);
        BlockPos anchorPos = new BlockPos(ax, Math.max(64, ay), az);
        ArenaStructurePlacer.buildOverworldAnchorShrine(overworld, anchorPos);
        ws.setAnchorPos(anchorPos);

        // Generate 4 Earth-Prime Signal Sites 300–900 blocks apart
        List<BlockPos> sites = new ArrayList<>(4);
        int[][] offsets = {{380, -320}, {-420, -290}, {520, 440}, {-480, 470}};
        for (int i = 0; i < 4; i++) {
            int sx = origin.getX() + offsets[i][0];
            int sz = origin.getZ() + offsets[i][1];
            int sy = Math.max(64, overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz));
            sites.add(new BlockPos(sx, sy, sz));
        }
        ws.setSignalSites(sites);
        ws.setPhase(IncursionPhase.RECRUITING);
        ws.setSkyMood(1);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.getInventory().add(new ItemStack(ModRegistry.DISTRESS_BEACON));
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(1, 0.9f, 20));
            player.sendSystemMessage(Component.literal("§d§l[INCURSION] §r§7Rift Anchor manifested at §f[" + anchorPos.getX() + ", " + anchorPos.getY() + ", " + anchorPos.getZ() + "]§7."));
            player.sendSystemMessage(Component.literal("§eUse the §bMultiverse Distress Beacon §eto locate and recruit all 4 Earth-Prime heroes!"));
        }
    }

    private static LivingEntity findAcrossLevels(MinecraftServer server, UUID uuid) {
        for (ServerLevel sl : server.getAllLevels()) {
            if (sl.getEntity(uuid) instanceof LivingEntity le) {
                return le;
            }
        }
        return null;
    }
}
