package com.incursion.combat;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroCombatState;
import com.incursion.entity.base.HeroFaction;
import com.incursion.entity.base.HeroStance;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import com.incursion.story.CutsceneDirector;
import com.incursion.story.StoryLockManager;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;

/**
 * Act II: Signal Site spawning, mini-encounter progression, and squad utilities.
 */
public final class RecruitmentDirector {
    private static final int[] SPARRING_TICKS = new int[4];
    private static final int[] SITE_ACTIVE_TICKS = new int[4];
    private static final java.util.UUID[] SITE_HERO_UUIDS = new java.util.UUID[4];

    public static void reset() {
        java.util.Arrays.fill(SPARRING_TICKS, 0);
        java.util.Arrays.fill(SITE_ACTIVE_TICKS, 0);
        java.util.Arrays.fill(SITE_HERO_UUIDS, null);
    }

    private RecruitmentDirector() {
    }

    public static void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        if (ws.getPhase() != IncursionPhase.RECRUITING) {
            return;
        }
        List<BlockPos> sites = ws.getSignalSites();
        for (int i = 0; i < Math.min(4, sites.size()); i++) {
            if (ws.isHeroRecruited(i)) {
                continue;
            }
            BlockPos site = sites.get(i);
            ServerPlayer nearby = findNearestPlayerNear(overworld, site, 36.0);
            if (nearby == null) {
                continue;
            }
            if (!ws.isSiteSpawned(i)) {
                spawnEncounterAtSite(overworld, site, i, nearby);
                ws.markSiteSpawned(i);
                SITE_ACTIVE_TICKS[i] = 0;
            }
            SITE_ACTIVE_TICKS[i]++;
            if (i == 3) {
                // Titan Breaker: survive 45s (900 ticks) non-lethal sparring match
                SPARRING_TICKS[i]++;
                if (SPARRING_TICKS[i] % 200 == 0) {
                    int remain = Math.max(0, (900 - SPARRING_TICKS[i]) / 20);
                    nearby.sendSystemMessage(Component.literal("§aTitan Breaker Sparring: §f" + remain + "s remaining!"));
                }
                if (SPARRING_TICKS[i] >= 900) {
                    completeRecruitment(server, overworld, nearby, i, site);
                }
            } else if (i == 0 && SITE_ACTIVE_TICKS[i] > 60) {
                // Vanguard (site 0): clear ambush wave
                int hostilesLeft = overworld.getEntitiesOfClass(
                    Entity.class,
                    new AABB(site).inflate(28.0),
                    e -> e instanceof HerobrineEntities.RiftWalkerEntity
                        || e instanceof HerobrineEntities.GlitchWatcherEntity
                        || e instanceof HerobrineEntities.RiftJuggernautEntity
                ).size();
                if (hostilesLeft == 0) {
                    completeRecruitment(server, overworld, nearby, i, site);
                }
            }
            else if (i == 2 && SITE_ACTIVE_TICKS[i] > 40) {
                // Fallback completion if all 3 Stasis Lock crystals are gone (e.g. broken by explosion/another player)
                int locks = 0;
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dy = -3; dy <= 6; dy++) {
                        for (int dz = -8; dz <= 8; dz++) {
                            if (overworld.getBlockState(site.offset(dx, dy, dz)).is(ModRegistry.STASIS_LOCK)) {
                                locks++;
                            }
                        }
                    }
                }
                if (locks == 0) {
                    completeRecruitment(server, overworld, nearby, i, site);
                }
            }
        }
    }

    private static void spawnEncounterAtSite(ServerLevel overworld, BlockPos site, int heroIndex, ServerPlayer player) {
        ArenaStructurePlacer.buildSignalSite(overworld, site, heroIndex);
        SPARRING_TICKS[heroIndex] = 0;
        SITE_ACTIVE_TICKS[heroIndex] = 0;
        AbstractHeroEntity hero = ModRegistry.createPrimeHero(heroIndex, overworld);
        hero.setFaction(HeroFaction.EARTH_PRIME);
        hero.setCombatState(HeroCombatState.ACTIVE);
        hero.snapTo(site.getX() + 0.5, site.getY(), site.getZ() + 2.5, 0, 0);
        SITE_HERO_UUIDS[heroIndex] = hero.getUUID();
        if (heroIndex == 3) {
            hero.setSparringMode(true);
            ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #2: SIGNAL SITE #4", "TITAN BREAKER",
                "If we're dying for a cracked sky, show me you can take a hit first! Survive 45 seconds.",
                0x54D954, 100
            ));
        } else if (heroIndex == 1) {
            StoryLockManager.ensureRedstoneForSite1(player);
            ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #2: SIGNAL SITE #2", "APEX MK",
                "Suit's dead. Feed 3 Redstone Dust into the Arc Relay before those walkers tear it apart.",
                0xFFD24D, 100
            ));
        } else if (heroIndex == 2) {
            ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #2: SIGNAL SITE #3", "ASTRAL WARDEN",
                "Three Stasis Locks pin me between realities. Shatter all three crystals to free me!",
                0xB85CFF, 100
            ));
        } else {
            ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #2: SIGNAL SITE #1", "VANGUARD",
                "Another breach! Clear these Rift Walkers and my shield stands with you.",
                0x3D8BFF, 100
            ));
        }
        if (heroIndex < 3) {
            int walkers = heroIndex == 0 ? 5 : 4;
            for (int w = 0; w < walkers; w++) {
                double ang = (Math.PI * 2.0 * w) / walkers;
                var walker = new HerobrineEntities.RiftWalkerEntity(ModRegistry.RIFT_WALKER, overworld);
                walker.snapTo(site.getX() + Math.cos(ang) * 7.0, site.getY(), site.getZ() + Math.sin(ang) * 7.0, 0, 0);
                overworld.addFreshEntity(walker);
            }
            if (heroIndex >= 1) {
                var watcher = new HerobrineEntities.GlitchWatcherEntity(ModRegistry.GLITCH_WATCHER, overworld);
                watcher.snapTo(site.getX() + 5.0, site.getY(), site.getZ() - 5.0, 0, 0);
                overworld.addFreshEntity(watcher);
            }
            if (heroIndex == 2) {
                var jug = new HerobrineEntities.RiftJuggernautEntity(ModRegistry.RIFT_JUGGERNAUT, overworld);
                jug.snapTo(site.getX() - 6.0, site.getY(), site.getZ() - 4.0, 0, 0);
                overworld.addFreshEntity(jug);
            }
        }
        overworld.addFreshEntity(hero);
        setHeroCheckpoint(overworld, player, site, hero.getHeroDisplayName());
        CutsceneDirector.startRecruitIntro(overworld.getServer(), player, heroIndex, hero);
    }

    public static void setHeroCheckpoint(ServerLevel overworld, ServerPlayer player, BlockPos site, String label) {
        BlockPos safeSpot = site.offset(0, 0, 2);
        ServerPlayer.RespawnConfig cfg = new ServerPlayer.RespawnConfig(
            LevelData.RespawnData.of(overworld.dimension(), safeSpot, player.getYRot(), 0.0f),
            true
        );
        player.setRespawnPosition(cfg, false);
        overworld.playSound(null, safeSpot, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.7f, 1.3f);
        player.sendOverlayMessage(Component.literal("§b[Checkpoint Saved] §fRespawn set at " + label + "!"));
        player.sendSystemMessage(Component.literal("§b[Checkpoint] §7Respawn point updated to §f" + label + " §7[" + safeSpot.getX() + ", " + safeSpot.getY() + ", " + safeSpot.getZ() + "]."));
    }

    public static void completeRecruitment(MinecraftServer server, ServerLevel overworld, ServerPlayer player, int heroIndex, BlockPos site) {
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        if (ws.isHeroRecruited(heroIndex)) {
            return;
        }
        ws.markHeroRecruited(heroIndex);
        SPARRING_TICKS[heroIndex] = 0;
        SITE_ACTIVE_TICKS[heroIndex] = 0;
        boolean found = false;
        java.util.List<AbstractHeroEntity> candidates = new ArrayList<>();
        java.util.UUID tracked = SITE_HERO_UUIDS[heroIndex];
        if (tracked != null) {
            for (ServerLevel sl : server.getAllLevels()) {
                if (sl.getEntity(tracked) instanceof AbstractHeroEntity h && h.getHeroIndex() == heroIndex) {
                    candidates.add(h);
                    break;
                }
            }
        }
        if (candidates.isEmpty()) {
            candidates.addAll(overworld.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(site).inflate(160.0), h -> h.getHeroIndex() == heroIndex));
        }
        if (candidates.isEmpty()) {
            for (AbstractHeroEntity h : overworld.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-30000000, -128, -30000000, 30000000, 512, 30000000), h -> h.getHeroIndex() == heroIndex)) {
                candidates.add(h);
                break;
            }
        }
        for (AbstractHeroEntity hero : candidates) {
            hero.setSparringMode(false);
            hero.setRecruitedAlly(true);
            hero.setFaction(HeroFaction.EARTH_PRIME);
            hero.setCombatState(HeroCombatState.ACTIVE);
            hero.setHealth(hero.getMaxHealth());
            found = true;
        }
        SITE_HERO_UUIDS[heroIndex] = null;
        if (!found) {
            AbstractHeroEntity hero = ModRegistry.createPrimeHero(heroIndex, overworld);
            hero.setRecruitedAlly(true);
            hero.setFaction(HeroFaction.EARTH_PRIME);
            hero.setCombatState(HeroCombatState.ACTIVE);
            hero.snapTo(player.getX() + 2.0, player.getY(), player.getZ() + 2.0, 0, 0);
            overworld.addFreshEntity(hero);
        }
        // Clear leftover ambush hostiles so the site doesn't stay a deathtrap after joining
        for (Entity e : overworld.getEntitiesOfClass(Entity.class, new AABB(site).inflate(36.0),
            e -> e instanceof HerobrineEntities.RiftWalkerEntity || e instanceof HerobrineEntities.GlitchWatcherEntity || e instanceof HerobrineEntities.RiftJuggernautEntity)) {
            e.discard();
        }
        overworld.sendParticles(ParticleTypes.END_ROD, site.getX() + 0.5, site.getY() + 2.0, site.getZ() + 0.5, 25, 1.0, 1.2, 1.0, 0.1);
        overworld.playSound(null, site, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.3f);
        RpgManager.awardEssence(overworld, 60, "Hero Recruited");
        String heroLine = switch (heroIndex) {
            case 0 -> "Earth-Prime's shield is yours. Lead the line.";
            case 1 -> "Arc reactor online. Missiles hot — let's break a god.";
            case 2 -> "The threads of two Earths tremble. I stand ready.";
            default -> "Not bad. Try not to get stepped on when the war starts.";
        };
        String heroName = switch (heroIndex) {
            case 0 -> "VANGUARD";
            case 1 -> "APEX MK";
            case 2 -> "ASTRAL WARDEN";
            default -> "TITAN BREAKER";
        };
        ServerPlayNetworking.send(player, new IncursionPackets.ComicCaptionPayload(
            "ISSUE #2: ASSEMBLED (" + ws.getRecruitedCount() + "/4)", heroName, heroLine, 0x38E8FF, 95
        ));
        player.sendSystemMessage(Component.literal("§a§l[SQUAD JOINED] §r§bEarth-Prime hero recruited! (" + ws.getRecruitedCount() + "/4)"));
        setHeroCheckpoint(overworld, player, site, heroName);

        if (ws.getRecruitedCount() == 1) {
            player.getInventory().add(new ItemStack(ModRegistry.TACTICAL_RELAY));
        }
        if (ws.allPrimeRecruited()) {
            player.getInventory().add(new ItemStack(ModRegistry.REALITY_STABILIZER));
            var adv = server.getAdvancements().get(net.minecraft.resources.Identifier.fromNamespaceAndPath("incursion", "squad_assembled"));
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (adv != null) {
                    sp.getAdvancements().award(adv, "assembled_squad");
                }
                sp.sendSystemMessage(Component.literal("§b§lEarth-Prime Assembled (4/4)! §r§dTake the Reality Stabilizer Core to the Incursion Rift Anchor."));
            }
        }
    }

    public static void onArcRelayCharged(ServerLevel overworld, ServerPlayer sp, BlockPos pos) {
        IncursionWorldState ws = IncursionWorldState.get(overworld.getServer().overworld());
        if (ws.getPhase() != IncursionPhase.RECRUITING || ws.isHeroRecruited(1)) {
            return;
        }
        List<BlockPos> sites = ws.getSignalSites();
        if (sites.size() <= 1) {
            return;
        }
        BlockPos site = sites.get(1);
        if (pos.distSqr(site) > 12.0 * 12.0 || !overworld.getBlockState(pos).is(ModRegistry.ARC_RELAY)) {
            sp.sendSystemMessage(Component.literal("§cThat Arc Relay is not the active Signal Site #2 pylon."));
            return;
        }
        completeRecruitment(overworld.getServer(), overworld, sp, 1, site);
    }

    public static void onStasisLockBroken(ServerLevel overworld, ServerPlayer sp, BlockPos brokenPos) {
        IncursionWorldState ws = IncursionWorldState.get(overworld.getServer().overworld());
        if (ws.getPhase() != IncursionPhase.RECRUITING || ws.isHeroRecruited(2)) {
            return;
        }
        List<BlockPos> sites = ws.getSignalSites();
        if (sites.size() <= 2) {
            return;
        }
        BlockPos site = sites.get(2);
        if (brokenPos.distSqr(site) > 12.0 * 12.0) {
            return;
        }
        int remaining = 0;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -2; dy <= 5; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos p = site.offset(dx, dy, dz);
                    if (!p.equals(brokenPos) && overworld.getBlockState(p).is(ModRegistry.STASIS_LOCK)) {
                        remaining++;
                    }
                }
            }
        }
        sp.sendSystemMessage(Component.literal("§dStasis Locks Remaining: §f" + remaining));
        if (remaining <= 0) {
            completeRecruitment(overworld.getServer(), overworld, sp, 2, site);
        }
    }

    public static void recruitAllInstant(MinecraftServer server, ServerPlayer caller) {
        ServerLevel overworld = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        for (int i = 0; i < 4; i++) {
            ws.markHeroRecruited(i);
        }
        if (!caller.getInventory().contains(new ItemStack(ModRegistry.TACTICAL_RELAY))) {
            caller.getInventory().add(new ItemStack(ModRegistry.TACTICAL_RELAY));
        }
        if (!caller.getInventory().contains(new ItemStack(ModRegistry.REALITY_STABILIZER))) {
            caller.getInventory().add(new ItemStack(ModRegistry.REALITY_STABILIZER));
        }
        rallyAlliedHeroesTo(caller.level(), caller);
        caller.sendSystemMessage(Component.literal("§aAll 4 Earth-Prime heroes unlocked and summoned!"));
    }

    public static int rallyAlliedHeroesTo(ServerLevel targetLevel, ServerPlayer player) {
        MinecraftServer server = targetLevel.getServer();
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        List<AbstractHeroEntity> inLevel = new ArrayList<>(targetLevel.getEntitiesOfClass(
            AbstractHeroEntity.class,
            player.getBoundingBox().inflate(2048.0),
            h -> h.getFaction().isAlliedWithPlayer()
        ));
        // Spawn missing recruited Earth-Prime heroes only if they do not exist in ANY dimension (prevents duplicates/corruption)
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            if (!ws.isHeroRecruited(i)) {
                continue;
            }
            boolean existsAnywhere = false;
            for (ServerLevel sl : server.getAllLevels()) {
                if (!sl.getEntitiesOfClass(AbstractHeroEntity.class,
                    new AABB(-30000000, -128, -30000000, 30000000, 512, 30000000),
                    h -> h.getHeroIndex() == idx && h.getFaction().isAlliedWithPlayer()).isEmpty()) {
                    existsAnywhere = true;
                    break;
                }
            }
            if (!existsAnywhere) {
                AbstractHeroEntity hero = ModRegistry.createPrimeHero(i, targetLevel);
                hero.setRecruitedAlly(true);
                hero.setFaction(HeroFaction.EARTH_PRIME);
                hero.setCombatState(HeroCombatState.ACTIVE);
                hero.snapTo(player.getX(), player.getY(), player.getZ(), 0, 0);
                targetLevel.addFreshEntity(hero);
                inLevel.add(hero);
            }
        }
        // Only rally heroes already present in the target level so arena/overworld rosters never cross-contaminate.
        int n = 0;
        int total = Math.max(1, inLevel.size());
        for (AbstractHeroEntity hero : inLevel) {
            if (hero.isSparringMode()) {
                continue;
            }
            double ang = (Math.PI * 2.0 * n) / total;
            hero.safeTeleportTo(targetLevel, player.getX() + Math.cos(ang) * 3.0, player.getY(), player.getZ() + Math.sin(ang) * 3.0);
            n++;
        }
        return n;
    }

    public static List<IncursionPackets.HeroPip> buildHeroPips(ServerLevel level) {
        List<IncursionPackets.HeroPip> result = new ArrayList<>();
        MinecraftServer server = level.getServer();
        for (ServerLevel sl : server.getAllLevels()) {
            if (sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY) || sl == level) {
                for (AbstractHeroEntity hero : sl.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-96, -64, -96, 96, 256, 96))) {
                    if (result.stream().noneMatch(p -> p.heroIndex() == hero.getHeroIndex())) {
                        result.add(new IncursionPackets.HeroPip(
                            hero.getHeroIndex(),
                            hero.getHeroDisplayName(),
                            Math.max(0f, Math.min(1f, hero.getHealth() / hero.getMaxHealth())),
                            hero.getCombatState().id(),
                            hero.getStance().id(),
                            hero.isEarthB()
                        ));
                    }
                }
            }
        }
        // Also scan near players in Overworld
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() instanceof ServerLevel psl) {
                for (AbstractHeroEntity hero : psl.getEntitiesOfClass(AbstractHeroEntity.class, player.getBoundingBox().inflate(96.0))) {
                    if (result.stream().noneMatch(p -> p.heroIndex() == hero.getHeroIndex())) {
                        result.add(new IncursionPackets.HeroPip(
                            hero.getHeroIndex(),
                            hero.getHeroDisplayName(),
                            Math.max(0f, Math.min(1f, hero.getHealth() / hero.getMaxHealth())),
                            hero.getCombatState().id(),
                            hero.getStance().id(),
                            hero.isEarthB()
                        ));
                    }
                }
            }
        }
        result.sort(java.util.Comparator.comparingInt(IncursionPackets.HeroPip::heroIndex));
        return result;
    }

    public static void handleSquadCommand(ServerPlayer player, int action, int heroIndex) {
        ServerLevel sl = player.level();
        MinecraftServer server = sl.getServer();
        if (action == 1) {
            rallyAlliedHeroesTo(sl, player);
            return;
        }
        for (ServerLevel lvl : server.getAllLevels()) {
            for (AbstractHeroEntity hero : lvl.getEntitiesOfClass(AbstractHeroEntity.class, player.getBoundingBox().inflate(256.0))) {
                if (action == 3 && hero.getFaction().isAlliedWithPlayer()) {
                    hero.setStance(HeroStance.byId(heroIndex));
                } else if (hero.getHeroIndex() == heroIndex && hero.getFaction().isAlliedWithPlayer()) {
                    if (action == 0) {
                        hero.setStance(hero.getStance().next());
                        player.sendSystemMessage(Component.literal("§b" + hero.getHeroDisplayName() + " stance → §f" + hero.getStance().displayName()));
                    } else if (action == 2 && hero.getCombatState() == HeroCombatState.DOWNED) {
                        hero.reviveHero(lvl);
                        player.sendSystemMessage(Component.literal("§aRevived " + hero.getHeroDisplayName() + "!"));
                    }
                }
            }
        }
    }

    private static ServerPlayer findNearestPlayerNear(ServerLevel level, BlockPos pos, double radius) {
        ServerPlayer best = null;
        double bestSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            double d = player.blockPosition().distSqr(pos);
            if (d <= bestSq) {
                bestSq = d;
                best = player;
            }
        }
        return best;
    }
}
