package com.incursion.mixin.client;

import com.incursion.client.IncursionClientState;
import com.incursion.client.render.CubePlanetSkyRenderer;
import com.mojang.renderpearl.api.commands.RenderPass;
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
 * v1.5.0 Sky pipeline (MC 26.4.1 RenderPearl).
 *
 * - extractRenderState: tints the vanilla sky disc/stars/fog fallback while our sky fades in/out.
 * - prepare: builds the Incursion sky mesh + procedural atlas BEFORE command submission.
 * - render (RETURN = every return opcode, so it now runs for BOTH the Overworld and End skybox
 *   paths; previously TAIL missed the End early-return that made the Convergence Rift a flat
 *   maroon vanilla End sky): draws our full spherical sky dome, stars, nebulae, rift FX and
 *   realistic Earth planets with Doomsday's END_SKY POSITION_TEX_COLOR pipeline.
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
        // If the custom sky GPU pipeline failed on this renderer, leave the vanilla sky untouched so the
        // player sees the normal sky instead of a near-black tinted sky.
        if (!CubePlanetSkyRenderer.isHealthy()) {
            return;
        }
        int mood = IncursionClientState.renderSkyMood;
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
            tr = 0.012f; tg = 0.014f; tb = 0.038f;
            hr = 0.48f; hg = 0.07f; hb = 0.20f;
            starTarget = 1.0f;
        } else if (mood == 2) {
            tr = 0.018f; tg = 0.030f; tb = 0.085f;
            hr = 0.10f; hg = 0.66f; hb = 0.92f;
            starTarget = 0.85f;
        } else if (mood == 3) {
            tr = 0.045f; tg = 0.008f; tb = 0.022f;
            hr = 0.85f; hg = 0.14f; hb = 0.14f;
            starTarget = 0.95f;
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

    @Inject(method = "prepare", at = @At("HEAD"))
    private void incursion$prepareSky(SkyRenderState state, CallbackInfo ci) {
        CubePlanetSkyRenderer.prepare(state);
    }

    /** @At("RETURN") injects before every RETURN opcode (End-skybox return + Overworld return). */
    @Inject(method = "render", at = @At("RETURN"))
    private void incursion$renderSkyPlanets(
        SkyRenderState state,
        RenderPass pass,
        Vector4f fogColor,
        CallbackInfo ci
    ) {
        CubePlanetSkyRenderer.renderSky(pass, state);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void incursion$closeSky(CallbackInfo ci) {
        CubePlanetSkyRenderer.close();
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
