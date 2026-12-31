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
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.phys.AABB;

/**
 * Act II: Signal Site spawning, mini-encounter progression, and squad utilities.
 */
public final class RecruitmentDirector {
    private static final int[] SPARRING_TICKS = new int[4];
    private static final int[] SITE_ACTIVE_TICKS = new int[4];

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
            } else {
                // Sites 0..2: clear the ambush wave around the Signal Site (after small grace window)
                if (SITE_ACTIVE_TICKS[i] > 60) {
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
            }
        }
    }

    private static void spawnEncounterAtSite(ServerLevel overworld, BlockPos site, int heroIndex, ServerPlayer player) {
        ArenaStructurePlacer.buildSignalSite(overworld, site, heroIndex);
        AbstractHeroEntity hero = ModRegistry.createPrimeHero(heroIndex, overworld);
        hero.snapTo(site.getX() + 0.5, site.getY() + 1.0, site.getZ() + 2.5, 0, 0);
        if (heroIndex == 3) {
            hero.setSparringMode(true);
            player.sendSystemMessage(Component.literal("§a[Signal Site] §fOutlast §aTitan Breaker §ffor 45 seconds to earn his respect!"));
        } else {
            player.sendSystemMessage(Component.literal("§e[Signal Site] §fClear the Incursion ambush to recruit §b" + hero.getHeroDisplayName() + "§f!"));
            int walkers = heroIndex == 0 ? 5 : 4;
            for (int w = 0; w < walkers; w++) {
                double ang = (Math.PI * 2.0 * w) / walkers;
                var walker = new HerobrineEntities.RiftWalkerEntity(ModRegistry.RIFT_WALKER, overworld);
                walker.snapTo(site.getX() + Math.cos(ang) * 7.0, site.getY() + 1.0, site.getZ() + Math.sin(ang) * 7.0, 0, 0);
                overworld.addFreshEntity(walker);
            }
            if (heroIndex >= 1) {
                var watcher = new HerobrineEntities.GlitchWatcherEntity(ModRegistry.GLITCH_WATCHER, overworld);
                watcher.snapTo(site.getX() + 5.0, site.getY() + 1.0, site.getZ() - 5.0, 0, 0);
                overworld.addFreshEntity(watcher);
            }
            if (heroIndex == 2) {
                var jug = new HerobrineEntities.RiftJuggernautEntity(ModRegistry.RIFT_JUGGERNAUT, overworld);
                jug.snapTo(site.getX() - 6.0, site.getY() + 1.0, site.getZ() - 4.0, 0, 0);
                overworld.addFreshEntity(jug);
            }
        }
        overworld.addFreshEntity(hero);
    }

    public static void completeRecruitment(MinecraftServer server, ServerLevel overworld, ServerPlayer player, int heroIndex, BlockPos site) {
        IncursionWorldState ws = IncursionWorldState.get(overworld);
        if (ws.isHeroRecruited(heroIndex)) {
            return;
        }
        ws.markHeroRecruited(heroIndex);
        boolean found = false;
        for (AbstractHeroEntity hero : overworld.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(site).inflate(40.0), h -> h.getHeroIndex() == heroIndex)) {
            hero.setSparringMode(false);
            hero.setRecruitedAlly(true);
            hero.setFaction(HeroFaction.EARTH_PRIME);
            hero.setCombatState(HeroCombatState.ACTIVE);
            hero.setHealth(hero.getMaxHealth());
            found = true;
        }
        if (!found) {
            AbstractHeroEntity hero = ModRegistry.createPrimeHero(heroIndex, overworld);
            hero.setRecruitedAlly(true);
            hero.snapTo(player.getX() + 2.0, player.getY(), player.getZ() + 2.0, 0, 0);
            overworld.addFreshEntity(hero);
        }
        overworld.sendParticles(ParticleTypes.END_ROD, site.getX() + 0.5, site.getY() + 2.0, site.getZ() + 0.5, 25, 1.0, 1.2, 1.0, 0.1);
        overworld.playSound(null, site, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.3f);
        player.sendSystemMessage(Component.literal("§a§l[SQUAD JOINED] §r§bEarth-Prime hero recruited! (" + ws.getRecruitedCount() + "/4)"));

        if (ws.getRecruitedCount() == 1) {
            player.getInventory().add(new ItemStack(ModRegistry.TACTICAL_RELAY));
        }
        if (ws.allPrimeRecruited()) {
            player.getInventory().add(new ItemStack(ModRegistry.REALITY_STABILIZER));
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sp.sendSystemMessage(Component.literal("§b§lEarth-Prime Assembled (4/4)! §r§dTake the Reality Stabilizer Core to the Incursion Rift Anchor."));
            }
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
        List<AbstractHeroEntity> existing = new ArrayList<>();
        for (ServerLevel sl : server.getAllLevels()) {
            existing.addAll(sl.getEntitiesOfClass(
                AbstractHeroEntity.class,
                new AABB(player.blockPosition()).inflate(1024.0),
                h -> h.getFaction().isAlliedWithPlayer()
            ));
        }
        // Spawn any missing recruited Earth-Prime heroes
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            if (ws.isHeroRecruited(i) && existing.stream().noneMatch(h -> h.getHeroIndex() == idx)) {
                AbstractHeroEntity hero = ModRegistry.createPrimeHero(i, targetLevel);
                hero.setRecruitedAlly(true);
                hero.snapTo(player.getX(), player.getY(), player.getZ(), 0, 0);
                targetLevel.addFreshEntity(hero);
                existing.add(hero);
            }
        }
        int n = 0;
        for (AbstractHeroEntity hero : existing) {
            double ang = (Math.PI * 2.0 * n) / Math.max(1, existing.size());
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
