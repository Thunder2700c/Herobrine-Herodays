package com.incursion.combat;

import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.AABB;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Coordinates all four acts, enforces max 2 simultaneous ServerBossEvents,
 * handles all-players-dead standby safety, and syncs HUD/atmosphere packets.
 */
public final class IncursionTickHandler {
    private static final ServerBossEvent PRIMARY_BAR = new ServerBossEvent(
        UUID.randomUUID(),
        Component.literal("Herobrine: Herodays"),
        BossEvent.BossBarColor.PURPLE,
        BossEvent.BossBarOverlay.PROGRESS
    );
    private static final ServerBossEvent SECONDARY_BAR = new ServerBossEvent(
        UUID.randomUUID(),
        Component.literal("Variant Lieutenant"),
        BossEvent.BossBarColor.RED,
        BossEvent.BossBarOverlay.PROGRESS
    );

    private static int hudSyncTimer = 0;

    private IncursionTickHandler() {
    }

    public static void tick(MinecraftServer server) {
        ConvergenceDimensionManager.ensureActiveLevelLoaded(server);
        FinalBreathHandler.tick(server);
        RecruitmentDirector.tick(server);
        ClashDirector.tick(server);
        MegawarWaveDirector.tick(server);
        IncursionHavoc.tick(server);

        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        checkStandbySafety(server, ws);

        if (++hudSyncTimer >= 10) {
            hudSyncTimer = 0;
            updateBossBars(server, ws);
            syncHudToPlayers(server, ws);
        }
    }

    public static void clearBossBars() {
        PRIMARY_BAR.removeAllPlayers();
        SECONDARY_BAR.removeAllPlayers();
        PRIMARY_BAR.setVisible(false);
        SECONDARY_BAR.setVisible(false);
    }

