package com.incursion.combat;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroCombatState;
import com.incursion.entity.base.HeroFaction;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import com.incursion.story.CutsceneDirector;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * Issue #3 / Act III: "Time Runs Out" — Earth-Prime vs. Earth-B inside the colliding Battleworld.
 */
public final class ClashDirector {
    private static final Identifier ADV_CLASH_TRUCE =
        Identifier.fromNamespaceAndPath("incursion", "clash_truce");

    private static int tickCounter = 0;
    private static boolean midCaptionSent = false;

    public static void reset() {
        tickCounter = 0;
        midCaptionSent = false;
    }

    private ClashDirector() {
    }

    public static void beginClash(MinecraftServer server, ServerPlayer initiator) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        ServerLevel conv = ConvergenceDimensionManager.getOrOpen(server);

        ws.setPhase(IncursionPhase.CLASH);
        ws.setStabilizerProgress(0);
        ws.setEarthBStaggeredMask(0);
        ws.setVariantsDefeatedMask(0);
        ws.setMegawarStage(1);
        ws.setTeamUpCharge(0);
        ws.setPausedStandby(false);
        ws.setSkyMood(2);
        reset();

        for (AbstractHeroEntity old : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-80, 0, -80, 80, 200, 80))) {
            old.discard();
        }
        for (com.incursion.entity.herobrine.AbstractHerobrineEntity old : conv.getEntitiesOfClass(com.incursion.entity.herobrine.AbstractHerobrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96))) {
            old.discard();
        }

        int idx = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ConvergenceDimensionManager.teleportPlayerToArena(p, conv, -20.0, (idx - 0.5) * 3.0);
            ServerPlayNetworking.send(p, new IncursionPackets.AtmospherePayload(2, 1.0f, 30));
            ServerPlayNetworking.send(p, new IncursionPackets.VisualPulsePayload(0x05D9E8, 22));
            ServerPlayNetworking.send(p, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #3: TIME RUNS OUT",
                "IRON SOVEREIGN (EARTH-B)",
                "We ran the projections. One Earth survives this collision — and it won't be yours.",
                0x38E8FF,
                105
            ));
            idx++;
        }
        if (!initiator.level().dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            ConvergenceDimensionManager.teleportPlayerToArena(initiator, conv, -20.0, 0.0);
        }
        RpgManager.sendBossBanner(server, "BATTLEWORLD CLASH", "EARTH-PRIME  VS  EARTH-B", 0x38E8FF, 85);

        for (int i = 0; i < 4; i++) {
            AbstractHeroEntity ally = ModRegistry.createPrimeHero(i, conv);
            ally.setFaction(HeroFaction.EARTH_PRIME);
            ally.setRecruitedAlly(true);
            ally.snapTo(-16.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.5, -90f, 0f);
            conv.addFreshEntity(ally);
        }
        for (int i = 0; i < 4; i++) {
            AbstractHeroEntity rival = ModRegistry.createEarthBHero(i, conv);
            rival.setFaction(HeroFaction.EARTH_B_RIVAL);
            rival.snapTo(16.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.5, 90f, 0f);
            conv.addFreshEntity(rival);
        }

        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 1, 0, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.4f, 0.8f);
        CutsceneDirector.startClashIntro(server, conv);
    }

    public static void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        if (ws.getPhase() != IncursionPhase.CLASH || ws.isPausedStandby()) {
            return;
        }
        ServerLevel conv = ConvergenceDimensionManager.getIfOpen(server);
        if (conv == null) {
            ConvergenceDimensionManager.ensureActiveLevelLoaded(server);
            conv = ConvergenceDimensionManager.getIfOpen(server);
        }
        if (conv == null || conv.players().isEmpty()) {
            return;
        }
        tickCounter++;

        for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-80, 0, -80, 80, 220, 80))) {
            if (hero.isEarthB() && hero.getCombatState() == HeroCombatState.STAGGERED) {
                ws.markEarthBStaggered(hero.getHeroIndex() - 4);
            }
        }

        // Mid-battle comic twist reveal
        int staggeredCount = Integer.bitCount(ws.getEarthBStaggeredMask());
        if (!midCaptionSent && (staggeredCount >= 2 || ws.getStabilizerProgress() >= 50)) {
            midCaptionSent = true;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                    "ISSUE #3: THE ARCHITECT",
                    "ASTRAL WARDEN",
                    "Stop fighting! The rift pulse isn't from Earth-B — someone welded BOTH worlds onto the same axis!",
                    0xFFD24D,
                    110
                ));
            }
            conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 2, 0, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5f, 0.7f);
        }

        if (tickCounter % 30 == 0) {
            boolean playerNearCenter = conv.players().stream()
                .anyMatch(p -> p.position().distanceToSqr(ConvergenceDimensionManager.ARENA_CENTER_VEC) <= 12.0 * 12.0);
            ws.setStabilizerProgress(ws.getStabilizerProgress() + (playerNearCenter ? 3 : 1));
            conv.sendParticles(ParticleTypes.END_ROD, 0.5, ArenaStructurePlacer.ARENA_Y + 2.0, 0.5, 10, 0.6, 1.6, 0.6, 0.04);
        }

        if (ws.allEarthBStaggered() || ws.getStabilizerProgress() >= 100) {
            triggerTruceAndTransitionToMegawar(server, conv, ws);
        }
    }

    public static void triggerTruceAndTransitionToMegawar(MinecraftServer server, ServerLevel conv, IncursionWorldState ws) {
        for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-96, 0, -96, 96, 220, 96))) {
            hero.rallyToCoalition(conv);
        }
        conv.sendParticles(ParticleTypes.END_ROD, 0.5, ArenaStructurePlacer.ARENA_Y + 2.5, 0.5, 60, 8.0, 2.0, 8.0, 0.25);
        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 2, 0, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0f, 1.0f);

        AdvancementHolder adv = server.getAdvancements().get(ADV_CLASH_TRUCE);
        RpgManager.sendBossBanner(server, "TRUCE FORGED", "ALL EIGHT STAND TOGETHER", 0xFFD24D, 90);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (adv != null) {
                player.getAdvancements().award(adv, "forged_truce");
            }
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(3, 1.0f, 40));
            ServerPlayNetworking.send(player, new IncursionPackets.VisualPulsePayload(0xFFD24D, 32));
            ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #4: GOD EMPEROR HEROBRINE",
                "PRIME HEROBRINE",
                "Kneel, insects. I did not break two Earths to lose my throne to them.",
                0xFF2B5C,
                110
            ));
        }
        MegawarWaveDirector.beginMegawar(server, conv, ws);
    }
}
