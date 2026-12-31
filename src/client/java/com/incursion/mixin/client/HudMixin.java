package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides vanilla hotbar, hearts, food, and crosshair cleanly during Genshin-style cutscenes. */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void incursion$hideHudDuringCutscene(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (IncursionClientState.isCutsceneActive()) {
            ci.cancel();
        }
    }
}
