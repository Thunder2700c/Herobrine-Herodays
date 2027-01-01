package com.incursion.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Auto-crops crisp 2D pixel face portraits (+ hat/mask overlay) directly from the mod's
 * 15 entity skins so every Cutscene & Comic Caption shows the character speaking!
 */
public final class SpeakerPortraits {
    private SpeakerPortraits() {
    }

    public static Identifier textureForSpeaker(String speaker) {
        if (speaker == null || speaker.isEmpty()) {
            return null;
        }
        String s = speaker.toUpperCase();
        String file = null;
        if (s.contains("PRIME HEROBRINE") || s.equals("HEROBRINE")) {
            file = "herobrine_prime";
        } else if (s.contains("DREAD-BRINE") || s.contains("DOOM")) {
            file = "variant_dread_brine";
        } else if (s.contains("CHRONO")) {
            file = "variant_chrono_brine";
        } else if (s.contains("PHANTOM")) {
            file = "variant_phantom_brine";
        } else if (s.contains("VANGUARD")) {
            file = "hero_vanguard";
        } else if (s.contains("APEX")) {
            file = "hero_apex_mk";
        } else if (s.contains("ASTRAL")) {
            file = "hero_astral_warden";
        } else if (s.contains("TITAN")) {
            file = "hero_titan_breaker";
        } else if (s.contains("IRON SOVEREIGN")) {
            file = "hero_iron_sovereign";
        } else if (s.contains("CRIMSON WEAVER")) {
            file = "hero_crimson_weaver";
        } else if (s.contains("VOLT REAPER")) {
            file = "hero_volt_reaper";
        } else if (s.contains("OBSIDIAN COLOSSUS")) {
            file = "hero_obsidian_colossus";
        } else if (s.contains("GLITCH WATCHER") || s.contains("TOBI")) {
            file = "glitch_watcher";
        } else if (s.contains("RIFT JUGGERNAUT")) {
            file = "rift_juggernaut";
        } else if (s.contains("RIFT WALKER")) {
            file = "rift_walker";
        }
        return file == null ? null : Identifier.fromNamespaceAndPath("incursion", "textures/entity/" + file + ".png");
    }

    public static float voicePitchForSpeaker(String speaker) {
        if (speaker == null) {
            return 1.0f;
        }
        String s = speaker.toUpperCase();
        if (s.contains("HEROBRINE") || s.contains("DREAD") || s.contains("TITAN") || s.contains("OBSIDIAN")) {
            return 0.62f;
        }
        if (s.contains("IRON SOVEREIGN") || s.contains("CHRONO") || s.contains("PHANTOM")) {
            return 0.78f;
        }
        if (s.contains("APEX") || s.contains("VOLT") || s.contains("VANGUARD")) {
            return 1.12f;
        }
        if (s.contains("ASTRAL") || s.contains("CRIMSON")) {
            return 1.25f;
        }
        return 0.94f;
    }

    /** Renders a framed pixel-art face portrait (+ outer hat layer for 64x64 skins). */
    public static boolean drawPortrait(GuiGraphicsExtractor g, String speaker, int x, int y, int size, int borderArgb) {
        if (speaker != null && (speaker.toUpperCase().contains("UNKNOWN") || speaker.toUpperCase().contains("DISPATCH") || speaker.toUpperCase().contains("COMMS"))) {
            Identifier comms = Identifier.fromNamespaceAndPath("incursion", "textures/gui/comms_portrait.png");
            g.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xE60B0712);
            g.outline(x - 2, y - 2, size + 4, size + 4, borderArgb);
            g.blit(comms, x, y, x + size, y + size, 0f, 1f, 0f, 1f);
            return true;
        }
        Identifier tex = textureForSpeaker(speaker);
        if (tex == null) {
            return false;
        }
        boolean is64x32 = tex.getPath().endsWith("herobrine_prime.png");
        float vMin = is64x32 ? (8.0f / 32.0f) : (8.0f / 64.0f);
        float vMax = is64x32 ? (16.0f / 32.0f) : (16.0f / 64.0f);

        g.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xE60B0712);
        g.outline(x - 2, y - 2, size + 4, size + 4, borderArgb);
        // Base face (u: 8..16 / 64)
        g.blit(tex, x, y, x + size, y + size, 8.0f / 64.0f, 16.0f / 64.0f, vMin, vMax);
        // Overlay mask/helmet/hair (u: 40..48 / 64)
        g.blit(tex, x, y, x + size, y + size, 40.0f / 64.0f, 48.0f / 64.0f, vMin, vMax);
        return true;
    }
}
