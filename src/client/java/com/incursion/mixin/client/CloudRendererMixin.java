package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla clouds are hidden while an Incursion sky is active so the space sky and colliding
 * Earths stay clean (previously grey vanilla clouds smeared over the maroon sky).
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
            at = @At("HEAD"), cancellable = true)
    private void incursion$hideCloudsDuringIncursion(CloudStatus status, RenderPass pass, CallbackInfo ci) {
        int mood = IncursionClientState.renderSkyMood;
        if (mood >= 1 && mood <= 3 && IncursionClientState.getSkyBlend() > 0.12f) {
            ci.cancel();
        }
    }
}
