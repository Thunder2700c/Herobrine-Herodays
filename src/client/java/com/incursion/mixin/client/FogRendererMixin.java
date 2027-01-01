package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World-space volumetric fog shifting for Incursion moods.
 * Replaces flat 2D screen tints with real FogData blending (compatible with MC 26.4.1 RenderPearl).
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void incursion$applyIncursionFog(
        Camera camera,
        int renderDistanceChunks,
        DeltaTracker deltaTracker,
        float darknessScale,
        ClientLevel level,
        boolean renderSkyFog,
        CallbackInfoReturnable<FogData> cir
    ) {
        float blend = IncursionClientState.getSkyBlend();
        if (blend <= 0.01f) {
            return;
        }
        FogData data = cir.getReturnValue();
        if (data == null || data.color == null) {
            return;
        }
        int mood = IncursionClientState.renderSkyMood;
        float tr, tg, tb;
        float envStartFactor = 1.0f;
        float envEndFactor = 1.0f;
        if (mood == 1) {
            // Issue #1: Dark apocalyptic destruction atmosphere (charcoal-crimson ash fog!)
            tr = 0.14f; tg = 0.025f; tb = 0.07f;
            envStartFactor = 0.22f;
            envEndFactor = 0.62f;
            data.shouldCreateBossFog = true;
        } else if (mood == 2) {
            // Issue #3: Colliding cyan-violet Earth-B Rift
            tr = 0.16f; tg = 0.11f; tb = 0.36f;
            envStartFactor = 0.40f;
            envEndFactor = 0.78f;
        } else if (mood == 3) {
            // Issue #4: God Emperor Herobrine blood-storm
            tr = 0.25f; tg = 0.03f; tb = 0.12f;
            envStartFactor = 0.24f;
            envEndFactor = 0.66f;
            data.shouldCreateBossFog = true;
        } else if (mood == 4) {
            // Victory Dawn
            tr = 0.94f; tg = 0.68f; tb = 0.36f;
        } else {
            return;
        }

        float flashBoost = IncursionClientState.flashTicks > 0 ? Math.min(0.45f, IncursionClientState.flashTicks * 0.025f) : 0.0f;
        Vector4f c = data.color;
        c.x = lerp(c.x, Math.min(1.0f, tr + flashBoost), blend);
        c.y = lerp(c.y, Math.min(1.0f, tg + flashBoost * 0.35f), blend);
        c.z = lerp(c.z, Math.min(1.0f, tb + flashBoost * 0.75f), blend);
        data.environmentalStart = lerp(data.environmentalStart, data.environmentalEnd * envStartFactor, blend * 0.6f);
        data.environmentalEnd = lerp(data.environmentalEnd, data.environmentalEnd * envEndFactor, blend * 0.6f);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
