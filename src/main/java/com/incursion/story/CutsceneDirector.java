package com.incursion.story;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionWorldState;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Genshin Impact-style real-time 3D Cutscene Sequencer.
 * Drives sweeping camera rails, live actor choreography (including the Full Netherite player
 * dashing in and visibly damaging Herobrine!), branching dialogue choices, and smooth handoff.
 */
public final class CutsceneDirector {
    private static String activeId = null;
    private static int step = 0;
    private static int stepTicks = 0;
    private static boolean awaitingInput = false;
    private static boolean scriptedHitAllowed = false;
    private static UUID actorHeroUuid = null;
    private static UUID focusBossUuid = null;
    private static UUID primaryPlayerUuid = null;
    private static BlockPos anchorOrigin = BlockPos.ZERO;
    private static int lastChoice = 0;
    private static Runnable onFinishCallback = null;
    private static boolean prologueDamageApplied = false;

    private CutsceneDirector() {
    }

    public static boolean isCutsceneActive() {
        return activeId != null;
    }

    public static boolean isScriptedHitAllowed() {
        return scriptedHitAllowed;
    }

    public static boolean isEntityProtected(Entity entity) {
        if (activeId == null) {
            return false;
        }
        if (entity instanceof Player) {
            return true;
        }
        if (focusBossUuid != null && entity.getUUID().equals(focusBossUuid)) {
            return true;
        }
        if (actorHeroUuid != null && entity.getUUID().equals(actorHeroUuid)) {
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Prologue: Full Netherite Hero vs Prime Herobrine
    // -------------------------------------------------------------------------
    public static void startPrologue(MinecraftServer server, ServerPlayer player) {
        ServerLevel ow = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(ow);
        ws.setPrologueDone(false);
        ws.setSkyMood(1);

        BlockPos raw = player.blockPosition();
        int groundY = Math.max(66, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, raw.getX(), raw.getZ()));
        BlockPos center = new BlockPos(raw.getX(), groundY, raw.getZ());
        ArenaStructurePlacer.buildPrologueShrine(ow, center);
        ws.setPrologueCenter(center);

        // Clear any stray older Herobrine around the shrine before placing fresh actor
        for (HerobrineEntities.HerobrinePrimeEntity old : ow.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new AABB(center).inflate(48.0))) {
            old.discard();
        }

        // Equip Full Netherite story gear & position player facing North (-Z)
        StoryLockManager.equipNetheriteStoryLoadout(player);
        double px = center.getX() + 0.5;
        double py = center.getY() + 0.05;
        double pz = center.getZ() + 6.5;
        player.teleportTo(ow, px, py, pz, Set.of(), 180.0f, 0.0f, false);

        // Spawn Prime Herobrine directly opposite facing South (+Z)
        HerobrineEntities.HerobrinePrimeEntity prime = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, ow);
        prime.snapTo(center.getX() + 0.5, center.getY() + 0.05, center.getZ() - 4.5, 0.0f, 0.0f);
        prime.setLevitating(true);
        prime.setNoGravity(true);
        ow.addFreshEntity(prime);

        activeId = "prologue_opening";
        step = 0;
        stepTicks = 0;
        awaitingInput = false;
        prologueDamageApplied = false;
        anchorOrigin = center;
        primaryPlayerUuid = player.getUUID();
        focusBossUuid = prime.getUUID();
        actorHeroUuid = null;
        lastChoice = 0;
        onFinishCallback = () -> finishPrologue(server, ow, prime, ws);

