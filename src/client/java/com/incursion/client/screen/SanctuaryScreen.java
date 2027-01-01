package com.incursion.client.screen;

import com.incursion.network.IncursionPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Dark Souls Bonfire-inspired Incursion Rift Anchor Sanctuary.
 * Rest to restore HP/stamina, channel Rift Essence into attributes, or launch Act III.
 */
public class SanctuaryScreen extends Screen {
    private final IncursionPackets.OpenSanctuaryPayload data;

    public SanctuaryScreen(IncursionPackets.OpenSanctuaryPayload data) {
        super(Component.literal("Rift Anchor Sanctuary"));
        this.data = data;
    }

    private static int upgradeCost(int lv) {
        return 40 + lv * 35;
    }

    @Override
    protected void init() {
        int panelW = 276;
        int x = (this.width - panelW) / 2;
        int y = 60;

        this.addRenderableWidget(
            Button.builder(Component.literal("Rest & Restore Vitality / Stamina"), btn -> {
                ClientPlayNetworking.send(new IncursionPackets.SanctuaryActionPayload(4));
                this.onClose();
            }).bounds(x, y, panelW, 20).build()
        );
        y += 28;

        addStatRow(x, y, panelW, 0, "Vitality (+4 HP)", data.vitalityLevel());
        y += 24;
        addStatRow(x, y, panelW, 1, "Might (+1.5 DMG)", data.mightLevel());
        y += 24;
        addStatRow(x, y, panelW, 2, "Endurance (+15 Stamina)", data.enduranceLevel());
        y += 24;
        addStatRow(x, y, panelW, 3, "Command (+15% Squad DMG)", data.commandLevel());
        y += 30;

        if (data.readyForClash()) {
            this.addRenderableWidget(
                Button.builder(Component.literal("Enter Convergence Rift (Act III)"), btn -> {
                    ClientPlayNetworking.send(new IncursionPackets.SanctuaryActionPayload(5));
                    this.onClose();
                }).bounds(x, y, panelW, 22).build()
            );
            y += 28;
        }
        this.addRenderableWidget(
            Button.builder(Component.literal("Close"), btn -> this.onClose())
                .bounds(x + 88, Math.min(this.height - 28, y), 100, 20)
                .build()
        );
    }

    private void addStatRow(int x, int y, int panelW, int statIndex, String label, int lv) {
        int cost = upgradeCost(lv);
        String btnText = lv >= 10 ? (label + " [MAX]") : (label + " Lv." + lv + "  (" + cost + " Essence)");
        final Button[] holder = new Button[1];
        Button b = Button.builder(Component.literal(btnText), btn -> {
            if (holder[0] != null) {
                holder[0].active = false; // prevent double-click buying two levels before the refreshed screen arrives
            }
            ClientPlayNetworking.send(new IncursionPackets.SanctuaryActionPayload(statIndex));
        }).bounds(x, y, panelW, 20).build();
        holder[0] = b;
        b.active = lv < 10 && data.essence() >= cost;
        this.addRenderableWidget(b);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        g.fill(0, 0, this.width, this.height, 0xAA0C0712);
        int panelW = 300;
        int startX = (this.width - panelW) / 2;
        int panelH = data.readyForClash() ? 228 : 200;
        g.fill(startX, 24, startX + panelW, 24 + panelH, 0xEE140C1F);
        g.outline(startX, 24, panelW, panelH, 0xFFFFD24D);
        g.centeredText(this.font, this.title, this.width / 2, 32, 0xFFFFD24D);
        g.centeredText(this.font,
            "Rift Essence: " + data.essence() + "   |   Earth-Prime: " + data.recruitedCount() + "/4",
            this.width / 2, 44, 0xFFD99EFF
        );
        super.extractRenderState(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
