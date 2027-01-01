package com.incursion.combat;

import com.incursion.config.IncursionConfig;
import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroFaction;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import com.incursion.story.CutsceneDirector;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Act IV: The Endgame Megawar (3 stages).
 * Stage 1: Hold the Line (deplete rolling army reinforcements).
 * Stage 2: Fall of the Variants (Dread-Brine solo -> Chrono-Brine + Phantom-Brine dual climax).
 * Stage 3: Prime Herobrine Overcharged + 8-hero Coalition Horn Combined Ultimate.
 */
public final class MegawarWaveDirector {
    private static final Identifier ADV_VICTORY =
        Identifier.fromNamespaceAndPath("incursion", "megawar_victory");
    private static int spawnCooldown = 20;
    private static int hazardCooldown = 140;
    private static boolean stage2DualSpawned = false;
    private static boolean stage3BossSpawned = false;

    public static void reset() {
        spawnCooldown = 20;
        hazardCooldown = 140;
        stage2DualSpawned = false;
        stage3BossSpawned = false;
    }

    private MegawarWaveDirector() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel sl)) {
                return;
            }
            if (!sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
                return;
            }
            IncursionWorldState ws = IncursionWorldState.get(sl.getServer().overworld());
            if (ws.getPhase() != IncursionPhase.MEGAWAR) {
                return;
            }
            if (entity instanceof HerobrineEntities.RiftWalkerEntity
                || entity instanceof HerobrineEntities.GlitchWatcherEntity
                || entity instanceof HerobrineEntities.RiftJuggernautEntity) {
                ws.setArmyRemaining(ws.getArmyRemaining() - 1);
                ws.addTeamUpCharge(4);
                RpgManager.awardEssence(sl, 12, "Rift Soldier");
            } else if (entity instanceof HerobrineEntities.DreadBrineEntity) {
                ws.markVariantDefeated(0);
                ws.addTeamUpCharge(18);
                RpgManager.awardEssence(sl, 120, "Baron of Ash");
                broadcast(sl.getServer(), "§6Dread-Brine has fallen!");
            } else if (entity instanceof HerobrineEntities.ChronoBrineEntity) {
                ws.markVariantDefeated(1);
                ws.addTeamUpCharge(18);
                RpgManager.awardEssence(sl, 120, "Weaver of Stasis");
                broadcast(sl.getServer(), "§bChrono-Brine has fallen!");
            } else if (entity instanceof HerobrineEntities.PhantomBrineEntity pb && !pb.isClone()) {
                ws.markVariantDefeated(2);
                ws.addTeamUpCharge(18);
                RpgManager.awardEssence(sl, 120, "Mirror of Doom");
                broadcast(sl.getServer(), "§dPhantom-Brine has fallen!");
            } else if (entity instanceof HerobrineEntities.HerobrinePrimeEntity prime && prime.isOvercharged()) {
                if (ws.getPhase() != IncursionPhase.MEGAWAR || ws.getMegawarStage() != 3) {
                    return;
                }
                RpgManager.awardEssence(sl, 350, "God Emperor Fallen");
                completeVictory(sl.getServer(), sl, ws);
            }
        });
    }

    public static void beginMegawar(MinecraftServer server, ServerLevel conv, IncursionWorldState ws) {
        int extraPlayers = Math.max(0, server.getPlayerList().getPlayerCount() - 1);
        int total = IncursionConfig.get().megawar_army_total_base + extraPlayers * IncursionConfig.get().megawar_army_per_extra_player;
        ws.setPhase(IncursionPhase.MEGAWAR);
        ws.setMegawarStage(1);
        ws.setArmyTotal(total);
        ws.setArmyRemaining(total);
        ws.setTeamUpCharge(0);
        ws.setVariantsDefeatedMask(0);
        ws.setEarthBStaggeredMask(0);
        ws.setSkyMood(3);
        ws.setPausedStandby(false);
        reset();
        spawnCooldown = 10;
        hazardCooldown = 120;

        // Clear any stale hostiles/bosses from a previous clash or interrupted run before staging Act IV fresh
        for (AbstractHerobrineEntity old : conv.getEntitiesOfClass(AbstractHerobrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96))) {
            old.discard();
        }
        // Ensure all 8 Coalition heroes exist
        ensureAllEightCoalitionHeroes(conv);

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.getInventory().contains(new ItemStack(ModRegistry.COALITION_HORN))) {
                sp.getInventory().add(new ItemStack(ModRegistry.COALITION_HORN));
            }
            ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #4: STAGE 1 — HOLD THE LINE",
                "NARRATOR",
                "Eight heroes. One shattered throne. Deplete the Buff Villager & Tobi horde until the Barons descend!",
                0xFFD24D,
                110
            ));
            sp.sendSystemMessage(Component.literal("§6§l[ACT IV — ENDGAME MEGAWAR] §r§fStage 1: Hold the Line! (§e" + total + " §fhostiles remaining)"));
        }
        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 2, 0, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0f, 0.5f);
        CutsceneDirector.startMegawarReveal(server, conv);
    }

    public static void tick(MinecraftServer server) {
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        if (ws.getPhase() != IncursionPhase.MEGAWAR || ws.isPausedStandby()) {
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
        // Passive Team-Up drip during combat
        if (conv.getGameTime() % 30 == 0) {
            ws.addTeamUpCharge(1);
        }

        int stage = ws.getMegawarStage();
        if (stage == 1) {
            if (ws.getArmyRemaining() <= 0) {
                ws.setMegawarStage(2);
                spawnDreadBrineOpener(conv);
                RpgManager.sendBossBanner(server, "DREAD-BRINE", "BARON OF ASH", 0xFF3333, 85);
                broadcast(server, "§c§l[STAGE 2 — FALL OF THE VARIANTS] §r§4Dread-Brine descends!");
            } else {
                tickWaveSpawner(conv, ws);
            }
        } else if (stage == 2) {
            if (!ws.isVariantDefeated(0)) {
                boolean dreadAlive = !conv.getEntitiesOfClass(HerobrineEntities.DreadBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96)).isEmpty();
                if (!dreadAlive) {
                    spawnDreadBrineOpener(conv);
                }
            } else if (!stage2DualSpawned) {
                List<HerobrineEntities.ChronoBrineEntity> chronos = conv.getEntitiesOfClass(HerobrineEntities.ChronoBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96));
                List<HerobrineEntities.PhantomBrineEntity> phantoms = conv.getEntitiesOfClass(HerobrineEntities.PhantomBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96), p -> !p.isClone());
                stage2DualSpawned = true;
                if (chronos.isEmpty() || phantoms.isEmpty()) {
                    spawnDualVariants(conv, chronos.isEmpty(), phantoms.isEmpty());
                }
                RpgManager.sendBossBanner(server, "CHRONO & PHANTOM", "TWIN BARONS OF BATTLEWORLD", 0xC85CFF, 85);
                for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                    ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                        "ISSUE #4: BARONS OF BATTLEWORLD",
                        "CHRONO & PHANTOM",
                        "Time fractures and shadows multiply. None leave this arena unbroken.",
                        0xC85CFF,
                        95
                    ));
                }
                broadcast(server, "§d§lChrono-Brine & Phantom-Brine enter the arena!");
            } else {
                // Repair any missing variant (e.g. after a reload) so Stage 2 can never stall
                if (!ws.isVariantDefeated(1) && conv.getEntitiesOfClass(HerobrineEntities.ChronoBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96)).isEmpty()) {
                    spawnDualVariants(conv, true, false);
                }
                if (!ws.isVariantDefeated(2) && conv.getEntitiesOfClass(HerobrineEntities.PhantomBrineEntity.class, new AABB(-96, 0, -96, 96, 220, 96), p -> !p.isClone()).isEmpty()) {
                    spawnDualVariants(conv, false, true);
                }
            }
            if (ws.allVariantsDefeated()) {
                ws.setMegawarStage(3);
                spawnStage3OverchargedPrime(server, conv);
            } else if (!ws.isVariantDefeated(0)) {
                tickBaronHazards(conv, ws);
                tickWaveSpawner(conv, ws, 10);
            } else {
                tickBaronHazards(conv, ws);
                tickWaveSpawner(conv, ws, 10);
            }
        } else if (stage == 3) {
            if (!stage3BossSpawned) {
                boolean bossAlive = !conv.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new AABB(-96, 0, -96, 96, 220, 96), p -> p.isOvercharged() && p.isAlive()).isEmpty();
                if (bossAlive) {
                    stage3BossSpawned = true;
                } else {
                    spawnStage3OverchargedPrime(server, conv);
                }
            }
        }
    }

    private static void tickBaronHazards(ServerLevel conv, IncursionWorldState ws) {
        if (--hazardCooldown > 0) {
            return;
        }
        hazardCooldown = 140;
        if (!ws.isVariantDefeated(0)) {
            // Dread-Brine (Doctor Doom) hazard: volcanic fissure flare under players
            for (ServerPlayer sp : conv.players()) {
                conv.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 0.2, sp.getZ(), 18, 1.4, 0.2, 1.4, 0.04);
                conv.sendParticles(ParticleTypes.LAVA, sp.getX(), sp.getY() + 0.3, sp.getZ(), 8, 1.0, 0.3, 1.0, 0.05);
            }
            conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 1, 0, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8f, 0.65f);
        } else if (!ws.isVariantDefeated(1)) {
            // Chrono-Brine hazard: temporal slow pulse
            for (ServerPlayer sp : conv.players()) {
                sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
                conv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 0.8, sp.getZ(), 14, 1.8, 0.6, 1.8, 0.02);
            }
            conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 1, 0, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.0f, 0.8f);
        } else if (!ws.isVariantDefeated(2)) {
            // Phantom-Brine hazard: spectral sky flicker
            for (ServerPlayer sp : conv.players()) {
                ServerPlayNetworking.send(sp, new IncursionPackets.AtmospherePayload(3, 1.0f, 22));
                conv.sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 14, 1.5, 0.8, 1.5, 0.08);
            }
        }
    }

    private static void tickWaveSpawner(ServerLevel conv, IncursionWorldState ws) {
        tickWaveSpawner(conv, ws, IncursionConfig.get().max_concurrent_hostiles);
    }

    private static void tickWaveSpawner(ServerLevel conv, IncursionWorldState ws, int cap) {
        if (--spawnCooldown > 0) {
            return;
        }
        spawnCooldown = 35;
        int active = conv.getEntitiesOfClass(
            AbstractHerobrineEntity.class,
            new AABB(-96, 0, -96, 96, 220, 96),
            e -> !(e instanceof HerobrineEntities.HerobrinePrimeEntity)
                && !(e instanceof HerobrineEntities.DreadBrineEntity)
                && !(e instanceof HerobrineEntities.ChronoBrineEntity)
                && !(e instanceof HerobrineEntities.PhantomBrineEntity)
        ).size();
        if (active >= cap) {
            return;
        }
        int toSpawn = Math.min(4, cap - active);
        for (int i = 0; i < toSpawn; i++) {
            int pillar = conv.getRandom().nextInt(8);
            double ang = (Math.PI * 2.0 * pillar) / 8.0;
            double sx = Math.cos(ang) * 28.0 + (conv.getRandom().nextDouble() - 0.5) * 3.0;
            double sz = Math.sin(ang) * 28.0 + (conv.getRandom().nextDouble() - 0.5) * 3.0;
            int roll = conv.getRandom().nextInt(100);
            AbstractHerobrineEntity mob;
            if (roll < 60) {
                mob = new HerobrineEntities.RiftWalkerEntity(ModRegistry.RIFT_WALKER, conv);
            } else if (roll < 85) {
                mob = new HerobrineEntities.GlitchWatcherEntity(ModRegistry.GLITCH_WATCHER, conv);
            } else {
                mob = new HerobrineEntities.RiftJuggernautEntity(ModRegistry.RIFT_JUGGERNAUT, conv);
            }
            mob.snapTo(sx, ArenaStructurePlacer.ARENA_Y + 1.0, sz, 0, 0);
            conv.addFreshEntity(mob);
            conv.sendParticles(ParticleTypes.REVERSE_PORTAL, sx, ArenaStructurePlacer.ARENA_Y + 1.2, sz, 10, 0.4, 0.7, 0.4, 0.08);
        }
    }

    private static void spawnDreadBrineOpener(ServerLevel conv) {
        var dread = new HerobrineEntities.DreadBrineEntity(ModRegistry.VARIANT_DREAD_BRINE, conv);
        dread.snapTo(0.5, ArenaStructurePlacer.ARENA_Y + 2.0, -18.0, 0, 0);
        conv.addFreshEntity(dread);
        conv.sendParticles(ParticleTypes.EXPLOSION, 0.5, ArenaStructurePlacer.ARENA_Y + 2.0, -18.0, 5, 1.0, 1.0, 1.0, 0.05);
        for (ServerPlayer sp : conv.players()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #4: BARON OF ASH",
                "DREAD-BRINE (DOOM)",
                "Doom does not share reality with weaklings. Kneel — or be cinder.",
                0xFF3333,
                95
            ));
        }
    }

    private static void spawnDualVariants(ServerLevel conv, boolean spawnChrono, boolean spawnPhantom) {
        if (spawnChrono) {
            var chrono = new HerobrineEntities.ChronoBrineEntity(ModRegistry.VARIANT_CHRONO_BRINE, conv);
            chrono.snapTo(-18.0, ArenaStructurePlacer.ARENA_Y + 1.0, 0.5, -90, 0);
            conv.addFreshEntity(chrono);
        }
        if (spawnPhantom) {
            var phantom = new HerobrineEntities.PhantomBrineEntity(ModRegistry.VARIANT_PHANTOM_BRINE, conv);
            phantom.snapTo(18.0, ArenaStructurePlacer.ARENA_Y + 1.0, 0.5, 90, 0);
            conv.addFreshEntity(phantom);
        }
    }

    private static void spawnStage3OverchargedPrime(MinecraftServer server, ServerLevel conv) {
        stage3BossSpawned = true;
        var prime = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, conv);
        prime.setOvercharged(true);
        prime.snapTo(0.5, ArenaStructurePlacer.ARENA_Y + 2.0, 0.5, 0, 0);
        conv.addFreshEntity(prime);
        RpgManager.sendBossBanner(server, "PRIME HEROBRINE", "GOD EMPEROR OF THE FINAL INCURSION", 0xFFD24D, 100);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                "ISSUE #4: FINALE",
                "PRIME HEROBRINE",
                "ENOUGH! I will carve a universe out of your ashes!",
                0xFF1F4E,
                100
            ));
        }
        broadcast(server, "§4§l[STAGE 3 — PRIME HEROBRINE OVERCHARGED] §r§cCharge the Coalition Horn to shatter his rift shield!");
        conv.playSound(null, 0, ArenaStructurePlacer.ARENA_Y + 2, 0, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0f, 0.5f);
        CutsceneDirector.startMegawarReveal(server, conv);
    }

    public static boolean triggerCombinedUltimate(ServerLevel level, ServerPlayer caller) {
        MinecraftServer server = level.getServer();
        ServerLevel conv = ConvergenceDimensionManager.getIfOpen(server);
        if (conv == null || !conv.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            conv = ConvergenceDimensionManager.getOrOpen(server);
        }
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        if (ws.getPhase() != IncursionPhase.MEGAWAR) {
            return false;
        }
        if (ws.getTeamUpCharge() < 100) {
            caller.sendSystemMessage(Component.literal("§eCoalition Team-Up Charge: §f" + ws.getTeamUpCharge() + "% §7(need 100%)"));
            return false;
        }
        AABB arena = new AABB(-96, 0, -96, 96, 220, 96);
        List<AbstractHerobrineEntity> bosses = conv.getEntitiesOfClass(
            AbstractHerobrineEntity.class,
            arena,
            e -> e.isAlive() && (
                e instanceof HerobrineEntities.HerobrinePrimeEntity
                || e instanceof HerobrineEntities.DreadBrineEntity
                || e instanceof HerobrineEntities.ChronoBrineEntity
                || (e instanceof HerobrineEntities.PhantomBrineEntity pb && !pb.isClone())
            )
        );
        if (bosses.isEmpty()) {
            caller.sendSystemMessage(Component.literal("§7No Megawar boss is present in the arena to strike."));
            return false;
        }
        bosses.sort((a, b) -> {
            boolean ap = a instanceof HerobrineEntities.HerobrinePrimeEntity p && p.isOvercharged();
            boolean bp = b instanceof HerobrineEntities.HerobrinePrimeEntity p && p.isOvercharged();
            return Boolean.compare(bp, ap);
        });
        LivingEntity primary = bosses.get(0);
        ws.setTeamUpCharge(0);

        for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, arena)) {
            if (!hero.getFaction().isAlliedWithPlayer() || !hero.isAlive()) {
                continue;
            }
            hero.performCombinedUltimateBurst(conv, primary);
            hero.heal(25.0f);
        }
        if (primary instanceof HerobrineEntities.HerobrinePrimeEntity prime) {
            prime.shatterRiftShield(conv, 65.0f);
        } else if (primary != null) {
            primary.hurtServer(conv, conv.damageSources().magic(), 55.0f);
        }
        for (AbstractHerobrineEntity mob : conv.getEntitiesOfClass(AbstractHerobrineEntity.class, arena)) {
            if (mob == primary || mob instanceof HerobrineEntities.PhantomBrineEntity pb && pb.isClone()) {
                continue;
            }
            mob.hurtServer(conv, conv.damageSources().magic(), 20.0f);
        }
        for (ServerPlayer sp : conv.players()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.VisualPulsePayload(0xFFD24D, 35));
            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(1.2f, 26, 14.0f));
            if (primary != null) {
                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) primary.getX(), (float) primary.getY() + 0.4f, (float) primary.getZ(), 0f, 16.0f, 0xFFD24D, 28));
                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(2, (float) primary.getX(), (float) primary.getY(), (float) primary.getZ(), 0f, 2.8f, 0xFFD24D, 34));
                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(1, (float) primary.getX(), (float) primary.getY() + 1.5f, (float) primary.getZ(), 0f, 5.5f, 0xFFE680, 18));
            }
            ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                "COALITION ULTIMATE",
                "ALL EIGHT HEROES",
                "Together — BREAK HIM!",
                0xFFD24D,
                65
            ));
            sp.sendSystemMessage(Component.literal("§6§l[COALITION ULTIMATE] §r§eAll 8 heroes unleash a synchronized strike!"));
        }
        conv.playSound(null, caller.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0f, 0.8f);
        return true;
    }

    private static void completeVictory(MinecraftServer server, ServerLevel conv, IncursionWorldState ws) {
        ws.setPhase(IncursionPhase.VICTORY);
        ws.setSkyMood(4);
        ws.incrementRunCounter();

        // Reward chest at arena center
        BlockPos chestPos = new BlockPos(0, ArenaStructurePlacer.ARENA_Y + 1, 2);
        conv.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        if (conv.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.NETHERITE_INGOT, 4));
            chest.setItem(1, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 3));
            chest.setItem(2, new ItemStack(Items.NETHER_STAR, 2));
            chest.setItem(3, new ItemStack(Items.DIAMOND_BLOCK, 2));
            chest.setItem(4, new ItemStack(ModRegistry.RECALL_EMBLEM, 1));
        }
        AdvancementHolder adv = server.getAdvancements().get(ADV_VICTORY);
        RpgManager.sendBossBanner(server, "INCURSION SEVERED", "BOTH REALITIES ENDURE", 0xFFE680, 120);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (adv != null) {
                sp.getAdvancements().award(adv, "defeated_prime");
            }
            if (!sp.getInventory().contains(new ItemStack(ModRegistry.RECALL_EMBLEM))) {
                sp.getInventory().add(new ItemStack(ModRegistry.RECALL_EMBLEM));
            }
            ServerPlayNetworking.send(sp, new IncursionPackets.AtmospherePayload(4, 1.0f, 50));
            ServerPlayNetworking.send(sp, new IncursionPackets.VisualPulsePayload(0xFFF0A6, 50));
            ServerPlayNetworking.send(sp, new IncursionPackets.ComicCaptionPayload(
                "EPILOGUE: SECRET WARS",
                "IRON SOVEREIGN (EARTH-B)",
                "Our Earth owes you everything. Take this Recall Emblem — should the sky ever bleed again.",
                0x38E8FF,
                130
            ));
            sp.sendSystemMessage(Component.literal("§a§l[VICTORY] §r§ePrime Herobrine has fallen. Earth-B salutes and gifts you the Multiverse Recall Emblem!"));
            sp.sendSystemMessage(Component.literal("§bClaim the reward chest and interact with the center Rift Anchor (or use the Emblem) to return home."));
        }
        // Run golden dawn Epilogue cutscene BEFORE dismissing Earth-B and deleting the arena!
        CutsceneDirector.startEpilogueVictory(server, conv, () -> {
            for (AbstractHeroEntity hero : conv.getEntitiesOfClass(AbstractHeroEntity.class, new AABB(-96, 0, -96, 96, 220, 96))) {
                if (hero.isEarthB()) {
                    conv.sendParticles(ParticleTypes.END_ROD, hero.getX(), hero.getY() + 1.0, hero.getZ(), 20, 0.4, 0.6, 0.4, 0.1);
                    hero.discard();
                }
            }
            if (IncursionConfig.get().delete_temporary_arena_on_victory) {
                ConvergenceDimensionManager.deleteOrClose(server, true);
            }
        });
    }

    private static void ensureAllEightCoalitionHeroes(ServerLevel conv) {
        AABB arena = new AABB(-96, 0, -96, 96, 220, 96);
        for (int i = 0; i < 4; i++) {
            final int primeIdx = i;
            var primes = conv.getEntitiesOfClass(AbstractHeroEntity.class, arena, h -> h.getHeroIndex() == primeIdx);
            if (primes.isEmpty()) {
                AbstractHeroEntity hero = ModRegistry.createPrimeHero(i, conv);
                hero.setFaction(HeroFaction.COALITION_ALLY);
                hero.snapTo(-10.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.0, 0, 0);
                conv.addFreshEntity(hero);
            } else {
                for (AbstractHeroEntity hero : primes) {
                    hero.rallyToCoalition(conv);
                }
            }
            final int bIdx = i + 4;
            var rivals = conv.getEntitiesOfClass(AbstractHeroEntity.class, arena, h -> h.getHeroIndex() == bIdx);
            if (rivals.isEmpty()) {
                AbstractHeroEntity hero = ModRegistry.createEarthBHero(i, conv);
                hero.setFaction(HeroFaction.COALITION_ALLY);
                hero.snapTo(10.0, ArenaStructurePlacer.ARENA_Y + 1.0, (i - 1.5) * 4.0, 0, 0);
                conv.addFreshEntity(hero);
            } else {
                for (AbstractHeroEntity hero : rivals) {
                    hero.rallyToCoalition(conv);
                }
            }
        }
    }

    private static void broadcast(MinecraftServer server, String msg) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }
}