        broadcastAtmosphere(server, 1, 0.72f, 24);
        sendPrologueStep(server, ow, prime, player);
    }

    private static void sendPrologueStep(MinecraftServer server, ServerLevel ow, LivingEntity prime, ServerPlayer player) {
        float cx = anchorOrigin.getX() + 0.5f;
        float cy = anchorOrigin.getY() + 0.0f;
        float cz = anchorOrigin.getZ() + 0.5f;

        if (step == 0) {
            // Beat 0: Wide sweeping low-angle orbit over the ruined plaza
            awaitingInput = false;
            stepTicks = 64;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 0,
                "NARRATOR", "PROLOGUE  •  EARTH-PRIME",
                "Above the shattered plaza, a single silhouette tears the horizon open.",
                0xFFD24D, "", "",
                cx - 9.5f, cy + 3.2f, cz + 11.5f,
                cx + 7.5f, cy + 2.5f, cz + 4.5f,
                cx, cy + 1.6f, cz - 1.5f,
                cx, cy + 1.8f, cz - 2.0f,
                64, false, true, 16
            ));
            ow.playSound(null, anchorOrigin, SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.9f, 0.55f);
        } else if (step == 1) {
            // Beat 1: Sweeping over-the-shoulder action shot — Hero dashes in and SLASHES Herobrine!
            awaitingInput = false;
            stepTicks = 50;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 1,
                "EARTH-PRIME", "OPENING STRIKE",
                "You lunge forward, Netherite blade blazing against the rift!",
                0x38E8FF, "", "",
                cx - 5.2f, cy + 2.2f, cz + 6.5f,
                cx + 3.8f, cy + 1.9f, cz - 0.5f,
                cx, cy + 1.3f, cz - 2.0f,
                cx, cy + 1.5f, cz - 4.2f,
                50, false, true, 0
            ));
        } else if (step == 2) {
            // Beat 2: Dramatic low-angle close-up on Herobrine levitating & pushing player back
            awaitingInput = false;
            stepTicks = 56;
            applyPrologueHerobrineCounter(ow, prime, player);
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 2,
                "PRIME HEROBRINE", "GOD EMPEROR",
                "Hmph... sharp steel.",
                0xFF2B5C, "", "",
                cx + 2.8f, cy + 1.2f, cz - 1.2f,
                cx - 2.4f, cy + 2.9f, cz - 0.8f,
                cx, cy + 2.0f, cz - 4.5f,
                cx, cy + 2.5f, cz - 4.8f,
                56, false, true, 0
            ));
        } else if (step == 3) {
            // Beat 3: Genshin-style interactive branching dialogue choice!
            awaitingInput = true;
            stepTicks = 0;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 3,
                "PRIME HEROBRINE", "GOD EMPEROR",
                "You wear the dark steel of a dying world... and still you dare draw blood from me?",
                0xFF2B5C,
                "I'll finish this right here.",
                "Why are you tearing the sky?",
                cx - 3.6f, cy + 2.3f, cz + 8.0f,
                cx - 2.2f, cy + 2.4f, cz + 6.6f,
                cx, cy + 1.9f, cz - 3.6f,
                cx, cy + 2.1f, cz - 4.2f,
                120, true, true, 0
            ));
        } else if (step == 4) {
            // Beat 4: Branching reply
            awaitingInput = true;
            stepTicks = 0;
            String reply = lastChoice == 0
                ? "Bold words for a single mortal. Show me whether your blade survives the end of two Earths."
                : "Because one Earth is a flaw. Collide them, burn the weak, and crown the survivor.";
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 4,
                "PRIME HEROBRINE", "GOD EMPEROR",
                reply,
                0xFF2B5C, "", "",
                cx + 2.2f, cy + 2.0f, cz + 5.8f,
                cx + 3.4f, cy + 2.3f, cz + 7.2f,
                cx, cy + 1.9f, cz - 3.8f,
                cx, cy + 2.0f, cz - 4.2f,
                120, true, true, 0
            ));
        } else {
            endCurrentCutscene(server);
        }
    }

    private static void applyPrologueHeroSlash(ServerLevel ow, LivingEntity prime, ServerPlayer player) {
        if (prologueDamageApplied) {
            return;
        }
        prologueDamageApplied = true;
        double cx = anchorOrigin.getX() + 0.5;
        double cy = anchorOrigin.getY() + 0.05;
        double cz = anchorOrigin.getZ() + 0.5;

        // Place Netherite hero cleanly right in front of Herobrine and swing sword
        player.teleportTo(ow, cx, cy, cz - 2.2, Set.of(), 180.0f, -6.0f, false);
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);

        // Apply REAL visible hurt flash + knockback + scripted opening damage (10 hearts -> 7 hearts!)
        scriptedHitAllowed = true;
        try {
            prime.hurtServer(ow, ow.damageSources().playerAttack(player), 4.0f);
            float woundedHp = Math.min(14.0f, prime.getMaxHealth() * 0.70f);
            if (prime.getHealth() > woundedHp) {
                prime.setHealth(woundedHp);
            }
        } finally {
            scriptedHitAllowed = false;
        }

        ow.sendParticles(ParticleTypes.SWEEP_ATTACK, prime.getX(), prime.getY() + 1.15, prime.getZ() + 0.4, 3, 0.25, 0.15, 0.25, 0.0);
        ow.sendParticles(ParticleTypes.CRIT, prime.getX(), prime.getY() + 1.2, prime.getZ(), 26, 0.55, 0.65, 0.55, 0.28);
        ow.sendParticles(ParticleTypes.END_ROD, prime.getX(), prime.getY() + 1.2, prime.getZ(), 18, 0.45, 0.55, 0.45, 0.14);
        ow.playSound(null, prime.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.4f, 0.85f);
        ow.playSound(null, prime.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.7f, 1.35f);
        for (ServerPlayer sp : ow.players()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.VisualPulsePayload(0xFFFFFF, 10));
            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(1, (float) prime.getX(), (float) prime.getY() + 1.2f, (float) prime.getZ() + 0.5f, 180.0f, 3.8f, 0x38E8FF, 14));
            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) prime.getX(), (float) prime.getY() + 0.25f, (float) prime.getZ(), 0f, 6.2f, 0xFFD24D, 18));
            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.95f, 14, 12.0f));
        }
    }

    private static void applyPrologueHerobrineCounter(ServerLevel ow, LivingEntity prime, ServerPlayer player) {
        double cx = anchorOrigin.getX() + 0.5;
        double cy = anchorOrigin.getY() + 0.05;
        double cz = anchorOrigin.getZ() + 0.5;

        // Visual lightning + radial pushback putting player back into fighting stance at +6.0
        LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, ow);
        bolt.snapTo(prime.getX(), prime.getY(), prime.getZ());
        bolt.setVisualOnly(true);
        ow.addFreshEntity(bolt);

        ow.sendParticles(ParticleTypes.REVERSE_PORTAL, prime.getX(), prime.getY() + 1.4, prime.getZ(), 32, 0.8, 1.0, 0.8, 0.18);
        ow.sendParticles(ParticleTypes.EXPLOSION, cx, cy + 1.0, cz - 2.0, 3, 0.9, 0.6, 0.9, 0.05);
        ow.playSound(null, prime.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.2f, 0.6f);

        player.teleportTo(ow, cx, cy, cz + 5.8, Set.of(), 180.0f, -4.0f, false);
        for (ServerPlayer sp : ow.players()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.VisualPulsePayload(0xFF1F4E, 14));
            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) prime.getX(), (float) prime.getY() + 0.3f, (float) prime.getZ(), 0f, 8.5f, 0xFF2B5C, 22));
            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(3, (float) prime.getX(), (float) prime.getY() + 10.0f, (float) prime.getZ(), 0f, 14.0f, 0xB026FF, 45));
            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.85f, 16, 8.0f));
        }
    }

    private static void finishPrologue(MinecraftServer server, ServerLevel ow, LivingEntity prime, IncursionWorldState ws) {
        ws.setPrologueDone(true);
        // Ensure Skip still wounds Herobrine and positions player cleanly!
        if (prime != null && prime.isAlive()) {
            if (!prologueDamageApplied) {
                float woundedHp = Math.min(14.0f, prime.getMaxHealth() * 0.70f);
                if (prime.getHealth() > woundedHp) {
                    prime.setHealth(woundedHp);
                }
            }
            if (prime instanceof HerobrineEntities.HerobrinePrimeEntity p) {
                p.setLevitating(false);
                p.setNoGravity(false);
                p.snapTo(anchorOrigin.getX() + 0.5, anchorOrigin.getY() + 0.05, anchorOrigin.getZ() - 4.5, 0.0f, 0.0f);
                ServerPlayer sp = primaryPlayerUuid == null ? null : server.getPlayerList().getPlayer(primaryPlayerUuid);
                if (sp != null) {
                    p.setTarget(sp);
                }
            }
        }
        RpgManager.sendBossBanner(server, "PRIME HEROBRINE", "BREAK HIS FINAL BREATH  •  [V] DODGE-ROLL", 0xFF2B5C, 80);
    }

    // -------------------------------------------------------------------------
    // Act I..IV Cutscenes
    // -------------------------------------------------------------------------
    public static void startFinalBreathCutscene(MinecraftServer server, LivingEntity herobrine) {
        if (activeId != null) {
            return;
        }
        activeId = "final_breath";
        step = 0;
        stepTicks = 0;
        awaitingInput = false;
        focusBossUuid = herobrine.getUUID();
        actorHeroUuid = null;
        anchorOrigin = herobrine.blockPosition();
        onFinishCallback = null;

        float x = (float) herobrine.getX();
        float y = (float) herobrine.getY();
        float z = (float) herobrine.getZ();
        sendFrame(server, new IncursionPackets.CutsceneFramePayload(
            activeId, 0,
            "PRIME HEROBRINE", "ISSUE #1: THE FINAL INCURSION",
            "If this Earth will not kneel to endure... then another shall consume it.",
            0xFF2B5C, "", "",
            x + 5.8f, y + 1.2f, z + 7.2f,
            x - 6.4f, y + 3.4f, z + 6.0f,
            x, y + 1.6f, z,
            x, y + 3.1f, z,
            80, false, true, 6
        ));
    }

    public static void startRecruitIntro(MinecraftServer server, ServerPlayer player, int heroIndex, AbstractHeroEntity hero) {
        if (activeId != null) {
            return;
        }
        String name = switch (heroIndex) {
            case 0 -> "VANGUARD";
            case 1 -> "APEX MK";
            case 2 -> "ASTRAL WARDEN";
            default -> "TITAN BREAKER";
        };
        String line = switch (heroIndex) {
            case 0 -> "Another breach! Clear these Rift Walkers and my shield stands with you.";
            case 1 -> "Arc reactor's dead. Feed 3 Redstone Dust into the pylon before they overrun us!";
            case 2 -> "Three Stasis Locks pin me between realities. Shatter all three crystals!";
            default -> "Show me you can take a hit before the sky collapses. Survive 45 seconds.";
        };
        int accent = switch (heroIndex) {
            case 0 -> 0x3D8BFF;
            case 1 -> 0xFFD24D;
            case 2 -> 0xB85CFF;
            default -> 0x54D954;
        };

        activeId = "recruit_" + heroIndex;
        step = 0;
        stepTicks = 0;
        awaitingInput = true;
        actorHeroUuid = hero.getUUID();
        focusBossUuid = null;
        primaryPlayerUuid = player.getUUID();
        anchorOrigin = hero.blockPosition();
        onFinishCallback = null;

        float hx = (float) hero.getX();
        float hy = (float) hero.getY();
        float hz = (float) hero.getZ();
        sendFrame(server, new IncursionPackets.CutsceneFramePayload(
            activeId, 0,
            name, "EARTH-PRIME  •  SIGNAL SITE #" + (heroIndex + 1),
            line, accent,
            "I'm on it.", "Hold the line!",
            hx - 4.5f, hy + 2.2f, hz + 5.8f,
            hx + 3.2f, hy + 1.8f, hz + 4.4f,
            hx, hy + 1.35f, hz,
            hx, hy + 1.55f, hz,
            90, true, true, 8
        ));
    }

    public static void startClashIntro(MinecraftServer server, ServerLevel conv) {
        activeId = "clash_intro";
        step = 0;
        stepTicks = 0;
        awaitingInput = false;
        focusBossUuid = null;
        actorHeroUuid = null;
        anchorOrigin = new BlockPos(0, ArenaStructurePlacer.ARENA_Y, 0);
        onFinishCallback = null;
        sendClashStep(server);
    }

    private static void sendClashStep(MinecraftServer server) {
        float y = ArenaStructurePlacer.ARENA_Y;
        if (step == 0) {
            awaitingInput = false;
            stepTicks = 64;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 0,
                "NARRATOR", "ISSUE #3: BATTLEWORLD",
                "Earth-Prime and Earth-B stare across the fault line. Neither believes the other should live.",
                0x38E8FF, "", "",
                -22.0f, y + 6.5f, 18.0f,
                22.0f, y + 4.8f, 15.0f,
                -10.0f, y + 1.8f, 0.0f,
                14.0f, y + 1.8f, 0.0f,
                64, false, true, 12
            ));
        } else if (step == 1) {
            awaitingInput = true;
            stepTicks = 0;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 1,
                "IRON SOVEREIGN", "EARTH-B RIVAL LEADER",
                "We ran the projections. One Earth survives this collision — and it won't be yours.",
                0x38E8FF,
                "Stand down — we can save both!",
                "Then fight us!",
                22.0f, y + 2.5f, 7.5f,
                19.5f, y + 2.1f, 5.2f,
                15.5f, y + 1.6f, 0.0f,
                16.0f, y + 1.7f, -0.5f,
                120, true, true, 0
            ));
        } else {
            endCurrentCutscene(server);
        }
    }

    public static void startMegawarReveal(MinecraftServer server, ServerLevel conv) {
        activeId = "megawar_reveal";
        step = 0;
        stepTicks = 76;
        awaitingInput = false;
        focusBossUuid = null;
        actorHeroUuid = null;
        anchorOrigin = new BlockPos(0, ArenaStructurePlacer.ARENA_Y, 0);
        onFinishCallback = null;

        float y = ArenaStructurePlacer.ARENA_Y;
        sendFrame(server, new IncursionPackets.CutsceneFramePayload(
            activeId, 0,
            "PRIME HEROBRINE", "ISSUE #4: GOD EMPEROR",
            "Kneel, insects. I did not weld two Earths together to lose my throne to them!",
            0xFFD24D, "", "",
            0.0f, y + 2.0f, 18.0f,
            -9.0f, y + 7.5f, 15.0f,
            0.0f, y + 2.0f, 0.0f,
            0.0f, y + 5.8f, 0.0f,
            76, false, true, 10
        ));
    }

    public static void startEpilogueVictory(MinecraftServer server, ServerLevel conv, Runnable afterEpilogue) {
        activeId = "epilogue_victory";
        step = 0;
        stepTicks = 0;
        awaitingInput = true;
        focusBossUuid = null;
        actorHeroUuid = null;
        anchorOrigin = new BlockPos(0, ArenaStructurePlacer.ARENA_Y, 0);
        onFinishCallback = () -> {
            if (afterEpilogue != null) {
                afterEpilogue.run();
            }
            StoryLockManager.unlockStoryFreedom(server);
        };

        float y = ArenaStructurePlacer.ARENA_Y;
        sendFrame(server, new IncursionPackets.CutsceneFramePayload(
            activeId, 0,
            "IRON SOVEREIGN", "EPILOGUE  •  SECRET WARS",
            "Our Earth owes you everything. Take this Recall Emblem — should the sky ever bleed again.",
            0xFFE680,
            "May both worlds endure.",
            "Call us when you need us.",
            -12.0f, y + 5.5f, 12.0f,
            12.0f, y + 7.0f, 12.0f,
            0.0f, y + 1.8f, 0.0f,
            0.0f, y + 2.6f, 0.0f,
            130, true, true, 12
        ));
    }

    // -------------------------------------------------------------------------
    // Tick & Networking
    // -------------------------------------------------------------------------
    public static void tick(MinecraftServer server) {
        if (activeId == null) {
            return;
        }
        // Choreographed live actor motion during Prologue Beat 1 (Dash-In + Slash!)
        if ("prologue_opening".equals(activeId) && step == 1) {
            ServerPlayer player = primaryPlayerUuid == null ? null : server.getPlayerList().getPlayer(primaryPlayerUuid);
            LivingEntity prime = findFocusBoss(server);
            if (player != null && prime != null && player.level() instanceof ServerLevel ow) {
                int elapsed = 50 - stepTicks;
                if (elapsed <= 18) {
                    double t = elapsed / 18.0;
                    double cx = anchorOrigin.getX() + 0.5;
                    double cy = anchorOrigin.getY() + 0.05;
                    double cz = anchorOrigin.getZ() + 0.5;
                    double pz = (cz + 6.5) + ((cz - 2.2) - (cz + 6.5)) * t;
                    player.teleportTo(ow, cx, cy, pz, Set.of(), 180.0f, -3.0f, false);
                    ow.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.25, pz + 0.3, 2, 0.15, 0.05, 0.15, 0.02);
                } else if (elapsed == 19) {
                    applyPrologueHeroSlash(ow, prime, player);
                }
            }
        }

        if (!awaitingInput && stepTicks > 0) {
            stepTicks--;
            if (stepTicks == 0) {
                advance(server);
            }
        }
    }

    public static void handleClientAction(ServerPlayer sender, int action, int choiceIndex) {
        if (activeId == null) {
            return;
        }
        MinecraftServer server = sender.level().getServer();
        if (action == 2) {
            // Skip cutscene cleanly
            endCurrentCutscene(server);
            return;
        }
        if (action == 1) {
            lastChoice = choiceIndex == 1 ? 1 : 0;
            IncursionWorldState.get(server.overworld()).setLastDialogueChoice(lastChoice);
            advance(server);
        } else if (action == 0 && awaitingInput) {
            advance(server);
        }
    }

    private static void advance(MinecraftServer server) {
        step++;
        if ("prologue_opening".equals(activeId)) {
            ServerPlayer player = primaryPlayerUuid == null ? null : server.getPlayerList().getPlayer(primaryPlayerUuid);
            LivingEntity prime = findFocusBoss(server);
            if (player != null && prime != null) {
                sendPrologueStep(server, server.overworld(), prime, player);
            } else {
                endCurrentCutscene(server);
            }
        } else if ("clash_intro".equals(activeId)) {
            sendClashStep(server);
        } else {
            endCurrentCutscene(server);
        }
    }

    public static void endCurrentCutscene(MinecraftServer server) {
        if (activeId == null) {
            return;
        }
        String finished = activeId;
        Runnable cb = onFinishCallback;
        activeId = null;
        step = 0;
        stepTicks = 0;
        awaitingInput = false;
        onFinishCallback = null;

        var endPkt = new IncursionPackets.CutsceneEndPayload(finished, 14);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, endPkt);
        }
        if (cb != null) {
            cb.run();
        }
        focusBossUuid = null;
        actorHeroUuid = null;
    }

    private static LivingEntity findFocusBoss(MinecraftServer server) {
        if (focusBossUuid == null) {
            return null;
        }
        for (ServerLevel sl : server.getAllLevels()) {
            if (sl.getEntity(focusBossUuid) instanceof LivingEntity le) {
                return le;
            }
        }
        return null;
    }

    private static void sendFrame(MinecraftServer server, IncursionPackets.CutsceneFramePayload payload) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, payload);
        }
    }

    private static void broadcastAtmosphere(MinecraftServer server, int mood, float intensity, int flashTicks) {
        var pkt = new IncursionPackets.AtmospherePayload(mood, intensity, flashTicks);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, pkt);
        }
    }
}
