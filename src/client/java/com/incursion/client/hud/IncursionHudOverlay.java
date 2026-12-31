package com.incursion.client.hud;

import com.incursion.client.IncursionClientState;
import com.incursion.network.IncursionPackets;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class IncursionHudOverlay implements HudElement {
    @Override
    public void update(DeltaTracker deltaTracker) {
        IncursionClientState.tickClient();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // Sky/incursion atmospheric screen tint
        int moodArgb = IncursionClientState.getMoodOverlayArgb();
        if (moodArgb != 0) {
            g.fill(0, 0, sw, sh, moodArgb);
        }
        // Shockwave / truce / ultimate pulse flash
        if (IncursionClientState.pulseTicks > 0) {
            int alpha = Math.min(110, IncursionClientState.pulseTicks * 4);
            g.fill(0, 0, sw, sh, (alpha << 24) | IncursionClientState.pulseColorRgb);
        }

        if (IncursionClientState.phaseIndex <= 0) {
            return;
        }
        Font font = mc.font;
        int x = 8;
        int y = 8;
        int panelW = 148;
        int heroRows = IncursionClientState.heroes.size();
        int panelH = 26 + heroRows * 13 + (IncursionClientState.phaseIndex == 4 ? 16 : 0);

        g.fill(x, y, x + panelW, y + panelH, 0xA8120B1C);
        g.outline(x, y, panelW, panelH, 0xFFB026FF);

        g.text(font, "Herobrine: Herodays", x + 6, y + 4, 0xFFFFD24D, true);
        if (!IncursionClientState.objectiveText.isEmpty()) {
            g.text(font, IncursionClientState.objectiveText, x + 6, y + 14, 0xFFEDE2FA, true);
        }

        int ry = y + 26;
        for (IncursionPackets.HeroPip pip : IncursionClientState.heroes) {
            int nameColor = pip.isEarthB() ? 0xFF56E8FF : 0xFF7CD1FF;
            if (pip.combatState() == 2) {
                nameColor = 0xFFFF4D4D; // DOWNED
            } else if (pip.combatState() == 1) {
                nameColor = 0xFFFFCC4D; // STAGGERED
            }
            g.text(font, pip.name(), x + 6, ry, nameColor, false);
            int barX = x + 88;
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
}
