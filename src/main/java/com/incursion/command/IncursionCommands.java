package com.incursion.command;

import com.incursion.combat.ClashDirector;
import com.incursion.combat.FinalBreathHandler;
import com.incursion.combat.IncursionTickHandler;
import com.incursion.combat.MegawarWaveDirector;
import com.incursion.combat.RecruitmentDirector;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import com.incursion.story.CutsceneDirector;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

public final class IncursionCommands {
    private IncursionCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("incursion")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.literal("phase")
                    .then(Commands.argument("index", IntegerArgument.integer(0, 5))
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            MinecraftServer server = ctx.getSource().getServer();
                            int idx = IntegerArgument.getInteger(ctx, "index");
                            IncursionPhase phase = IncursionPhase.byIndex(idx);
                            jumpToPhase(server, sp, phase);
                            ctx.getSource().sendSuccess(() -> Component.literal("§b[incursion] Phase set to §f" + phase.name()), true);
                            return 1;
                        })))
                .then(Commands.literal("recruit_all")
                    .executes(ctx -> {
                        ServerPlayer sp = ctx.getSource().getPlayerOrException();
                        RecruitmentDirector.recruitAllInstant(ctx.getSource().getServer(), sp);
                        return 1;
                    }))
                .then(Commands.literal("spawn_herobrine")
                    .executes(ctx -> {
                        ServerPlayer sp = ctx.getSource().getPlayerOrException();
                        ServerLevel sl = sp.level();
                        var prime = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, sl);
                        prime.snapTo(sp.getX() + 6.0, sp.getY(), sp.getZ(), sp.getYRot() + 180f, 0f);
                        sl.addFreshEntity(prime);
                        ctx.getSource().sendSuccess(() -> Component.literal("§cSpawned Prime Herobrine!"), true);
                        return 1;
                    }))
                .then(Commands.literal("summon_squad")
                    .executes(ctx -> {
                        ServerPlayer sp = ctx.getSource().getPlayerOrException();
                        int count = RecruitmentDirector.rallyAlliedHeroesTo(sp.level(), sp);
                        ctx.getSource().sendSuccess(() -> Component.literal("§bSummoned " + count + " allied heroes."), true);
                        return 1;
                    }))
                .then(Commands.literal("teamup_charge")
                    .executes(ctx -> {
                        IncursionWorldState.get(ctx.getSource().getServer().overworld()).setTeamUpCharge(100);
                        ctx.getSource().sendSuccess(() -> Component.literal("§eCoalition Team-Up Charge set to 100%!"), true);
                        return 1;
                    }))
                .then(Commands.literal("replay_prologue")
                    .executes(ctx -> {
                        ServerPlayer sp = ctx.getSource().getPlayerOrException();
                        MinecraftServer server = ctx.getSource().getServer();
                        CutsceneDirector.abortCurrentCutscene(server);
                        com.incursion.story.WorldEventDirector.clear();
                        FinalBreathHandler.clear();
                        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
                        ws.setPhase(IncursionPhase.DORMANT);
                        ws.setStoryLocked(true);
                        ws.setPrologueDone(false);
                        resetRuntimeState(server);
                        CutsceneDirector.startPrologue(server, sp);
                        ctx.getSource().sendSuccess(() -> Component.literal("§dReplaying Full Netherite Prologue Cutscene!"), true);
                        return 1;
                    }))
                .then(Commands.literal("story_lock")
                    .then(Commands.argument("enabled", BooleanArgument.bool())
                        .executes(ctx -> {
                            boolean enabled = BooleanArgument.getBool(ctx, "enabled");
                            MinecraftServer server = ctx.getSource().getServer();
                            IncursionWorldState.get(server.overworld()).setStoryLocked(enabled);
                            com.incursion.story.StoryLockManager.enforceKeepInventory(server);
                            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                                if (!p.isCreative() && !p.isSpectator() && p.gameMode() == net.minecraft.world.level.GameType.ADVENTURE) {
                                    p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                                }
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("§b[incursion] Story Lock set to §f" + enabled + " §7(Survival + Keep Inventory ON)"), true);
                            return 1;
                        })))
                .then(Commands.literal("reset")
                    .executes(ctx -> {
                        MinecraftServer server = ctx.getSource().getServer();
                        CutsceneDirector.abortCurrentCutscene(server);
                        com.incursion.story.WorldEventDirector.clear();
                        FinalBreathHandler.clear();
                        IncursionTickHandler.clearBossBars();
                        ConvergenceDimensionManager.deleteOrClose(server, true);
                        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
                        ws.resetAll();
                        resetRuntimeState(server);
                        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                            ServerPlayNetworking.send(p, new IncursionPackets.AtmospherePayload(0, 0f, 0));
                        }
                        ctx.getSource().sendSuccess(() -> Component.literal("§a[incursion] World state reset and Convergence Rift deleted."), true);
                        return 1;
                    }))
            );
        });
    }

    private static void resetRuntimeState(MinecraftServer server) {
        FinalBreathHandler.clear();
        ClashDirector.reset();
        MegawarWaveDirector.reset();
        RecruitmentDirector.reset();
        com.incursion.story.WorldEventDirector.clear();
        CutsceneDirector.abortCurrentCutscene(server);
        net.minecraft.world.phys.AABB full = new net.minecraft.world.phys.AABB(-30000000, -128, -30000000, 30000000, 512, 30000000);
        for (ServerLevel sl : server.getAllLevels()) {
            for (var boss : sl.getEntitiesOfClass(com.incursion.entity.herobrine.AbstractHerobrineEntity.class, full)) {
                boss.setPermanentlyInvulnerable(false);
                boss.setLevitating(false);
                boss.setNoGravity(false);
                boss.discard();
            }
            for (var hero : sl.getEntitiesOfClass(com.incursion.entity.base.AbstractHeroEntity.class, full)) {
                hero.discard();
            }
        }
    }

    private static void jumpToPhase(MinecraftServer server, ServerPlayer sp, IncursionPhase phase) {
        ServerLevel ow = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(ow);
        switch (phase) {
            case DORMANT -> {
                CutsceneDirector.abortCurrentCutscene(server);
                ConvergenceDimensionManager.deleteOrClose(server, true);
                ws.resetAll();
                resetRuntimeState(server);
                IncursionTickHandler.clearBossBars();
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    ServerPlayNetworking.send(p, new IncursionPackets.AtmospherePayload(0, 0f, 0));
                }
            }
            case INCURSION_ACTIVE -> {
                var prime = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, sp.level());
                prime.snapTo(sp.getX() + 5.0, sp.getY(), sp.getZ(), 0, 0);
                sp.level().addFreshEntity(prime);
                ws.setPhase(IncursionPhase.DORMANT);
                FinalBreathHandler.triggerFinalBreath(sp.level(), prime);
            }
            case RECRUITING -> FinalBreathHandler.completeIncursionTransition(server, ow, sp.blockPosition());
            case CLASH -> {
                for (int i = 0; i < 4; i++) {
                    ws.markHeroRecruited(i);
                }
                ClashDirector.beginClash(server, sp);
            }
            case MEGAWAR -> {
                for (int i = 0; i < 4; i++) {
                    ws.markHeroRecruited(i);
                }
                ServerLevel conv = ConvergenceDimensionManager.getOrOpen(server);
                ConvergenceDimensionManager.teleportPlayerToArena(sp, conv, -18.0, 0.0);
                MegawarWaveDirector.beginMegawar(server, conv, ws);
            }
            case VICTORY -> {
                ws.setPhase(IncursionPhase.VICTORY);
                ws.setSkyMood(4);
            }
        }
    }
}
