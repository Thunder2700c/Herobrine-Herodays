package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Real 3D sky-dome tinting via SkyRenderState (MC 26.4.1 RenderPearl pipeline).
 * Shifts skyColor, sunrise/sunset crimson ring, eerie daylight stars, and End rift flashes.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void incursion$applyIncursionSky(
        ClientLevel level,
        float partialTick,
        Camera camera,
        SkyRenderState state,
        CallbackInfo ci
    ) {
        float blend = IncursionClientState.getSkyBlend();
        if (blend <= 0.01f) {
            return;
        }
        int mood = IncursionClientState.skyMood;
        if (state.skybox == DimensionType.Skybox.END) {
            if (mood == 2 || mood == 3 || IncursionClientState.flashTicks > 0) {
                float pulse = IncursionClientState.flashTicks > 0 ? 0.85f : (0.18f + 0.12f * (float) Math.sin((level.getGameTime() + partialTick) * 0.08));
                state.endFlashIntensity = Math.max(state.endFlashIntensity, pulse * blend);
            }
            return;
        }
        if (state.skybox != DimensionType.Skybox.OVERWORLD || state.skyColor == null) {
            return;
        }
        float tr, tg, tb, hr, hg, hb, starTarget;
        if (mood == 1) {
            // Dark destruction sky so glowing colliding Cube Earths pop sharply!
            tr = 0.055f; tg = 0.015f; tb = 0.045f;
            hr = 0.78f; hg = 0.10f; hb = 0.22f;
            starTarget = 0.95f;
        } else if (mood == 2) {
            tr = 0.10f; tg = 0.05f; tb = 0.24f;
            hr = 0.12f; hg = 0.82f; hb = 0.96f;
            starTarget = 0.65f;
        } else if (mood == 3) {
            tr = 0.14f; tg = 0.02f; tb = 0.07f;
            hr = 0.95f; hg = 0.22f; hb = 0.18f;
            starTarget = 0.88f;
        } else if (mood == 4) {
            tr = 0.88f; tg = 0.62f; tb = 0.34f;
            hr = 1.0f; hg = 0.84f; hb = 0.44f;
            starTarget = 0.0f;
        } else {
            return;
        }
        float flash = IncursionClientState.flashTicks > 0 ? Math.min(0.45f, IncursionClientState.flashTicks * 0.025f) : 0.0f;
        Vector3fc base = state.skyColor;
        state.skyColor = new Vector3f(
            lerp(base.x(), Math.min(1.0f, tr + flash), blend),
            lerp(base.y(), Math.min(1.0f, tg + flash * 0.25f), blend),
            lerp(base.z(), Math.min(1.0f, tb + flash * 0.65f), blend)
        );
        state.sunriseAndSunsetColor = new Vector4f(hr, hg, hb, Math.min(0.95f, 0.75f * blend));
        state.starBrightness = lerp(state.starBrightness, starTarget, blend);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
