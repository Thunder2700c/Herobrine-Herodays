package com.incursion.combat;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroCombatState;
import com.incursion.entity.base.HeroFaction;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * Act III: Clash of Realities (Earth-Prime vs. Earth-B) inside the Fantasy Convergence Rift.
 */
public final class ClashDirector {
    private static int tickCounter = 0;

    private ClashDirector() {
    }

    public static void beginClash(MinecraftServer server, ServerPlayer initiator) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        ServerLevel conv = ConvergenceDimensionManager.getOrOpen(server);

        ws.setPhase(IncursionPhase.CLASH);
        ws.setStabilizerProgress(0);
        ws.setEarthBStaggeredMask(0);
        ws.setPausedStandby(false);
        ws.setSkyMood(2);
        tickCounter = 0;

        // Clear any stray entities in the arena before fresh 4v4 spawn
        for (AbstractHeroEntity old : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-80, 0, -80, 80, 200, 80))) {
            old.discard();
        }

        // Bring all online players into the Convergence Arena
        int idx = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ConvergenceDimensionManager.teleportPlayerToArena(p, conv, -20.0, (idx - 0.5) * 3.0);
            ServerPlayNetworking.send(p, new IncursionPackets.AtmospherePayload(2, 1.0f, 25));
            ServerPlayNetworking.send(p, new IncursionPackets.VisualPulsePayload(0x05D9E8, 25));
            p.sendSystemMessage(Component.literal("§d§l[ACT III — CLASH OF REALITIES] §r§fEarth-B thinks your world is destroying theirs!"));
            idx++;
        }
        // Always ensure initiator is moved even if singleplayer list order differs
        if (!initiator.level().dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            ConvergenceDimensionManager.teleportPlayerToArena(initiator, conv, -20.0, 0.0);
        }

        // Spawn 4 Earth-Prime allies on west rim
        for (int i = 0; i < 4; i++) {
            AbstractHeroEntity ally = ModRegistry.createPrimeHero(i, conv);
            ally.setFaction(HeroFaction.EARTH_PRIME);
            ally.setRecruitedAlly(true);
            ally.snapTo(-16.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.5, -90f, 0f);
            conv.addFreshEntity(ally);
        }
        // Spawn 4 Earth-B rival heroes on east rim
        for (int i = 0; i < 4; i++) {
            AbstractHeroEntity rival = ModRegistry.createEarthBHero(i, conv);
            rival.setFaction(HeroFaction.EARTH_B_RIVAL);
            rival.snapTo(16.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.5, 90f, 0f);
            conv.addFreshEntity(rival);
        }

        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 1, 0, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.4f, 0.8f);
    }

    public static void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        if (ws.getPhase() != IncursionPhase.CLASH || ws.isPausedStandby()) {
            return;
        }
        ServerLevel conv = ConvergenceDimensionManager.getIfOpen(server);
        if (conv == null || conv.players().isEmpty()) {
            return;
        }
        tickCounter++;

        // Track staggered Earth-B heroes
        for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-80, 0, -80, 80, 220, 80))) {
            if (hero.isEarthB() && hero.getCombatState() == HeroCombatState.STAGGERED) {
                ws.markEarthBStaggered(hero.getHeroIndex() - 4);
            }
        }

        // Charge central Reality Stabilizer gradually (faster if player is near center)
        if (tickCounter % 30 == 0) {
            boolean playerNearCenter = conv.players().stream()
                .anyMatch(p -> p.position().distanceToSqr(ConvergenceDimensionManager.ARENA_CENTER_VEC) <= 12.0 * 12.0);
            ws.setStabilizerProgress(ws.getStabilizerProgress() + (playerNearCenter ? 3 : 1));
            conv.sendParticles(ParticleTypes.END_ROD, 0.5, ArenaStructurePlacer.ARENA_Y + 2.0, 0.5, 10, 0.6, 1.6, 0.6, 0.04);
        }

        // Non-lethal Truce resolution when all 4 Earth-B heroes stagger OR stabilizer hits 100%
        if (ws.allEarthBStaggered() || ws.getStabilizerProgress() >= 100) {
            triggerTruceAndTransitionToMegawar(server, conv, ws);
        }
    }

    public static void triggerTruceAndTransitionToMegawar(MinecraftServer server, ServerLevel conv, IncursionWorldState ws) {
        // Golden/cyan rally pulse — stand up all 8 heroes as COALITION_ALLY!
        for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-96, 0, -96, 96, 220, 96))) {
            hero.rallyToCoalition(conv);
        }
        conv.sendParticles(ParticleTypes.END_ROD, 0.5, ArenaStructurePlacer.ARENA_Y + 2.5, 0.5, 60, 8.0, 2.0, 8.0, 0.25);
        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 2, 0, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0f, 1.0f);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, new IncursionPackets.AtmospherePayload(3, 1.0f, 40));
            ServerPlayNetworking.send(player, new IncursionPackets.VisualPulsePayload(0xFFD24D, 40));
            player.sendSystemMessage(Component.literal("§e§l[TRUCE] §r§bBoth realities seal the breach together..."));
            player.sendSystemMessage(Component.literal("§4§lHerobrine: §c\"Fools! You shattered my cage—now face EVERY version of me!\""));
        }
        MegawarWaveDirector.beginMegawar(server, conv, ws);
    }
}
