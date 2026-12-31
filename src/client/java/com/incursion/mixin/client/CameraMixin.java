package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Real 3D Genshin Impact-style cinematic camera override (MC 26.4.1).
 * Switches the camera to detached 3rd-person rails so the player watches their own
 * Full Netherite character battle Herobrine, then smoothly eases back into control.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Vec3 position;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void incursion$applyCutsceneCamera(float partialTick, CallbackInfo ci) {
        float shake = IncursionClientState.getShakeAmount();
        if (IncursionClientState.isCameraOverridden()) {
            double cx, cy, cz, lx, ly, lz;
            if (IncursionClientState.isCutsceneActive()) {
                float t = IncursionClientState.getCutsceneEaseProgress(partialTick);
                cx = lerp(IncursionClientState.camStartX, IncursionClientState.camEndX, t);
                cy = lerp(IncursionClientState.camStartY, IncursionClientState.camEndY, t);
                cz = lerp(IncursionClientState.camStartZ, IncursionClientState.camEndZ, t);
                lx = lerp(IncursionClientState.lookStartX, IncursionClientState.lookEndX, t);
                ly = lerp(IncursionClientState.lookStartY, IncursionClientState.lookEndY, t);
                lz = lerp(IncursionClientState.lookStartZ, IncursionClientState.lookEndZ, t);
                IncursionClientState.lastCamX = (float) cx;
                IncursionClientState.lastCamY = (float) cy;
                IncursionClientState.lastCamZ = (float) cz;
                IncursionClientState.lastLookX = (float) lx;
                IncursionClientState.lastLookY = (float) ly;
                IncursionClientState.lastLookZ = (float) lz;
            } else {
                cx = IncursionClientState.lastCamX;
                cy = IncursionClientState.lastCamY;
                cz = IncursionClientState.lastCamZ;
                lx = IncursionClientState.lastLookX;
                ly = IncursionClientState.lastLookY;
                lz = IncursionClientState.lastLookZ;
            }

            double dx = lx - cx;
            double dy = ly - cy;
            double dz = lz - cz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            float cutYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float cutPitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.max(0.0001, horiz))));

            if (IncursionClientState.isCutsceneActive()) {
                this.detached = true;
                this.setPosition(cx, cy, cz);
                this.setRotation(cutYaw, cutPitch);
            } else {
                // Smooth camera glide back to normal player shoulders
                float e = IncursionClientState.getEaseOutBlend(partialTick);
                double nx = lerp(cx, this.position.x, e);
                double ny = lerp(cy, this.position.y, e);
                double nz = lerp(cz, this.position.z, e);
                float nYaw = lerpAngle(cutYaw, this.yRot, e);
                float nPitch = (float) lerp(cutPitch, this.xRot, e);
                this.detached = e < 0.90f;
                this.setPosition(nx, ny, nz);
                this.setRotation(nYaw, nPitch);
            }
        }

        // Trauma-based camera shake works in BOTH cutscenes and normal gameplay!
        if (shake > 0.005f) {
            float time = (IncursionClientState.shakeTicks + partialTick) * 2.1f;
            float syaw = (float) (Math.sin(time * 3.7f) + Math.cos(time * 1.9f)) * 1.8f * shake;
            float spitch = (float) (Math.cos(time * 4.3f) + Math.sin(time * 2.3f)) * 1.4f * shake;
            this.setRotation(this.yRot + syaw, this.xRot + spitch);
            double ox = Math.sin(time * 5.1f) * 0.14 * shake;
            double oy = Math.cos(time * 4.7f) * 0.10 * shake;
            this.setPosition(this.position.x + ox, this.position.y + oy, this.position.z);
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void incursion$applyFovPunch(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (IncursionClientState.fovPunch > 0.05f) {
            cir.setReturnValue(Math.min(130.0f, cir.getReturnValue() + IncursionClientState.fovPunch));
        }
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static float lerpAngle(float a, float b, float t) {
        float diff = b - a;
        while (diff < -180.0f) {
            diff += 360.0f;
        }
        while (diff > 180.0f) {
            diff -= 360.0f;
        }
        return a + diff * t;
    }
}
