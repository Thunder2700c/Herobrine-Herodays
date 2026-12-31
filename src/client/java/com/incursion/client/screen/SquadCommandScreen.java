package com.incursion.client.screen;

import com.incursion.entity.base.HeroStance;
import com.incursion.network.IncursionPackets;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class SquadCommandScreen extends Screen {
    private final List<IncursionPackets.HeroPip> heroes;

    public SquadCommandScreen(List<IncursionPackets.HeroPip> heroes) {
        super(Component.literal("Squad Tactical Command"));
        this.heroes = heroes;
    }

    @Override
    protected void init() {
        int panelW = 280;
        int startX = (this.width - panelW) / 2;
        int y = 52;

        // Rally All button
        this.addRenderableWidget(
            Button.builder(Component.literal("Rally All Heroes"), btn -> {
                ClientPlayNetworking.send(new IncursionPackets.SquadCommandPayload(1, 0));
                this.onClose();
            }).bounds(startX, y, panelW, 20).build()
        );
        y += 28;

        for (IncursionPackets.HeroPip pip : heroes) {
            final int heroIdx = pip.heroIndex();
            String stanceName = HeroStance.byId(pip.stance()).displayName();
            this.addRenderableWidget(
                Button.builder(Component.literal("Stance: " + stanceName), btn -> {
                    ClientPlayNetworking.send(new IncursionPackets.SquadCommandPayload(0, heroIdx));
                    this.onClose();
                }).bounds(startX + 128, y, 86, 18).build()
            );
            if (pip.combatState() == 2) {
                this.addRenderableWidget(
                    Button.builder(Component.literal("Revive"), btn -> {
                        ClientPlayNetworking.send(new IncursionPackets.SquadCommandPayload(2, heroIdx));
                        this.onClose();
                    }).bounds(startX + 218, y, 62, 18).build()
                );
            }
            y += 22;
        }

        this.addRenderableWidget(
            Button.builder(Component.literal("Close"), btn -> this.onClose())
                .bounds(startX + 90, Math.min(this.height - 28, y + 12), 100, 20)
                .build()
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        g.fill(0, 0, this.width, this.height, 0x99100918);
        int panelW = 296;
        int startX = (this.width - panelW) / 2;
        int panelH = 88 + heroes.size() * 22;
        g.fill(startX, 32, startX + panelW, 32 + panelH, 0xDD170F26);
        g.outline(startX, 32, panelW, panelH, 0xFFB026FF);
        g.centeredText(this.font, this.title, this.width / 2, 38, 0xFFFFD24D);

        int y = 84;
        for (IncursionPackets.HeroPip pip : heroes) {
            int hpPct = Math.round(pip.hpRatio() * 100);
            String state = pip.combatState() == 2 ? " [DOWN]" : (pip.combatState() == 1 ? " [KNEEL]" : (" " + hpPct + "%"));
            int color = pip.combatState() == 2 ? 0xFFFF5555 : (pip.isEarthB() ? 0xFF56E8FF : 0xFF7CD1FF);
            g.text(this.font, pip.name() + state, startX + 10, y + 4, color, true);
            y += 22;
        }
        super.extractRenderState(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
