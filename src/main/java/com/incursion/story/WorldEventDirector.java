package com.incursion.story;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Transforms the Overworld into an active Incursion Adventure after Act I:
 * - Falling ash/ember/rift flakes & distant sky-lightning forks
 * - Horizon glowing Rift Pillars over every unrecruited hero Signal Site
 * - Fractured crying-obsidian Rift Outposts with loot chests & Buff Villager / Tobi scouts along routes!
 */
public final class WorldEventDirector {
    private static final List<BlockPos> SPAWNED_OUTPOSTS = new ArrayList<>();
    private static int tickCounter = 0;

    private WorldEventDirector() {
    }

    public static void clear() {
        SPAWNED_OUTPOSTS.clear();
        tickCounter = 0;
    }

    public static void tick(MinecraftServer server) {
        ServerLevel ow = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(ow);
        IncursionPhase phase = ws.getPhase();
        if (phase != IncursionPhase.RECRUITING && phase != IncursionPhase.INCURSION_ACTIVE) {
            return;
        }
        tickCounter++;

        // Ambient destruction ash/ember flakes & rare distant sky lightning
        if (tickCounter % 8 == 0 && !CutsceneDirector.isCutsceneActive()) {
            for (ServerPlayer sp : ow.players()) {
                ow.sendParticles(sp, ParticleTypes.ASH, true, true, sp.getX(), sp.getY() + 3.0, sp.getZ(), 10, 12.0, 5.0, 12.0, 0.01);
                if (tickCounter % 24 == 0) {
                    ow.sendParticles(sp, ParticleTypes.REVERSE_PORTAL, true, true, sp.getX(), sp.getY() + 4.0, sp.getZ(), 4, 14.0, 6.0, 14.0, 0.04);
                }
            }
        }
        if (tickCounter % 180 == 0 && !ow.players().isEmpty()) {
            ServerPlayer sp = ow.players().get(ow.getRandom().nextInt(ow.players().size()));
            double ox = sp.getX() + (ow.getRandom().nextDouble() - 0.5) * 90.0;
            double oz = sp.getZ() + (ow.getRandom().nextDouble() - 0.5) * 90.0;
            int oy = Math.max(64, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) ox, (int) oz));
            LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, ow);
            bolt.snapTo(ox, oy, oz);
            bolt.setVisualOnly(true);
            ow.addFreshEntity(bolt);
        }

        // Tall glowing horizon Rift Pillars above unrecruited hero Signal Sites (spot them across the world!)
        if (phase == IncursionPhase.RECRUITING && tickCounter % 55 == 0) {
            List<BlockPos> sites = ws.getSignalSites();
            int[] colors = {0x3D8BFF, 0xFFD24D, 0xB85CFF, 0x54D954};
            for (int i = 0; i < Math.min(4, sites.size()); i++) {
                if (ws.isHeroRecruited(i)) {
                    continue;
                }
                BlockPos site = sites.get(i);
                for (ServerPlayer sp : ow.players()) {
                    double dSq = sp.blockPosition().distSqr(site);
                    if (dSq > 28 * 28 && dSq < 420 * 420) {
                        ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(
                            2, site.getX() + 0.5f, site.getY(), site.getZ() + 0.5f, 0f, 1.9f, colors[i], 50
                        ));
                    }
                }
            }
        }

        // Dynamic Fractured Rift Outposts with loot chests & scouts along adventure routes (capped at 8)
        if (phase == IncursionPhase.RECRUITING && tickCounter % 140 == 0 && SPAWNED_OUTPOSTS.size() < 8) {
            for (ServerPlayer sp : ow.players()) {
                if (CutsceneDirector.isCutsceneActive()) {
                    continue;
                }
                BlockPos p = sp.blockPosition();
                boolean tooClose = false;
                for (BlockPos existing : SPAWNED_OUTPOSTS) {
                    if (existing.distSqr(p) < 110 * 110) {
                        tooClose = true;
                        break;
                    }
                }
                if (ws.isAnchorPlaced() && ws.getAnchorPos().distSqr(p) < 60 * 60) {
                    tooClose = true;
                }
                for (BlockPos s : ws.getSignalSites()) {
                    if (s.distSqr(p) < 60 * 60) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) {
                    continue;
                }
                int ox = p.getX() + (ow.getRandom().nextBoolean() ? 28 : -28);
                int oz = p.getZ() + (ow.getRandom().nextInt(32) - 16);
                int oy = Math.max(64, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz));
                BlockPos outpost = new BlockPos(ox, oy, oz);
                ArenaStructurePlacer.buildRiftOutpost(ow, outpost);
                SPAWNED_OUTPOSTS.add(outpost);

                for (int w = 0; w < 2; w++) {
                    var walker = new HerobrineEntities.RiftWalkerEntity(ModRegistry.RIFT_WALKER, ow);
                    walker.snapTo(ox + (w == 0 ? 3.0 : -3.0), oy + 1.0, oz + 2.0, 0, 0);
                    ow.addFreshEntity(walker);
                }
                var tobi = new HerobrineEntities.GlitchWatcherEntity(ModRegistry.GLITCH_WATCHER, ow);
                tobi.snapTo(ox, oy + 1.0, oz - 3.0, 0, 0);
                ow.addFreshEntity(tobi);

                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(2, ox + 0.5f, oy, oz + 0.5f, 0f, 1.4f, 0xFF2B5C, 40));
                ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                    "RIFT OUTPOST", "Loot chest guarded by Incursion scouts nearby!", 0xFF7744, 55
                ));
                break;
            }
        }
    }
}
