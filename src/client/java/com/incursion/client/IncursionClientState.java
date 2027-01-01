package com.incursion.client;

import com.incursion.network.IncursionPackets;
import java.util.ArrayList;
import java.util.List;

public final class IncursionClientState {
    public static int skyMood = 0;
    public static float targetSkyBlend = 0f;
    private static float skyBlend = 0f;
    public static int flashTicks = 0;
    public static int pulseColorRgb = 0xFF1F4E;
    public static int pulseTicks = 0;

    // Comic caption box state (Doomsday / Secret Wars issue panels)
    public static String captionIssue = "";
    public static String captionSpeaker = "";
    public static String captionBody = "";
    public static int captionAccentRgb = 0xFFD24D;
    public static int captionTicks = 0;
    public static int captionMaxTicks = 1;

    // Dark Souls-style Boss Title Banner
    public static String bannerTitle = "";
    public static String bannerSubtitle = "";
    public static int bannerColorRgb = 0xFFD24D;
    public static int bannerTicks = 0;
    public static int bannerMaxTicks = 1;

    // Souls-like RPG state
    public static int essence = 0;
    public static float stamina = 100f;
    public static float maxStamina = 100f;

    // VFX Weaver-style trauma camera shake + dynamic FOV punch
    public static float shakeIntensity = 0f;
    public static int shakeTicks = 0;
    public static int shakeMaxTicks = 1;
    public static float fovPunch = 0f;

    // Live mid-fight combat subtitle callouts
    public static String subSpeaker = "";
    public static String subText = "";
    public static int subColorRgb = 0xFFD24D;
    public static int subTicks = 0;

    // Genshin-style Cutscene Camera & Dialogue state
    private static boolean cutsceneActive = false;
    public static String cutsceneId = "";
    public static String cutSpeaker = "";
    public static String cutRoleTag = "";
    public static String cutBody = "";
    public static int cutAccentRgb = 0xFFD24D;
    public static String cutChoiceA = "";
    public static String cutChoiceB = "";
    public static boolean cutAwaitInput = false;
    public static boolean cutCanSkip = true;
    public static int cutElapsedTicks = 0;
    public static int cutDurationTicks = 1;
    public static int cutFadeInTicks = 0;
    public static float camStartX, camStartY, camStartZ;
    public static float camEndX, camEndY, camEndZ;
    public static float lookStartX, lookStartY, lookStartZ;
    public static float lookEndX, lookEndY, lookEndZ;
    public static float lastCamX, lastCamY, lastCamZ;
    public static float lastLookX, lastLookY, lastLookZ;
    public static int easeOutTicksRemaining = 0;
    public static int easeOutTicksTotal = 1;
    public static int letterboxProgress = 0; // 0..10

    public static int phaseIndex = 0;
    public static String objectiveText = "";
    public static int recruitedMask = 0;
    public static int armyRemaining = 0;
    public static int teamUpCharge = 0;
    public static int stabilizerProgress = 0;
    public static List<IncursionPackets.HeroPip> heroes = new ArrayList<>();

    private IncursionClientState() {
    }

    public static float getSkyBlend() {
        return skyBlend;
    }

    public static void updateAtmosphere(IncursionPackets.AtmospherePayload payload) {
        skyMood = payload.skyMood();
        targetSkyBlend = skyMood == 0 ? 0f : Math.max(0f, Math.min(1f, payload.intensity()));
        if (payload.flashTicks() > 0) {
            flashTicks = Math.max(flashTicks, payload.flashTicks());
        }
    }

    public static void triggerPulse(IncursionPackets.VisualPulsePayload payload) {
        pulseColorRgb = payload.colorRgb() & 0xFFFFFF;
        pulseTicks = Math.max(pulseTicks, payload.durationTicks());
    }

    public static void showComicCaption(IncursionPackets.ComicCaptionPayload payload) {
        captionIssue = payload.issueTag();
        captionSpeaker = payload.speaker();
        captionBody = payload.body();
        captionAccentRgb = payload.accentRgb() & 0xFFFFFF;
        captionMaxTicks = Math.max(20, payload.durationTicks());
        captionTicks = captionMaxTicks;
    }

    public static void showBossBanner(IncursionPackets.BossBannerPayload payload) {
        bannerTitle = payload.title();
        bannerSubtitle = payload.subtitle();
        bannerColorRgb = payload.colorRgb() & 0xFFFFFF;
        bannerMaxTicks = Math.max(30, payload.durationTicks());
        bannerTicks = bannerMaxTicks;
    }

    public static void updateHud(IncursionPackets.HudStatePayload payload) {
        phaseIndex = payload.phaseIndex();
        objectiveText = payload.objectiveText();
        recruitedMask = payload.recruitedMask();
        armyRemaining = payload.armyRemaining();
        teamUpCharge = payload.teamUpCharge();
        stabilizerProgress = payload.stabilizerProgress();
        essence = payload.essence();
        stamina = payload.stamina();
        maxStamina = Math.max(1f, payload.maxStamina());
        heroes = new ArrayList<>(payload.heroes());
    }

    public static boolean isCutsceneActive() {
        return cutsceneActive;
    }

    public static boolean isCameraOverridden() {
        return cutsceneActive || easeOutTicksRemaining > 0;
    }

