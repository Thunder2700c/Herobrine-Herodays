package com.incursion.client.hud;

import com.incursion.client.IncursionClientState;
import com.incursion.client.render.SpeakerPortraits;
import com.incursion.network.IncursionPackets;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class IncursionHudOverlay implements HudElement {
    @Override
    public void update(DeltaTracker deltaTracker) {
        // Client state ticking is handled once per game tick in IncursionClientMod (20 TPS),
        // never from the render-rate HUD element.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || IncursionClientState.isCutsceneActive()) {
            return;
        }
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        Font font = mc.font;

        // Brief radial impact flash only (permanent sky/fog is handled natively by FogRendererMixin + SkyRendererMixin)
        if (IncursionClientState.pulseTicks > 0) {
            int alpha = Math.min(85, IncursionClientState.pulseTicks * 3);
            g.fill(0, 0, sw, sh, (alpha << 24) | IncursionClientState.pulseColorRgb);
        }

        // Comic-book narration caption panel (Hickman Doomsday / Secret Wars style)
        if (IncursionClientState.captionTicks > 0 && !IncursionClientState.captionBody.isEmpty()) {
            renderComicCaption(g, font, sw, sh);
        }

        // Dark Souls-style Boss Title Banner
        if (IncursionClientState.bannerTicks > 0 && !IncursionClientState.bannerTitle.isEmpty()) {
            renderBossBanner(g, font, sw, sh);
        }

        // Live mid-fight combat subtitle callout (above stamina bar)
        if (IncursionClientState.subTicks > 0 && !IncursionClientState.subText.isEmpty()) {
            String fullSub = IncursionClientState.subSpeaker.isEmpty()
                ? IncursionClientState.subText
                : ("[" + IncursionClientState.subSpeaker + "]  " + IncursionClientState.subText);
            int subW = font.width(fullSub) + 18;
            int sx = (sw - subW) / 2;
            int sy = sh - 74;
            g.fill(sx, sy, sx + subW, sy + 16, 0xCC0D0914);
            g.fill(sx, sy, sx + 3, sy + 16, 0xFF000000 | IncursionClientState.subColorRgb);
            g.centeredText(font, fullSub, sw / 2 + 1, sy + 4, 0xFF000000 | IncursionClientState.subColorRgb);
        }

        // Souls-like Stamina Bar (bottom-center, visible when below 100%)
        if (IncursionClientState.stamina < IncursionClientState.maxStamina - 0.5f) {
            int bw = 120;
            int bx = (sw - bw) / 2;
            int by = sh - 54;
            g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, 0xCC0D0A12);
            int fillW = Math.round(bw * Math.max(0f, Math.min(1f, IncursionClientState.stamina / IncursionClientState.maxStamina)));
            int col = fillW < 34 ? 0xFFE05252 : 0xFF56D98B;
            g.fill(bx, by, bx + fillW, by + 4, col);
        }

        if (IncursionClientState.phaseIndex <= 0 && IncursionClientState.essence <= 0) {
            return;
        }
        int panelW = 152;
        // Top-right anchoring keeps the tracker clear of mobile touch controls that cluster top-left.
        int x = Math.max(8, sw - panelW - 8);
        int y = 8;
        int heroRows = IncursionClientState.heroes.size();
        int panelH = 38 + heroRows * 13 + (IncursionClientState.phaseIndex == 4 ? 16 : 0);

        g.fill(x, y, x + panelW, y + panelH, 0xA8120B1C);
        g.outline(x, y, panelW, panelH, 0xFFB026FF);

        g.text(font, "Herobrine: Herodays", x + 6, y + 4, 0xFFFFD24D, true);
        g.text(font, "Essence: " + IncursionClientState.essence + "  [V] Roll", x + 6, y + 14, 0xFFD99EFF, false);
        if (!IncursionClientState.objectiveText.isEmpty()) {
            g.text(font, IncursionClientState.objectiveText, x + 6, y + 25, 0xFFEDE2FA, true);
        }

        int ry = y + 38;
        for (IncursionPackets.HeroPip pip : IncursionClientState.heroes) {
            int nameColor = pip.isEarthB() ? 0xFF56E8FF : 0xFF7CD1FF;
            if (pip.combatState() == 2) {
                nameColor = 0xFFFF4D4D;
            } else if (pip.combatState() == 1) {
                nameColor = 0xFFFFCC4D;
            }
            g.text(font, pip.name(), x + 6, ry, nameColor, false);
            int barX = x + 90;
            int barW = 54;
            g.fill(barX, ry + 1, barX + barW, ry + 7, 0xFF281D36);
            int fillW = Math.round(barW * Math.max(0f, Math.min(1f, pip.hpRatio())));
            int fillColor = pip.combatState() == 2 ? 0xFFB32424 : (pip.isEarthB() ? 0xFF00D4E8 : 0xFF34CC66);
            g.fill(barX, ry + 1, barX + fillW, ry + 7, fillColor);
            ry += 13;
        }

        if (IncursionClientState.phaseIndex == 4) {
            int charge = Math.max(0, Math.min(100, IncursionClientState.teamUpCharge));
            int bx = x + 6;
            int bw = panelW - 12;
            g.fill(bx, ry + 2, bx + bw, ry + 10, 0xFF241630);
            int cw = Math.round(bw * (charge / 100.0f));
            int barCol = charge >= 100 ? 0xFFFFD24D : 0xFFFF2E7A;
            g.fill(bx, ry + 2, bx + cw, ry + 10, barCol);
            g.text(font, charge >= 100 ? "HORN READY!" : ("Team-Up " + charge + "%"), bx + 4, ry + 2, 0xFFFFFFFF, true);
        }
    }

    private static void renderBossBanner(GuiGraphicsExtractor g, Font font, int sw, int sh) {
        int ticks = IncursionClientState.bannerTicks;
        int maxTicks = IncursionClientState.bannerMaxTicks;
        int elapsed = maxTicks - ticks;
        float fade = 1.0f;
        if (elapsed < 16) {
            fade = elapsed / 16.0f;
        } else if (ticks < 24) {
            fade = ticks / 24.0f;
        }
        int bgA = Math.round(fade * 170);
        int txA = Math.round(fade * 255);
        if (bgA < 10) {
            return;
        }
        int cy = sh / 3;
        int bandH = 44;
        int accent = (txA << 24) | IncursionClientState.bannerColorRgb;
        g.fill(0, cy - bandH / 2, sw, cy + bandH / 2, (bgA << 24) | 0x050308);
        g.fill(sw / 8, cy - bandH / 2, sw - sw / 8, cy - bandH / 2 + 1, accent);
        g.fill(sw / 8, cy + bandH / 2 - 1, sw - sw / 8, cy + bandH / 2, accent);
        g.centeredText(font, IncursionClientState.bannerTitle, sw / 2, cy - 10, accent);
        if (!IncursionClientState.bannerSubtitle.isEmpty()) {
            g.centeredText(font, IncursionClientState.bannerSubtitle, sw / 2, cy + 4, (txA << 24) | 0xE6DCEB);
        }
    }

    private static void renderComicCaption(GuiGraphicsExtractor g, Font font, int sw, int sh) {
        int ticks = IncursionClientState.captionTicks;
        int maxTicks = IncursionClientState.captionMaxTicks;
        int elapsed = maxTicks - ticks;

        float fade = 1.0f;
        if (elapsed < 10) {
            fade = elapsed / 10.0f;
        } else if (ticks < 20) {
            fade = ticks / 20.0f;
        }
        int bgAlpha = Math.max(0, Math.min(230, Math.round(fade * 225)));
        int accentAlpha = Math.max(0, Math.min(255, Math.round(fade * 255)));
        if (bgAlpha < 12) {
            return;
        }
        int accent = (accentAlpha << 24) | IncursionClientState.captionAccentRgb;
        int panelW = Math.min(340, sw - 40);
        int textW = panelW - 22;

        // Subtle typewriter reveal over first 28 ticks; lay out from the FULL text so the
        // panel never jumps or rewraps while characters are being revealed.
        String full = IncursionClientState.captionBody;
        int visibleLen = Math.min(full.length(), Math.max(1, (elapsed * 3)));
        List<FormattedCharSequence> fullLines = font.split(Component.literal(full), textW);

        int panelH = 26 + fullLines.size() * 11;
        int x = (sw - panelW) / 2;
        int y = Math.max(46, sh - 78 - panelH);

        // Ink shadow + sharp caption panel + thick comic accent strip + portrait!
        g.fill(x + 3, y + 3, x + panelW + 3, y + panelH + 3, ((bgAlpha * 2 / 3) << 24));
        g.fill(x, y, x + panelW, y + panelH, (bgAlpha << 24) | 0x0F0A14);
        g.fill(x, y, x + 5, y + panelH, accent);
        g.outline(x, y, panelW, panelH, accent);

        boolean hasPortrait = SpeakerPortraits.drawPortrait(g, IncursionClientState.captionSpeaker, x + 10, y + 7, 26, accent);
        int tx = hasPortrait ? x + 42 : x + 11;
        String header = IncursionClientState.captionIssue.isEmpty()
            ? IncursionClientState.captionSpeaker
            : (IncursionClientState.captionIssue + "  •  " + IncursionClientState.captionSpeaker);
        g.text(font, header, tx, y + 6, accent, true);

        int ly = y + 18;
        int textColor = (accentAlpha << 24) | 0xFFF5E8;
        int remaining = visibleLen;
        for (FormattedCharSequence line : fullLines) {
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
                g.text(font, Component.literal(lineStr.substring(0, take)), tx, ly, textColor, false);
            }
            remaining -= take;
            ly += 11;
        }
    }
}
