package com.incursion.story;

import com.incursion.dimension.ArenaStructurePlacer;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.state.IncursionWorldState;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Genshin Impact-style real-time 3D Cutscene Sequencer with multi-bone keyframe poses.
 * Prologue choreography (Solo & distinct Co-op Group formations):
 *   Beat 0: Establishing wide sweep around ruined shrine
 *   Beat 1: Charge run -> Herobrine 1-hand block -> knockback slide
 *   Beat 2: Traveler-vs-Wanderer flank dash behind Herobrine (Co-op splits left/right pincer!)
 *   Beat 3: Herobrine snaps 180 deg & unleashes dark purple slash / group repulsion wave
 *   Beat 4: Mid-air jump slow-mo -> Bow draw -> REAL Arrow volley dropping Herobrine 180 -> 135 HP!
 *   Beat 5: Superhero landing crouch + branching Genshin dialogue choice -> 1-2 minute Boss Fight!
 *
 * Also includes the post-Final-Breath "UNKNOWN SIGNAL" Comms Call panning up to the
 * colliding 3D Cube Earths in the dark destruction sky!
 */
public final class CutsceneDirector {
    private static final int POSE_NONE = 0;
    private static final int POSE_CHARGE_RUN = 1;
    private static final int POSE_BLOCK_ONE_HAND = 2;
    private static final int POSE_KNOCKBACK_SLIDE = 3;
    private static final int POSE_FLANK_DASH = 4;
    private static final int POSE_SPIN_TURN_SLASH = 5;
    private static final int POSE_AIR_BOW_JUMP = 6;
    private static final int POSE_LAND_CROUCH = 7;

    private static String activeId = null;
    private static int step = 0;
    private static int stepTicks = 0;
    private static int stepMaxTicks = 1;
    private static boolean awaitingInput = false;
    private static boolean scriptedHitAllowed = false;
    private static UUID actorHeroUuid = null;
    private static UUID focusBossUuid = null;
    private static UUID primaryPlayerUuid = null;
    private static final List<UUID> prologueParticipants = new ArrayList<>();
    private static boolean isCoopPrologue = false;
    private static BlockPos anchorOrigin = BlockPos.ZERO;
    private static int lastChoice = 0;
    private static Runnable onFinishCallback = null;
    private static boolean prologueDamageApplied = false;
    private static boolean arrowsFired = false;
    private static boolean blockTriggered = false;
    private static int lastActionTick = -1;
    private static IncursionPackets.CutsceneFramePayload lastFrame = null;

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
    // Prologue: Solo + Co-op Traveler-vs-Wanderer Choreography
    // -------------------------------------------------------------------------
    public static void startPrologue(MinecraftServer server, ServerPlayer initiator) {
        abortCurrentCutscene(server);
        ServerLevel ow = server.overworld();
        IncursionWorldState ws = IncursionWorldState.get(ow);
        ws.setPrologueDone(false);
        ws.setSkyMood(1);

        BlockPos raw = initiator.blockPosition();
        int groundY = Math.max(66, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, raw.getX(), raw.getZ()));
        BlockPos center = new BlockPos(raw.getX(), groundY, raw.getZ());
        ArenaStructurePlacer.buildPrologueShrine(ow, center);
        ws.setPrologueCenter(center);

        for (HerobrineEntities.HerobrinePrimeEntity old : ow.getEntitiesOfClass(HerobrineEntities.HerobrinePrimeEntity.class, new AABB(center).inflate(48.0))) {
            old.discard();
        }

