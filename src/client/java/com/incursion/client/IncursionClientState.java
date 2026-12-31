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

    public static void tickClient() {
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
    }
}
