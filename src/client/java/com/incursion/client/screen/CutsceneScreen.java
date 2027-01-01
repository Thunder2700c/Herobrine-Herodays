package com.incursion.client.screen;

import com.incursion.client.IncursionClientState;
import com.incursion.client.render.SpeakerPortraits;
import com.incursion.network.IncursionPackets;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * Transparent non-pausing Genshin Impact-style cinema overlay:
 * - Animated black letterbox bars framing the live 3D CameraMixin shot
 * - Lower translucent dark band with glowing speaker nameplate + diamond divider
 * - Smooth typewriter dialogue reveal + pulsing continue diamond
 * - Interactive right-side branching choice pills ([1] / [2] or mouse click)
 * - Top-right sleek Skip pill ([ESC] or [K] or click)
 */
public class CutsceneScreen extends Screen {
    private int choiceAx, choiceAy, choiceAw, choiceAh;
    private int choiceBx, choiceBy, choiceBw, choiceBh;
    private int skipX, skipY, skipW, skipH;
    private double lastMouseX = -1;
    private double lastMouseY = -1;
    private int lastBlipLen = 0;
    private String lastBlipBody = "";

    public CutsceneScreen() {
        super(Component.literal("Incursion Cutscene"));
    }

    private boolean hasChoices() {
        return !IncursionClientState.cutChoiceA.isEmpty() && !IncursionClientState.cutChoiceB.isEmpty();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        // Intentionally empty so the live 3D cutscene renders unobstructed behind!
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (!IncursionClientState.isCutsceneActive()) {
            return;
        }
        int sw = this.width;
        int sh = this.height;
        int accent = 0xFF000000 | IncursionClientState.cutAccentRgb;

        // Animated black cinema letterbox bars
        float lb = Math.min(1.0f, IncursionClientState.letterboxProgress / 10.0f);
        int barH = Math.round(Math.max(26, sh * 0.11f) * lb);
        g.fill(0, 0, sw, barH, 0xFF06040A);
        g.fill(0, sh - barH, sw, sh, 0xFF06040A);
        g.fill(0, barH, sw, barH + 1, (0x66 << 24) | IncursionClientState.cutAccentRgb);
        g.fill(0, sh - barH - 1, sw, sh - barH, (0x66 << 24) | IncursionClientState.cutAccentRgb);

        // Brief impact flash pulse during action beats (e.g., Netherite Hero dash-slash!)
        if (IncursionClientState.pulseTicks > 0) {
            int alpha = Math.min(120, IncursionClientState.pulseTicks * 8);
            g.fill(0, 0, sw, sh, (alpha << 24) | IncursionClientState.pulseColorRgb);
        }

        // Smooth fade-in from black on opening shot
        if (IncursionClientState.cutFadeInTicks > 0) {
            int fadeAlpha = Math.min(255, IncursionClientState.cutFadeInTicks * 16);
            g.fill(0, 0, sw, sh, (fadeAlpha << 24) | 0x050308);
        }

        // Top-right Genshin-style Skip pill
        if (IncursionClientState.cutCanSkip) {
            skipW = 68;
            skipH = 18;
            skipX = sw - skipW - 14;
            skipY = Math.max(6, (barH - skipH) / 2);
            boolean hoverSkip = inside(lastMouseX, lastMouseY, skipX, skipY, skipW, skipH);
            g.fill(skipX, skipY, skipX + skipW, skipY + skipH, hoverSkip ? 0xCC2A2238 : 0x99120D1A);
            g.outline(skipX, skipY, skipW, skipH, hoverSkip ? 0xFFFFE699 : 0x88FFFFFF);
            g.centeredText(this.font, "SKIP ▸", skipX + skipW / 2, skipY + 5, hoverSkip ? 0xFFFFE699 : 0xFFEAE3F2);
        }

        // Lay out dialogue from the full body first so the band grows to fit long lines
        String fullBody = IncursionClientState.cutBody;
        int maxTextW = Math.min(420, sw - 64);
        List<FormattedCharSequence> fullBodyLines = this.font.split(Component.literal(fullBody), maxTextW);
        int bandH = Math.max(76, 48 + fullBodyLines.size() * 11);

        // Genshin-style lower dialogue band (transparent dark gradient illusion with clean layered fills)
        int bandTop = sh - barH - bandH;
        g.fill(0, bandTop - 10, sw, bandTop, 0x33080510);
        g.fill(0, bandTop, sw, sh - barH, 0xB808060E);

        // Speaker portrait (auto-cropped from entity skin!) + nameplate & diamond divider
        int centerX = sw / 2;
        int nameY = bandTop + 8;
        int portraitX = Math.max(16, centerX - Math.min(200, sw / 3) - 34);
        boolean hasPortrait = SpeakerPortraits.drawPortrait(g, IncursionClientState.cutSpeaker, portraitX, bandTop + 14, 34, accent);
        int textCenterX = hasPortrait ? centerX : centerX;
        g.centeredText(this.font, IncursionClientState.cutSpeaker, textCenterX, nameY, accent);
        if (!IncursionClientState.cutRoleTag.isEmpty()) {
            g.centeredText(this.font, IncursionClientState.cutRoleTag, centerX, nameY + 11, 0xFFBEB4CC);
        }
        int lineW = Math.min(220, sw / 3);
        int divY = nameY + 23;
        g.fill(centerX - lineW / 2, divY, centerX + lineW / 2, divY + 1, (0x88 << 24) | IncursionClientState.cutAccentRgb);
        g.fill(centerX - 3, divY - 2, centerX + 3, divY + 3, accent);

        // Smooth typewriter dialogue reveal + procedural voice-blip audio!
        String full = IncursionClientState.cutBody;
        if (!full.equals(lastBlipBody)) {
            lastBlipBody = full;
            lastBlipLen = 0;
        }
        int visLen = Math.min(full.length(), Math.max(1, IncursionClientState.cutElapsedTicks * 3));
        if (visLen > lastBlipLen && visLen < full.length() && (visLen - lastBlipLen) >= 2 && (visLen % 4 == 0)) {
            float pitch = SpeakerPortraits.voicePitchForSpeaker(IncursionClientState.cutSpeaker)
                + (float) ((visLen % 7) - 3) * 0.03f;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT, pitch, 0.13f));
            lastBlipLen = visLen;
        }
        int ly = divY + 8;
        int remaining = visLen;
        for (FormattedCharSequence line : fullBodyLines) {
            if (remaining <= 0) {
                break;
            }
            StringBuilder sb = new StringBuilder();
            line.accept((idx, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            String lineStr = sb.toString();
            int take = Math.min(remaining, lineStr.length());
            if (take > 0) {
                g.centeredText(this.font, Component.literal(lineStr.substring(0, take)), centerX, ly, 0xFFF7F2FC);
            }
            remaining -= take;
            ly += 11;
        }

        // Right-side Genshin branching choice pills
        if (hasChoices() && IncursionClientState.cutAwaitInput) {
            int pw = Math.min(220, sw / 2 - 20);
            int ph = 22;
            choiceAw = pw; choiceAh = ph;
            choiceBw = pw; choiceBh = ph;
            choiceAx = sw - pw - 22;
            choiceBx = choiceAx;
            choiceAy = bandTop - 60;
            choiceBy = bandTop - 32;

            drawChoicePill(g, choiceAx, choiceAy, choiceAw, choiceAh, "1  ◆  " + IncursionClientState.cutChoiceA, accent, inside(lastMouseX, lastMouseY, choiceAx, choiceAy, choiceAw, choiceAh));
            drawChoicePill(g, choiceBx, choiceBy, choiceBw, choiceBh, "2  ◆  " + IncursionClientState.cutChoiceB, accent, inside(lastMouseX, lastMouseY, choiceBx, choiceBy, choiceBw, choiceBh));
        } else if (IncursionClientState.cutAwaitInput) {
            // Pulsing golden continue diamond prompt
            boolean bob = (IncursionClientState.cutElapsedTicks / 8) % 2 == 0;
            g.centeredText(this.font, bob ? "◆  [SPACE / CLICK]  CONTINUE" : "◇  [SPACE / CLICK]  CONTINUE", centerX, sh - barH - 13, 0xFFFFE699);
        }
    }

    private void drawChoicePill(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int accent, boolean hovered) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x66000000);
        g.fill(x, y, x + w, y + h, hovered ? 0xE6281C38 : 0xD0120E1B);
        g.fill(x, y, x + 4, y + h, hovered ? 0xFFFFE699 : accent);
        g.outline(x, y, w, h, hovered ? 0xFFFFE699 : accent);
        g.text(this.font, label, x + 10, y + 7, hovered ? 0xFFFFF5CC : 0xFFF3ECFA, true);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        this.lastMouseX = mx;
        this.lastMouseY = my;

        if (IncursionClientState.cutCanSkip && inside(mx, my, skipX, skipY, skipW, skipH)) {
            ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(2, 0));
            return true;
        }
        if (hasChoices() && IncursionClientState.cutAwaitInput) {
            if (inside(mx, my, choiceAx, choiceAy, choiceAw, choiceAh)) {
                ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(1, 0));
                return true;
            }
            if (inside(mx, my, choiceBx, choiceBy, choiceBw, choiceBh)) {
                ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(1, 1));
                return true;
            }
            return true;
        }
        if (IncursionClientState.cutAwaitInput) {
            ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(0, 0));
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (IncursionClientState.cutCanSkip && (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_K)) {
            ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(2, 0));
            return true;
        }
        if (hasChoices() && IncursionClientState.cutAwaitInput) {
            if (key == InputConstants.KEY_1) {
                ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(1, 0));
                return true;
            }
            if (key == InputConstants.KEY_2) {
                ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(1, 1));
                return true;
            }
        }
        if (!hasChoices() && IncursionClientState.cutAwaitInput && (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN)) {
            ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(0, 0));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        super.removed();
        if (IncursionClientState.isCutsceneActive() && Minecraft.getInstance().getConnection() != null) {
            // Screen was displaced (e.g. by the death screen) while a cutscene was still pending: end it cleanly.
            ClientPlayNetworking.send(new IncursionPackets.CutsceneActionPayload(2, 0));
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // Handled via Skip packet so server stays cleanly synchronized!
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