    public static float getCutsceneEaseProgress(float partialTick) {
        if (cutDurationTicks <= 0) {
            return 1.0f;
        }
        float raw = Math.max(0.0f, Math.min(1.0f, (cutElapsedTicks + partialTick) / (float) cutDurationTicks));
        // Smooth cubic ease-in-out
        return raw < 0.5f ? 4.0f * raw * raw * raw : 1.0f - (float) Math.pow(-2.0f * raw + 2.0f, 3.0) * 0.5f;
    }

    public static float getEaseOutBlend(float partialTick) {
        if (cutsceneActive) {
            return 0.0f;
        }
        if (easeOutTicksRemaining <= 0 || easeOutTicksTotal <= 0) {
            return 1.0f;
        }
        float done = 1.0f - Math.max(0.0f, easeOutTicksRemaining - partialTick) / (float) easeOutTicksTotal;
        return Math.max(0.0f, Math.min(1.0f, done * done * (3.0f - 2.0f * done)));
    }

    public static void applyCutsceneFrame(IncursionPackets.CutsceneFramePayload p) {
        cutsceneActive = true;
        easeOutTicksRemaining = 0;
        cutsceneId = p.cutsceneId();
        cutSpeaker = p.speaker();
        cutRoleTag = p.roleTag();
        cutBody = p.body();
        cutAccentRgb = p.accentRgb() & 0xFFFFFF;
        cutChoiceA = p.choiceA();
        cutChoiceB = p.choiceB();
        cutAwaitInput = p.awaitInput();
        cutCanSkip = p.canSkip();
        cutElapsedTicks = 0;
        cutDurationTicks = Math.max(10, p.durationTicks());
        cutFadeInTicks = Math.max(0, p.fadeInTicks());
        camStartX = p.camStartX(); camStartY = p.camStartY(); camStartZ = p.camStartZ();
        camEndX = p.camEndX(); camEndY = p.camEndY(); camEndZ = p.camEndZ();
        lookStartX = p.lookStartX(); lookStartY = p.lookStartY(); lookStartZ = p.lookStartZ();
        lookEndX = p.lookEndX(); lookEndY = p.lookEndY(); lookEndZ = p.lookEndZ();
        lastCamX = camStartX; lastCamY = camStartY; lastCamZ = camStartZ;
        lastLookX = lookStartX; lastLookY = lookStartY; lastLookZ = lookStartZ;
    }

    public static void endCutscene(int easeOutTicks) {
        cutsceneActive = false;
        easeOutTicksTotal = Math.max(1, easeOutTicks);
        easeOutTicksRemaining = easeOutTicks > 0 ? easeOutTicks : 0;
        cutAwaitInput = false;
        cutChoiceA = "";
        cutChoiceB = "";
    }

    public static void triggerShake(float intensity, int durationTicks, float fovKick) {
        shakeIntensity = Math.max(shakeIntensity, Math.max(0f, Math.min(2.0f, intensity)));
        shakeMaxTicks = Math.max(1, durationTicks);
        shakeTicks = Math.max(shakeTicks, durationTicks);
        fovPunch = Math.max(fovPunch, Math.max(0f, Math.min(20.0f, fovKick)));
    }

    public static void showCombatSubtitle(IncursionPackets.CombatSubtitlePayload p) {
        subSpeaker = p.speaker();
        subText = p.text();
        subColorRgb = p.colorRgb() & 0xFFFFFF;
        subTicks = Math.max(15, p.durationTicks());
    }

    public static float getShakeAmount() {
        if (shakeTicks <= 0 || shakeMaxTicks <= 0) {
            return 0f;
        }
        float ratio = shakeTicks / (float) shakeMaxTicks;
        return shakeIntensity * ratio * ratio; // Quadratic trauma decay
    }

    public static void tickClient() {
        com.incursion.client.render.VfxBurstManager.tick();
        com.incursion.client.render.CinematicPoseManager.tick();
        if (shakeTicks > 0) {
            shakeTicks--;
            if (shakeTicks == 0) {
                shakeIntensity = 0f;
            }
        }
        if (fovPunch > 0.05f) {
            fovPunch *= 0.84f;
        } else {
            fovPunch = 0f;
        }
        if (subTicks > 0) {
            subTicks--;
        }
        // Smooth world-space sky/fog transition (no instant snapping)
        float speed = targetSkyBlend > skyBlend ? 0.035f : 0.025f;
        if (Math.abs(targetSkyBlend - skyBlend) <= speed) {
            skyBlend = targetSkyBlend;
        } else {
            skyBlend += Math.signum(targetSkyBlend - skyBlend) * speed;
        }
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (pulseTicks > 0) {
            pulseTicks--;
        }
        if (captionTicks > 0) {
            captionTicks--;
        }
        if (bannerTicks > 0) {
            bannerTicks--;
        }
        if (cutsceneActive) {
            cutElapsedTicks++;
            if (cutFadeInTicks > 0) {
                cutFadeInTicks--;
            }
            if (letterboxProgress < 10) {
                letterboxProgress++;
            }
        } else {
            if (letterboxProgress > 0) {
                letterboxProgress--;
            }
            if (easeOutTicksRemaining > 0) {
                easeOutTicksRemaining--;
            }
        }
    }
}
