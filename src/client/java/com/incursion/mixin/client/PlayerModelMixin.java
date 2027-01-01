package com.incursion.mixin.client;

import com.incursion.client.render.CinematicPoseManager;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies keyframe anime/cutscene bone poses to real Full Netherite player avatars. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void incursion$applyCinematicPlayerPose(AvatarRenderState state, CallbackInfo ci) {
        CinematicPoseManager.applyToModel((PlayerModel) (Object) this, state.id, state.ageInTicks);
    }
}
