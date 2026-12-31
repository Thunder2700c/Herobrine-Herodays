package com.incursion.client;

import com.incursion.network.IncursionPackets;
import java.util.ArrayList;
import java.util.List;

public final class IncursionClientState {
    public static int skyMood = 0;
    public static float skyIntensity = 0f;
    public static int flashTicks = 0;
    public static int pulseColorRgb = 0xFF1F4E;
    public static int pulseTicks = 0;

    public static int phaseIndex = 0;
    public static String objectiveText = "";
    public static int recruitedMask = 0;
    public static int armyRemaining = 0;
    public static int teamUpCharge = 0;
    public static int stabilizerProgress = 0;
    public static List<IncursionPackets.HeroPip> heroes = new ArrayList<>();

    private IncursionClientState() {
    }

    public static void updateAtmosphere(IncursionPackets.AtmospherePayload payload) {
        skyMood = payload.skyMood();
        skyIntensity = payload.intensity();
        if (payload.flashTicks() > 0) {
            flashTicks = payload.flashTicks();
        }
    }

    public static void triggerPulse(IncursionPackets.VisualPulsePayload payload) {
        pulseColorRgb = payload.colorRgb() & 0xFFFFFF;
        pulseTicks = Math.max(pulseTicks, payload.durationTicks());
    }

    public static void updateHud(IncursionPackets.HudStatePayload payload) {
        phaseIndex = payload.phaseIndex();
        objectiveText = payload.objectiveText();
        recruitedMask = payload.recruitedMask();
        armyRemaining = payload.armyRemaining();
        teamUpCharge = payload.teamUpCharge();
        stabilizerProgress = payload.stabilizerProgress();
        heroes = new ArrayList<>(payload.heroes());
    }

    public static void tickClient() {
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (pulseTicks > 0) {
            pulseTicks--;
        }
    }

    public static int getMoodOverlayArgb() {
        if (skyMood == 1) {
            return 0x26880E32; // Crimson-violet Incursion veil
        }
        if (skyMood == 2) {
            return 0x1F3E105C; // Clash cyan-violet haze
        }
        if (skyMood == 3) {
            return 0x29540F28; // Megawar storm tint
        }
        return 0;
    }
}