    private static void checkStandbySafety(MinecraftServer server, IncursionWorldState ws) {
        if (ws.getPhase() == IncursionPhase.CLASH || ws.getPhase() == IncursionPhase.MEGAWAR) {
            ServerLevel conv = ConvergenceDimensionManager.getIfOpen(server);
            if (conv != null) {
                boolean anyAliveInArena = conv.players().stream().anyMatch(p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
                if (!anyAliveInArena && !ws.isPausedStandby()) {
                    ws.setPausedStandby(true);
                } else if (anyAliveInArena && ws.isPausedStandby()) {
                    ws.setPausedStandby(false);
                }
            }
        }
    }

    private static void updateBossBars(MinecraftServer server, IncursionWorldState ws) {
        IncursionPhase phase = ws.getPhase();
        if (phase == IncursionPhase.DORMANT || phase == IncursionPhase.VICTORY) {
            PRIMARY_BAR.setVisible(false);
            SECONDARY_BAR.setVisible(false);
            PRIMARY_BAR.removeAllPlayers();
            SECONDARY_BAR.removeAllPlayers();
            return;
        }
        PRIMARY_BAR.setVisible(true);
        SECONDARY_BAR.setVisible(false);
        syncBarPlayers(PRIMARY_BAR, server);
        syncBarPlayers(SECONDARY_BAR, server);

        if (phase == IncursionPhase.RECRUITING) {
            PRIMARY_BAR.setColor(BossEvent.BossBarColor.BLUE);
            PRIMARY_BAR.setName(Component.literal("Earth-Prime Recruitment: " + ws.getRecruitedCount() + "/4"));
            PRIMARY_BAR.setProgress(ws.getRecruitedCount() / 4.0f);
        } else if (phase == IncursionPhase.CLASH) {
            PRIMARY_BAR.setColor(BossEvent.BossBarColor.PINK);
            PRIMARY_BAR.setName(Component.literal("Reality Stabilizer: " + ws.getStabilizerProgress() + "%"));
            PRIMARY_BAR.setProgress(ws.getStabilizerProgress() / 100.0f);
        } else if (phase == IncursionPhase.MEGAWAR) {
            ServerLevel conv = ConvergenceDimensionManager.getIfOpen(server);
            if (ws.getMegawarStage() == 1) {
                PRIMARY_BAR.setColor(BossEvent.BossBarColor.PURPLE);
                PRIMARY_BAR.setName(Component.literal("Rift Army Remaining: " + ws.getArmyRemaining() + "/" + ws.getArmyTotal()));
                PRIMARY_BAR.setProgress(ws.getArmyRemaining() / (float) ws.getArmyTotal());
            } else if (ws.getMegawarStage() == 2 && conv != null) {
                var dreads = conv.getEntitiesOfClass(HerobrineEntities.DreadBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96));
                var chronos = conv.getEntitiesOfClass(HerobrineEntities.ChronoBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96));
                var phantoms = conv.getEntitiesOfClass(HerobrineEntities.PhantomBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96), p -> !p.isClone());
                if (!dreads.isEmpty()) {
                    var d = dreads.get(0);
                    PRIMARY_BAR.setColor(BossEvent.BossBarColor.RED);
                    PRIMARY_BAR.setName(Component.literal("Dread-Brine"));
                    PRIMARY_BAR.setProgress(d.getHealth() / d.getMaxHealth());
                } else {
                    if (!chronos.isEmpty()) {
                        var c = chronos.get(0);
                        PRIMARY_BAR.setColor(BossEvent.BossBarColor.BLUE);
                        PRIMARY_BAR.setName(Component.literal("Chrono-Brine"));
                        PRIMARY_BAR.setProgress(c.getHealth() / c.getMaxHealth());
                    }
                    if (!phantoms.isEmpty()) {
                        var p = phantoms.get(0);
                        SECONDARY_BAR.setVisible(true);
                        SECONDARY_BAR.setColor(BossEvent.BossBarColor.PURPLE);
                        SECONDARY_BAR.setName(Component.literal("Phantom-Brine"));
                        SECONDARY_BAR.setProgress(p.getHealth() / p.getMaxHealth());
                    }
                }
            } else if (ws.getMegawarStage() == 3 && conv != null) {
                var primes = conv.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new AABB(-96, 0, -96, 96, 220, 96));
                if (!primes.isEmpty()) {
                    var p = primes.get(0);
                    PRIMARY_BAR.setColor(p.isRiftShielded() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
                    PRIMARY_BAR.setName(Component.literal(p.isRiftShielded() ? "Prime Herobrine [SHIELDED]" : "Prime Herobrine Overcharged"));
                    PRIMARY_BAR.setProgress(p.getHealth() / p.getMaxHealth());
                }
            }
        }
    }

    private static void syncBarPlayers(ServerBossEvent bar, MinecraftServer server) {
        List<ServerPlayer> all = server.getPlayerList().getPlayers();
        for (ServerPlayer sp : List.copyOf(bar.getPlayers())) {
            if (!all.contains(sp)) {
                bar.removePlayer(sp);
            }
        }
        for (ServerPlayer sp : all) {
            if (!bar.getPlayers().contains(sp)) {
                bar.addPlayer(sp);
            }
        }
    }

    private static void syncHudToPlayers(MinecraftServer server, IncursionWorldState ws) {
        String objective = switch (ws.getPhase()) {
            case DORMANT -> "";
            case INCURSION_ACTIVE -> "The Final Breath!";
            case RECRUITING -> "Assemble Earth-Prime (" + ws.getRecruitedCount() + "/4)";
            case CLASH -> "Stagger Earth-B / Stabilize (" + ws.getStabilizerProgress() + "%)";
            case MEGAWAR -> switch (ws.getMegawarStage()) {
                case 1 -> "Hold the Line (" + ws.getArmyRemaining() + ")";
                case 2 -> "Defeat Herobrine Variants";
                default -> "Defeat Prime Herobrine";
            };
            case VICTORY -> "Incursion Defeated";
        };
        List<IncursionPackets.HeroPip> pips = RecruitmentDirector.buildHeroPips(server.overworld());
        float maxStam = RpgManager.getMaxStamina(ws);
        var atmoPayload = new IncursionPackets.AtmospherePayload(ws.getSkyMood(), 1.0f, 0);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            var hudPayload = new IncursionPackets.HudStatePayload(
                ws.getPhase().index(),
                objective,
                ws.getRecruitedMask(),
                ws.getArmyRemaining(),
                ws.getTeamUpCharge(),
                ws.getStabilizerProgress(),
                ws.getEssence(),
                RpgManager.getStamina(sp, ws),
                maxStam,
                pips
            );
            ServerPlayNetworking.send(sp, hudPayload);
            ServerPlayNetworking.send(sp, atmoPayload);
        }
    }
}
