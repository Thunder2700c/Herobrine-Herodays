package com.incursion.dimension;

import com.incursion.state.IncursionWorldState;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.fantasy.RuntimeLevelHandle;

public final class ConvergenceDimensionManager {
    public static final Identifier CONVERGENCE_ID = Identifier.fromNamespaceAndPath("incursion", "convergence_rift");
    public static final ResourceKey<Level> CONVERGENCE_KEY = ResourceKey.create(Registries.DIMENSION, CONVERGENCE_ID);
    public static final ResourceKey<DimensionType> CONVERGENCE_DIM_TYPE =
        ResourceKey.create(Registries.DIMENSION_TYPE, CONVERGENCE_ID);

    public static final Vec3 ARENA_CENTER_VEC = new Vec3(0.5, ArenaStructurePlacer.ARENA_Y + 1.0, 0.5);

    private static RuntimeLevelHandle activeHandle;

    private ConvergenceDimensionManager() {
    }

    public static ServerLevel getOrOpen(MinecraftServer server) {
        if (activeHandle != null) {
            ServerLevel existing = activeHandle.asLevel();
            if (existing != null) {
                return existing;
            }
        }
        Fantasy fantasy = Fantasy.get(server);
        RuntimeLevelConfig config = new RuntimeLevelConfig()
            .setDimensionType(CONVERGENCE_DIM_TYPE)
            .setGenerator(new BattleworldChunkGenerator(server))
            .setDifficulty(Difficulty.HARD)
            .setShouldTickTime(false)
            .setGameRule(GameRules.MOB_GRIEFING, false)
            .setGameRule(GameRules.SPAWN_MONSTERS, false)
            .setGameRule(GameRules.SPAWN_MOBS, false)
            .setGameRule(GameRules.KEEP_INVENTORY, true);

        activeHandle = fantasy.getOrOpenPersistentLevel(CONVERGENCE_ID, config);
        activeHandle.setTickWhenEmpty(false);
        ServerLevel level = activeHandle.asLevel();
        // Force-load central 7x7 chunks (covers full 38-block arena radius) while Act III/IV are active
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        ArenaStructurePlacer.ensureArenaBuilt(level);
        IncursionWorldState.get(server.overworld()).setConvergenceOpen(true);
        return level;
    }

    /** Re-opens the persistent Convergence Rift level after a server restart if Act III/IV is in progress. */
    public static void ensureActiveLevelLoaded(MinecraftServer server) {
        var ws = IncursionWorldState.get(server.overworld());
        if (ws.getPhase() == com.incursion.state.IncursionPhase.CLASH || ws.getPhase() == com.incursion.state.IncursionPhase.MEGAWAR) {
            if (getIfOpen(server) == null) {
                getOrOpen(server);
            }
        }
    }

    public static void resetHandle() {
        activeHandle = null;
    }

    public static ServerLevel getIfOpen(MinecraftServer server) {
        ServerLevel level = server.getLevel(CONVERGENCE_KEY);
        if (level != null) {
            return level;
        }
        return activeHandle != null ? activeHandle.asLevel() : null;
    }

    public static void teleportPlayerToArena(ServerPlayer player, ServerLevel convergence, double offsetX, double offsetZ) {
        player.teleportTo(
            convergence,
            offsetX + 0.5,
            ArenaStructurePlacer.ARENA_Y + 1.5,
            offsetZ + 0.5,
            Set.of(),
            player.getYRot(),
            player.getXRot(),
            false
        );
    }

    public static void returnAllPlayersToOverworld(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState state = IncursionWorldState.get(overworld);
        double rx = state.isAnchorPlaced() ? state.getAnchorPos().getX() + 0.5 : overworld.getRespawnData().pos().getX() + 0.5;
        double ry = state.isAnchorPlaced() ? state.getAnchorPos().getY() + 1.5 : overworld.getRespawnData().pos().getY() + 1.0;
        double rz = state.isAnchorPlaced() ? state.getAnchorPos().getZ() + 2.5 : overworld.getRespawnData().pos().getZ() + 0.5;

        ServerLevel conv = getIfOpen(server);
        if (conv == null) {
            return;
        }
        for (ServerPlayer player : List.copyOf(conv.players())) {
            player.teleportTo(overworld, rx, ry, rz, Set.of(), player.getYRot(), player.getXRot(), false);
        }
    }

    public static void deleteOrClose(MinecraftServer server, boolean deleteData) {
        returnAllPlayersToOverworld(server);
        if (activeHandle != null) {
            ServerLevel level = activeHandle.asLevel();
            for (int cx = -3; cx <= 3; cx++) {
                for (int cz = -3; cz <= 3; cz++) {
                    level.setChunkForced(cx, cz, false);
                }
            }
            if (deleteData) {
                activeHandle.delete();
            } else {
                activeHandle.unload();
            }
            activeHandle = null;
        }
        IncursionWorldState.get(server.overworld()).setConvergenceOpen(false);
    }
}