        prologueParticipants.clear();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            StoryLockManager.equipNetheriteStoryLoadout(sp);
            prologueParticipants.add(sp.getUUID());
        }
        if (prologueParticipants.isEmpty()) {
            prologueParticipants.add(initiator.getUUID());
        }
        isCoopPrologue = prologueParticipants.size() >= 2;

        // Place players in formation (Solo centered, Co-op wide arc facing Herobrine!)
        List<ServerPlayer> actors = getProloguePlayers(server);
        for (int i = 0; i < actors.size(); i++) {
            double ox = isCoopPrologue ? ((i - (actors.size() - 1) * 0.5) * 3.0) : 0.0;
            double oz = isCoopPrologue ? (6.8 + Math.abs(ox) * 0.35) : 7.0;
            actors.get(i).teleportTo(ow, center.getX() + 0.5 + ox, center.getY() + 0.05, center.getZ() + 0.5 + oz, Set.of(), 180.0f, 0.0f, false);
        }

        // Spawn Prime Herobrine opposite (180 HP = fair 1-2 minute boss fight!)
        HerobrineEntities.HerobrinePrimeEntity prime = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, ow);
        prime.snapTo(center.getX() + 0.5, center.getY() + 0.05, center.getZ() + 0.5 - 4.0, 0.0f, 0.0f);
        prime.setLevitating(false);
        prime.setNoGravity(true);
        ow.addFreshEntity(prime);

        activeId = "prologue_opening";
        step = 0;
        stepTicks = 0;
        stepMaxTicks = 1;
        awaitingInput = false;
        prologueDamageApplied = false;
        arrowsFired = false;
        blockTriggered = false;
        anchorOrigin = center;
        primaryPlayerUuid = initiator.getUUID();
        focusBossUuid = prime.getUUID();
        actorHeroUuid = null;
        lastChoice = 0;
        onFinishCallback = () -> finishPrologue(server, ow, prime, ws);

        broadcastAtmosphere(server, 1, 0.65f, 24);
        sendPrologueStep(server, ow, prime);
    }

    private static List<ServerPlayer> getProloguePlayers(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (UUID id : prologueParticipants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) {
                list.add(sp);
            }
        }
        return list;
    }

    private static void sendPrologueStep(MinecraftServer server, ServerLevel ow, LivingEntity prime) {
        float cx = anchorOrigin.getX() + 0.5f;
        float cy = anchorOrigin.getY() + 0.0f;
        float cz = anchorOrigin.getZ() + 0.5f;
        List<ServerPlayer> actors = getProloguePlayers(server);

        if (step == 0) {
            // Beat 0: Wide dramatic establishing sweep
            awaitingInput = false;
            stepTicks = stepMaxTicks = 54;
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 0,
                "NARRATOR", isCoopPrologue ? "PROLOGUE  •  CO-OP ASSAULT" : "PROLOGUE  •  EARTH-PRIME",
                isCoopPrologue
                    ? "Your squad converges on the shattered shrine as Herobrine awaits."
                    : "Above the shattered plaza, Herobrine waits in silence.",
                0xFFD24D, "", "",
                cx - 9.8f, cy + 3.4f, cz + 12.2f,
                cx + 7.2f, cy + 2.4f, cz + 5.2f,
                cx, cy + 1.5f, cz - 1.0f,
                cx, cy + 1.6f, cz - 3.2f,
                54, false, true, 14
            ));
            ow.playSound(null, anchorOrigin, SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 0.9f, 0.55f);
        } else if (step == 1) {
            // Beat 1: Players charge in -> Herobrine blocks with 1 hand & pushes everyone back!
            awaitingInput = false;
            blockTriggered = false;
            stepTicks = stepMaxTicks = 50;
            for (ServerPlayer sp : actors) {
                sendPose(server, sp, POSE_CHARGE_RUN, 18);
            }
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 1,
                "PRIME HEROBRINE", isCoopPrologue ? "GROUP BLOCK" : "ONE-HAND BLOCK",
                isCoopPrologue ? "All of you... at once? One hand is enough." : "Pathetic. One hand is enough.",
                0xFF2B5C, "", "",
                cx - 5.4f, cy + 2.0f, cz + 4.8f,
                cx + 4.8f, cy + 1.8f, cz - 1.4f,
                cx, cy + 1.4f, cz - 2.0f,
                cx, cy + 1.5f, cz - 3.5f,
                50, false, true, 0
            ));
        } else if (step == 2) {
            // Beat 2: Genshin Traveler-vs-Wanderer flank dash behind Herobrine!
            awaitingInput = false;
            stepTicks = stepMaxTicks = 44;
            for (ServerPlayer sp : actors) {
                sendPose(server, sp, POSE_FLANK_DASH, 42);
            }
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 2,
                "EARTH-PRIME", isCoopPrologue ? "PINCER FLANK" : "BLINK FLANK",
                isCoopPrologue
                    ? "Your team splits left and right, encircling Herobrine from behind!"
                    : "You slip into a cyan speed-arc, whipping right behind his guard!",
                0x38E8FF, "", "",
                cx + 7.5f, cy + 3.2f, cz + 2.5f,
                cx - 5.5f, cy + 2.4f, cz - 9.8f,
                cx, cy + 1.5f, cz - 4.0f,
                cx, cy + 1.5f, cz - 5.5f,
                44, false, true, 0
            ));
            ow.playSound(null, anchorOrigin, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.55f, 1.9f);
        } else if (step == 3) {
            // Beat 3: Herobrine snaps 180 deg facing behind & handles solo/group with spinning wave!
            awaitingInput = false;
            stepTicks = stepMaxTicks = 42;
            prime.snapTo(cx, cy + 0.05, cz - 4.0, 180.0f, 0.0f);
            sendPose(server, prime, POSE_SPIN_TURN_SLASH, 36);
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 3,
                "PRIME HEROBRINE", isCoopPrologue ? "SWEEP THE SQUAD" : "SNAP COUNTER",
                isCoopPrologue ? "Clever formation. Still too slow!" : "Behind me? Too slow!",
                0xB026FF, "", "",
                cx + 3.6f, cy + 1.4f, cz - 8.6f,
                cx - 4.2f, cy + 2.6f, cz - 7.8f,
                cx, cy + 1.6f, cz - 4.0f,
                cx, cy + 1.7f, cz - 4.2f,
                42, false, true, 0
            ));
            ow.playSound(null, prime.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.0f, 0.7f);
            for (ServerPlayer sp : ow.players()) {
                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(1, (float) prime.getX(), (float) prime.getY() + 1.2f, (float) prime.getZ(), 0f, isCoopPrologue ? 6.5f : 4.2f, 0xB026FF, 16));
                ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) prime.getX(), (float) prime.getY() + 0.3f, (float) prime.getZ(), 0f, isCoopPrologue ? 11.0f : 7.5f, 0xFF2B5C, 18));
                ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.7f, 12, 7.0f));
            }
        } else if (step == 4) {
            // Beat 4: Mid-air jump + bow draw + REAL Arrows slamming straight into Herobrine!
            awaitingInput = false;
            arrowsFired = false;
            stepTicks = stepMaxTicks = 56;
            for (ServerPlayer sp : actors) {
                sendPose(server, sp, POSE_AIR_BOW_JUMP, 50);
            }
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 4,
                "EARTH-PRIME", "AERIAL VOLLEY",
                isCoopPrologue
                    ? "Your squad leaps skyward and unleashes a synchronized arrow barrage!"
                    : "You vault into the air, draw your bow, and loose glowing arrows straight down!",
                0xFFD24D, "", "",
                cx - 4.8f, cy + 6.4f, cz - 11.8f,
                cx + 4.4f, cy + 3.2f, cz - 0.8f,
                cx, cy + 3.8f, cz - 8.2f,
                cx, cy + 1.6f, cz - 4.0f,
                56, false, true, 0
            ));
        } else if (step == 5) {
            // Beat 5: Superhero landing crouch + Genshin branching choice!
            awaitingInput = true;
            stepTicks = stepMaxTicks = 120;
            for (int i = 0; i < actors.size(); i++) {
                double ox = isCoopPrologue ? ((i - (actors.size() - 1) * 0.5) * 3.0) : 0.0;
                actors.get(i).teleportTo(ow, cx + ox, cy + 0.05, cz + 6.0, Set.of(), 180.0f, -4.0f, false);
                sendPose(server, actors.get(i), POSE_LAND_CROUCH, 26);
            }
            prime.snapTo(cx, cy + 0.05, cz - 4.0, 0.0f, 0.0f);
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 5,
                "PRIME HEROBRINE", "GOD EMPEROR",
                "You drew blood from a god in dark steel... now let us see how long you endure.",
                0xFF2B5C,
                "Try blocking that again.",
                "Why are you tearing the sky?",
                cx - 3.6f, cy + 2.3f, cz + 8.6f,
                cx - 2.2f, cy + 2.2f, cz + 7.2f,
                cx, cy + 1.8f, cz - 3.6f,
                cx, cy + 2.0f, cz - 4.0f,
                120, true, true, 0
            ));
        } else if (step == 6) {
            awaitingInput = true;
            stepTicks = stepMaxTicks = 120;
            String reply = lastChoice == 0
                ? "Come, then! I will grind that Netherite to dust beneath two colliding Earths."
                : "One Earth is a flaw. Collide them, burn the weak, and crown the survivor.";
            sendFrame(server, new IncursionPackets.CutsceneFramePayload(
                activeId, 6,
                "PRIME HEROBRINE", "GOD EMPEROR",
                reply,
                0xFF2B5C, "", "",
                cx + 2.6f, cy + 2.0f, cz + 6.4f,
                cx + 3.6f, cy + 2.2f, cz + 7.6f,
                cx, cy + 1.8f, cz - 3.6f,
                cx, cy + 2.0f, cz - 4.0f,
                120, true, true, 0
            ));
        } else {
            endCurrentCutscene(server);
        }
    }

    private static void firePrologueArrowVolley(ServerLevel ow, LivingEntity prime, List<ServerPlayer> actors) {
        if (arrowsFired) {
            return;
        }
        arrowsFired = true;
        int arrowsPerPlayer = isCoopPrologue ? 2 : 3;
        for (ServerPlayer sp : actors) {
            sp.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            for (int a = 0; a < arrowsPerPlayer; a++) {
                Arrow arrow = new Arrow(ow, sp, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                arrow.setPos(sp.getX() + (a - 1) * 0.35, sp.getEyeY(), sp.getZ());
                Vec3 dir = prime.position().add(0, 1.2, 0).subtract(arrow.position()).normalize();
                arrow.shoot(dir.x, dir.y, dir.z, 2.6f, 2.0f);
                arrow.setBaseDamage(0.0); // Scripted damage below ensures exact crisp 180 -> 135 HP!
                ow.addFreshEntity(arrow);
            }
        }
        ow.playSound(null, anchorOrigin, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.3f, 0.9f);

        // Apply real hurt flash + exact drop to 75% HP (180 -> 135 HP for a full 1-2 minute fight!)
        prologueDamageApplied = true;
        scriptedHitAllowed = true;
        try {
            ServerPlayer lead = actors.isEmpty() ? null : actors.get(0);
            prime.hurtServer(ow, lead != null ? ow.damageSources().playerAttack(lead) : ow.damageSources().magic(), 8.0f);
            float woundedHp = Math.min(135.0f, prime.getMaxHealth() * 0.75f);
            if (prime.getHealth() > woundedHp) {
                prime.setHealth(woundedHp);
            }
        } finally {
            scriptedHitAllowed = false;
        }
        ow.sendParticles(ParticleTypes.CRIT, prime.getX(), prime.getY() + 1.2, prime.getZ(), 28, 0.6, 0.7, 0.6, 0.3);
        ow.sendParticles(ParticleTypes.END_ROD, prime.getX(), prime.getY() + 1.2, prime.getZ(), 18, 0.5, 0.6, 0.5, 0.14);
        ow.playSound(null, prime.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.4f, 0.9f);
        for (ServerPlayer sp : ow.players()) {
            ServerPlayNetworking.send(sp, new IncursionPackets.VisualPulsePayload(0xFFFFFF, 8));
            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) prime.getX(), (float) prime.getY() + 0.35f, (float) prime.getZ(), 0f, 6.8f, 0xFFD24D, 18));
            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.85f, 12, 11.0f));
        }
    }

    private static void finishPrologue(MinecraftServer server, ServerLevel ow, LivingEntity prime, IncursionWorldState ws) {
        ws.setPrologueDone(true);
        if ((prime == null || !prime.isAlive()) && ws.getPhase() == com.incursion.state.IncursionPhase.DORMANT) {
            // Boss was removed/skipped mid-cutscene: spawn a fresh weakened Prime so Act I can never soft-lock.
            HerobrineEntities.HerobrinePrimeEntity replacement = new HerobrineEntities.HerobrinePrimeEntity(ModRegistry.HEROBRINE_PRIME, ow);
            replacement.snapTo(anchorOrigin.getX() + 0.5, anchorOrigin.getY() + 0.05, anchorOrigin.getZ() + 0.5 - 4.0, 0.0f, 0.0f);
            float woundedHp = Math.min(135.0f, replacement.getMaxHealth() * 0.75f);
            replacement.setHealth(woundedHp);
            ow.addFreshEntity(replacement);
            prime = replacement;
        }
        if (prime != null && prime.isAlive()) {
            if (!prologueDamageApplied) {
                float woundedHp = Math.min(135.0f, prime.getMaxHealth() * 0.75f);
                if (prime.getHealth() > woundedHp) {
                    prime.setHealth(woundedHp);
                }
            }
            if (prime instanceof HerobrineEntities.HerobrinePrimeEntity p) {
                p.setLevitating(false);
                p.setNoGravity(false);
                p.snapTo(anchorOrigin.getX() + 0.5, anchorOrigin.getY() + 0.05, anchorOrigin.getZ() + 0.5 - 4.0, 0.0f, 0.0f);
                ServerPlayer sp = primaryPlayerUuid == null ? null : server.getPlayerList().getPlayer(primaryPlayerUuid);
                if (sp != null) {
                    p.setTarget(sp);
                }
            }
        }
        RpgManager.sendBossBanner(server, "PRIME HEROBRINE", "1–2 MIN DUEL  •  [V] DODGE-ROLL", 0xFF2B5C, 85);
    }

    // -------------------------------------------------------------------------
    // Post-Final-Breath "Someone Calls Us" Comms Cutscene (pans up to Cube Earths!)
    // -------------------------------------------------------------------------
    public static void startCommsCallCutscene(MinecraftServer server, BlockPos anchorPos) {
        abortCurrentCutscene(server);
        ServerLevel ow = server.overworld();
        if (ow.players().isEmpty()) {
            return;
        }
        ServerPlayer lead = ow.players().get(0);
        float px = (float) lead.getX();
        float py = (float) lead.getY();
        float pz = (float) lead.getZ();

        activeId = "comms_call";
        step = 0;
        stepTicks = 0;
        stepMaxTicks = 120;
        awaitingInput = true;
        focusBossUuid = null;
        actorHeroUuid = null;
        anchorOrigin = anchorPos;
        onFinishCallback = null;

        ow.playSound(null, lead.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.35f);
        sendFrame(server, new IncursionPackets.CutsceneFramePayload(
            activeId, 0,
            "UNKNOWN SIGNAL", "EARTH-PRIME DISPATCH  •  COMMS LINK",
            "Can you hear me?! Look up — TWO CUBE EARTHS are colliding! The Incursion has started! Use the Distress Beacon I sent to find our heroes before everything dies!",
            0x38E8FF,
            "Who is this?",
            "I'm finding them now.",
            px, py + 2.2f, pz + 6.0f,
            px + 3.0f, py + 3.2f, pz + 4.5f,
            px, py + 26.0f, pz - 48.0f,
            px, py + 34.0f, pz + 48.0f,
            120, true, true, 12
        ));
    }

    // -------------------------------------------------------------------------
    // Act I..IV Cutscenes
    // -------------------------------------------------------------------------
    public static void startFinalBreathCutscene(MinecraftServer server, LivingEntity herobrine) {
        abortCurrentCutscene(server);
        activeId = "final_breath";
        step = 0;
        stepTicks = 0;
        stepMaxTicks = 80;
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
        abortCurrentCutscene(server);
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
        stepMaxTicks = 90;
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
        abortCurrentCutscene(server);
        activeId = "clash_intro";
        step = 0;
        stepTicks = 0;
        stepMaxTicks = 64;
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
            stepTicks = stepMaxTicks = 64;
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
            stepTicks = stepMaxTicks = 120;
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
        abortCurrentCutscene(server);
        activeId = "megawar_reveal";
        step = 0;
        stepTicks = stepMaxTicks = 76;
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
        abortCurrentCutscene(server);
        activeId = "epilogue_victory";
        step = 0;
        stepTicks = stepMaxTicks = 130;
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
    // Real-time Choreography Tick & Networking
    // -------------------------------------------------------------------------
    public static void tick(MinecraftServer server) {
        if (activeId == null) {
            return;
        }
        if ("prologue_opening".equals(activeId)) {
            tickPrologueChoreography(server);
        }
        if (stepTicks > 0) {
            stepTicks--;
            if (stepTicks == 0) {
                if (awaitingInput) {
                    // Auto-advance on input timeout so a paused/mobile/Bedrock client can never soft-lock the story.
                    lastChoice = 0;
                }
                advance(server);
            }
        }
    }

    private static void tickPrologueChoreography(MinecraftServer server) {
        ServerLevel ow = server.overworld();
        LivingEntity prime = findFocusBoss(server);
        if (prime == null) {
            return;
        }
        List<ServerPlayer> actors = getProloguePlayers(server);
        double cx = anchorOrigin.getX() + 0.5;
        double cy = anchorOrigin.getY() + 0.05;
        double cz = anchorOrigin.getZ() + 0.5;
        int elapsed = stepMaxTicks - stepTicks;

        if (step == 1) {
            // Sprint -> 1-hand block -> knockback slide!
            if (elapsed <= 16) {
                double t = elapsed / 16.0;
                for (int i = 0; i < actors.size(); i++) {
                    double ox = isCoopPrologue ? ((i - (actors.size() - 1) * 0.5) * 2.2) : 0.0;
                    double pz = (cz + 6.8) + ((cz - 2.3) - (cz + 6.8)) * t;
                    actors.get(i).teleportTo(ow, cx + ox, cy, pz, Set.of(), 180.0f, -4.0f, false);
                    ow.sendParticles(ParticleTypes.CLOUD, cx + ox, cy + 0.2, pz + 0.3, 1, 0.1, 0.05, 0.1, 0.01);
                }
            } else if (!blockTriggered) {
                blockTriggered = true;
                sendPose(server, prime, POSE_BLOCK_ONE_HAND, 34);
                for (ServerPlayer sp : actors) {
                    sp.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                    sendPose(server, sp, POSE_KNOCKBACK_SLIDE, 30);
                }
                ow.playSound(null, prime.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.5f, 0.65f);
                ow.sendParticles(ParticleTypes.EXPLOSION, cx, cy + 1.2, cz - 2.8, 3, 0.6, 0.5, 0.6, 0.04);
                for (ServerPlayer sp : ow.players()) {
                    ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) cx, (float) cy + 1.1f, (float) (cz - 2.8), 0f, 5.8f, 0xFFFFFF, 16));
                    ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.8f, 12, 8.5f));
                }
            } else {
                // Slide backward across stone!
                double t = Math.min(1.0, (elapsed - 16) / 24.0);
                for (int i = 0; i < actors.size(); i++) {
                    double ox = isCoopPrologue ? ((i - (actors.size() - 1) * 0.5) * 2.8) : 0.0;
                    double pz = (cz - 2.3) + ((cz + 4.4) - (cz - 2.3)) * (1.0 - (1.0 - t) * (1.0 - t));
                    actors.get(i).teleportTo(ow, cx + ox, cy, pz, Set.of(), 180.0f, -6.0f, false);
                    ow.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + ox, cy + 0.1, pz, 1, 0.15, 0.05, 0.15, 0.01);
                }
            }
        } else if (step == 2) {
            // Genshin Traveler vs Wanderer flank curve behind Herobrine!
            double t = Math.min(1.0, elapsed / 38.0);
            for (int i = 0; i < actors.size(); i++) {
                double side = isCoopPrologue ? (i % 2 == 0 ? 1.0 : -1.0) : 1.0;
                double ang = (Math.PI * 0.05) + (Math.PI * 0.90) * t;
                double rx = Math.sin(ang) * 5.2 * side;
                double rz = Math.cos(ang) * 6.0;
                double tx = cx + rx;
                double tz = (cz - 4.0) + rz;
                float faceYaw = (float) Math.toDegrees(Math.atan2(-(cx - tx), (cz - 4.0) - tz));
                actors.get(i).teleportTo(ow, tx, cy + (Math.sin(t * Math.PI) * 0.6), tz, Set.of(), faceYaw, 0.0f, false);
                ow.sendParticles(ParticleTypes.END_ROD, tx, cy + 0.9, tz, 2, 0.1, 0.2, 0.1, 0.02);
            }
        } else if (step == 4) {
            // Jump high into the air + slow-mo bow draw + arrow barrage!
            double t = Math.min(1.0, elapsed / 44.0);
            double height = Math.sin(t * Math.PI) * 4.2 + 0.4;
            for (int i = 0; i < actors.size(); i++) {
                double ox = isCoopPrologue ? ((i - (actors.size() - 1) * 0.5) * 3.6) : 0.0;
                double tx = cx + ox;
                double tz = cz - 8.2;
                float faceYaw = (float) Math.toDegrees(Math.atan2(-(cx - tx), (cz - 4.0) - tz));
                actors.get(i).teleportTo(ow, tx, cy + height, tz, Set.of(), faceYaw, 28.0f, false);
            }
            if (elapsed == 22) {
                firePrologueArrowVolley(ow, prime, actors);
            }
        }
    }

    public static void handleClientAction(ServerPlayer sender, int action, int choiceIndex) {
        if (activeId == null) {
            return;
        }
        MinecraftServer server = sender.level().getServer();
        if (server.getTickCount() == lastActionTick) {
            return; // debounce duplicate packets from the same tick
        }
        if (action == 2) {
            // Only the initiator/participants may skip a prologue/comms cutscene; otherwise anyone in it may skip.
            if ("prologue_opening".equals(activeId) && !prologueParticipants.contains(sender.getUUID())) {
                return;
            }
            if (activeId != null && activeId.startsWith("recruit_") && primaryPlayerUuid != null
                && !primaryPlayerUuid.equals(sender.getUUID())) {
                return;
            }
            lastActionTick = server.getTickCount();
            endCurrentCutscene(server);
            return;
        }
        if (!awaitingInput) {
            return; // continue/choice only valid on an awaiting-input frame
        }
        if (action == 1) {
            lastActionTick = server.getTickCount();
            lastChoice = choiceIndex == 1 ? 1 : 0;
            IncursionWorldState.get(server.overworld()).setLastDialogueChoice(lastChoice);
            advance(server);
        } else if (action == 0) {
            lastActionTick = server.getTickCount();
            advance(server);
        }
    }

    private static void advance(MinecraftServer server) {
        step++;
        if ("prologue_opening".equals(activeId)) {
            LivingEntity prime = findFocusBoss(server);
            if (prime != null) {
                sendPrologueStep(server, server.overworld(), prime);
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
        endCutsceneInternal(server, true);
    }

    /** Ends the cutscene without invoking its finish callback (used by /incursion reset/replay). */
    public static void abortCurrentCutscene(MinecraftServer server) {
        endCutsceneInternal(server, false);
    }

    private static void endCutsceneInternal(MinecraftServer server, boolean runCallback) {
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
        lastFrame = null;
        focusBossUuid = null;
        actorHeroUuid = null;

        var endPkt = new IncursionPackets.CutsceneEndPayload(finished, 14);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, endPkt);
            sendPose(server, sp, POSE_NONE, 0);
        }
        if (runCallback && cb != null) {
            cb.run();
        }
    }

    /** Called on player JOIN: if a cutscene is mid-flight, resend the current frame so the newcomer isn't lost. */
    public static void resendCurrentCutscene(ServerPlayer sp) {
        if (activeId == null || lastFrame == null) {
            return;
        }
        ServerPlayNetworking.send(sp, lastFrame);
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

    private static void sendPose(MinecraftServer server, Entity entity, int poseId, int durationTicks) {
        var pkt = new IncursionPackets.CinematicPosePayload(entity.getId(), poseId, durationTicks);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(sp, pkt);
        }
    }

    private static void sendFrame(MinecraftServer server, IncursionPackets.CutsceneFramePayload payload) {
        lastFrame = payload;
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
