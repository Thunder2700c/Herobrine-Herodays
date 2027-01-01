package com.incursion.combat;

import com.incursion.config.IncursionConfig;
import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import com.incursion.story.CutsceneDirector;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
 * Issue #1 / Act I: The Final Incursion (Comic Doomsday / Secret Wars style 3-beat cinematic).
 * Works for built-in incursion:herobrine_prime AND any external Herobrine ID configured in incursion.json.
 */
public final class FinalBreathHandler {
    private static final Identifier ADV_FINAL_INCURSION =
        Identifier.fromNamespaceAndPath("incursion", "final_incursion");

    private static final class ActiveSequence {
        final UUID entityId;
        final BlockPos origin;
        int ticksLeft;
        boolean beat2Sent = false;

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

    /** Restart-safe recovery: rebuild or complete an interrupted Final Breath sequence on world load. */
    public static void resumeOnServerStarted(MinecraftServer server) {
        pending = null;
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        if (ws.getPhase() == IncursionPhase.INCURSION_ACTIVE) {
            HerobrineEntities.HerobrinePrimeEntity found = null;
            for (ServerLevel sl : server.getAllLevels()) {
                for (HerobrineEntities.HerobrinePrimeEntity p : sl.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new net.minecraft.world.phys.AABB(-30000000, -128, -30000000, 30000000, 512, 30000000))) {
                    if (p.isAlive() && !p.isOvercharged()) {
                        found = p;
                        break;
                    }
                }
                if (found != null) break;
            }
            if (found != null && found.level() instanceof ServerLevel sl) {
                int duration = Math.max(20, IncursionConfig.get().final_breath_levitate_ticks);
                found.setPermanentlyInvulnerable(true);
                found.setNoGravity(true);
                found.startFinalBreath(duration);
                pending = new ActiveSequence(found.getUUID(), found.blockPosition(), duration);
                CutsceneDirector.startFinalBreathCutscene(server, found);
            } else {
                BlockPos origin = ws.getPrologueCenter().equals(BlockPos.ZERO)
                    ? server.overworld().getRespawnData().pos()
                    : ws.getPrologueCenter();
                completeIncursionTransition(server, server.overworld(), origin);
            }
        } else {
            // Phase is not INCURSION_ACTIVE: clear any stale invulnerability left from an interrupted sequence.
            for (ServerLevel sl : server.getAllLevels()) {
                for (HerobrineEntities.HerobrinePrimeEntity p : sl.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new net.minecraft.world.phys.AABB(-30000000, -128, -30000000, 30000000, 512, 30000000))) {
                    if (p.isPermanentlyInvulnerable() && !p.isOvercharged()) {
                        p.setPermanentlyInvulnerable(false);
                        p.setNoGravity(false);
                        p.setLevitating(false);
                        p.setOvercharged(false);
                    }
                }
            }
        }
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
        if (pending != null) {
            if (pending.entityId.equals(herobrine.getUUID())) {
                return;
            }
            LivingEntity previous = findAcrossLevels(server, pending.entityId);
            if (previous != null) {
                previous.setPermanentlyInvulnerable(false);
                previous.setNoGravity(false);
                if (previous instanceof com.incursion.entity.herobrine.AbstractHerobrineEntity ahe) {
                    ahe.setLevitating(false);
                }
                if (previous instanceof HerobrineEntities.HerobrinePrimeEntity pp) {
                    pp.setOvercharged(false);
                }
            }
            pending = null;
        }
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

        // Beat 1: Expanding shockwave ring + time-stop rumble + Genshin Final Breath cutscene
        emitRing(sl, herobrine.getX(), herobrine.getY() + 0.5, herobrine.getZ(), 5.0, 28);
        CutsceneDirector.startFinalBreathCutscene(server, herobrine);
        for (ServerPlayer player : sl.players()) {
            if (player.distanceToSqr(herobrine) <= 32.0 * 32.0) {
                player.knockback(1.6, herobrine.getX() - player.getX(), herobrine.getZ() - player.getZ(), sl.damageSources().magic(), 0.0f);
            }
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(1, 1.0f, 32));
            ServerPlayNetworking.send(player, new IncursionPackets.VisualPulsePayload(0xFF1F4E, 18));
            ServerPlayNetworking.send(player, new IncursionPackets.VfxBurstPayload(0, (float) herobrine.getX(), (float) herobrine.getY() + 0.4f, (float) herobrine.getZ(), 0f, 12.0f, 0xFF2B5C, 28));
            ServerPlayNetworking.send(player, new IncursionPackets.VfxBurstPayload(3, (float) herobrine.getX(), (float) herobrine.getY() + 14.0f, (float) herobrine.getZ(), 0f, 20.0f, 0xFF1F4E, 72));
            ServerPlayNetworking.send(player, new IncursionPackets.ScreenShakePayload(1.1f, 24, 11.0f));
        }
        sl.sendParticles(ParticleTypes.EXPLOSION, herobrine.getX(), herobrine.getY() + 1.0, herobrine.getZ(), 6, 1.2, 1.0, 1.2, 0.1);
        sl.playSound(null, herobrine.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4f, 0.65f);
        sl.playSound(null, herobrine.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.2f, 0.5f);
    }

    public static void tick(MinecraftServer server) {
        if (pending == null) {
            return;
        }
        ServerLevel overworld = server.overworld();
        LivingEntity entity = findAcrossLevels(server, pending.entityId);
        pending.ticksLeft--;

        if (entity != null && entity.level() instanceof ServerLevel sl) {
            // Beat 2: Cold God-Emperor monologue at mid-ascent
            if (!pending.beat2Sent && pending.ticksLeft <= 52) {
                pending.beat2Sent = true;
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                        "ISSUE #1: EVERYTHING DIES",
                        "PRIME HEROBRINE",
                        "If this Earth will not kneel to endure... then another shall consume it.",
                        0xFF2B5C,
                        85
                    ));
                }
                sl.playSound(null, entity.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.9f, 0.6f);
            }
            if (pending.ticksLeft % 8 == 0) {
                LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, sl);
                bolt.snapTo(entity.getX() + (sl.getRandom().nextDouble() - 0.5) * 12.0, entity.getY(), entity.getZ() + (sl.getRandom().nextDouble() - 0.5) * 12.0);
                bolt.setVisualOnly(true);
                sl.addFreshEntity(bolt);
                emitRing(sl, entity.getX(), entity.getY() + 0.6, entity.getZ(), 2.2 + (80 - pending.ticksLeft) * 0.08, 18);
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
        CutsceneDirector.abortCurrentCutscene(server);
        RecruitmentDirector.reset();
        com.incursion.story.WorldEventDirector.clear();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        // Place towering Incursion Rift Anchor monument ~240 blocks from origin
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

        AdvancementHolder adv = server.getAdvancements().get(ADV_FINAL_INCURSION);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.getInventory().add(new ItemStack(ModRegistry.DISTRESS_BEACON));
            if (adv != null) {
                player.getAdvancements().award(adv, "witnessed_final_breath");
            }
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(1, 1.0f, 30));
        }
        // Launch the "UNKNOWN SIGNAL" Comms Call panning UP to the two colliding Cube Earths in the dark sky!
        CutsceneDirector.startCommsCallCutscene(server, anchorPos);
    }

    private static void emitRing(ServerLevel sl, double cx, double cy, double cz, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            sl.sendParticles(ParticleTypes.END_ROD, cx + Math.cos(ang) * radius, cy, cz + Math.sin(ang) * radius, 1, 0.04, 0.04, 0.04, 0.01);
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
