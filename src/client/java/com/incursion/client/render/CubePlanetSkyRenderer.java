package com.incursion.client.render;

import com.incursion.client.IncursionClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * Renders the iconic Secret Wars / Incursion sky phenomenon in real 3D:
 * - Side A (North sky): TWO approaching Minecraft Cube Earths drifting closer together
 *   with glowing rift lightning arcs snapping between them.
 * - Side B (Opposite South sky): TWO half-destroyed colliding Cube Planets slammed together
 *   with a blazing magma-violet fault seam and drifting shattered cube debris chunks!
 * Textures live at assets/incursion/textures/environment/{earth_prime_planet,earth_b_planet}.png
 * so they can be swapped with custom generated artwork anytime.
 */
public final class CubePlanetSkyRenderer {
    private static final Identifier TEX_EARTH_PRIME =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_prime_planet.png");
    private static final Identifier TEX_EARTH_B =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_b_planet.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    private CubePlanetSkyRenderer() {
    }

    public static void submitSkyPlanets(PoseStack poseStack, SubmitNodeCollector collector) {
        int mood = IncursionClientState.skyMood;
        if (mood < 1 || mood > 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float time = (mc.level.getGameTime() % 24000L) * 0.01f;
        float approach = mood == 1 ? (0.35f + 0.15f * (float) Math.sin(time * 0.4f)) : (mood == 2 ? 0.65f : 0.85f);

        // SIDE A (North sky: -Z): Two Cube Earths approaching each other!
        float gap = 36.0f - approach * 16.0f;
        poseStack.pushPose();
        poseStack.translate(-gap * 0.5f, 58.0f, -108.0f);
        poseStack.rotateDegrees(Axis.YP, time * 4.5f + 22.0f);
        poseStack.rotateDegrees(Axis.XP, 16.0f);
        drawTexturedCube(poseStack, collector, TEX_EARTH_PRIME, 14.5f, 255, 255, 255, 245);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(gap * 0.5f, 61.0f, -104.0f);
        poseStack.rotateDegrees(Axis.YP, -time * 5.0f - 18.0f);
        poseStack.rotateDegrees(Axis.ZP, 18.0f);
        drawTexturedCube(poseStack, collector, TEX_EARTH_B, 14.0f, 255, 225, 240, 245);
        poseStack.popPose();

        // Glowing rift arc bridging the approaching pair
        poseStack.pushPose();
        poseStack.translate(0.0f, 59.5f, -106.0f);
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            Matrix4f m = pose.pose();
            float w = gap * 0.48f;
            float jitter = (float) Math.sin(time * 22.0f) * 2.2f;
            VfxBurstManager.quad(vc, m, -w, -1.2f, 0, 0, jitter - 1.6f, 0, 0, jitter + 1.6f, 0, -w, 1.2f, 0, 255, 70, 140, 210);
            VfxBurstManager.quad(vc, m, 0, jitter - 1.6f, 0, w, -1.2f, 0, w, 1.2f, 0, 0, jitter + 1.6f, 0, 80, 230, 255, 210);
        });
        poseStack.popPose();

        // SIDE B (Opposite South sky: +Z): TWO HALF-DESTROYED COLLIDING CUBE PLANETS!
        poseStack.pushPose();
        poseStack.translate(-8.5f, 52.0f, 106.0f);
        poseStack.rotateDegrees(Axis.ZP, 28.0f);
        poseStack.rotateDegrees(Axis.YP, 36.0f);
        drawTexturedCube(poseStack, collector, TEX_EARTH_PRIME, 16.0f, 235, 195, 205, 245);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(9.5f, 54.0f, 102.0f);
        poseStack.rotateDegrees(Axis.ZP, -24.0f);
        poseStack.rotateDegrees(Axis.YP, -30.0f);
        drawTexturedCube(poseStack, collector, TEX_EARTH_B, 16.0f, 255, 175, 195, 245);
        poseStack.popPose();

        // Collision magma-violet blast ring & shattered floating cube debris chunks!
        poseStack.pushPose();
        poseStack.translate(0.5f, 53.0f, 104.0f);
        poseStack.rotateDegrees(Axis.XP, 72.0f);
        poseStack.rotateDegrees(Axis.ZP, time * 8.0f);
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            Matrix4f m = pose.pose();
            VfxBurstManager.drawShockwaveRing(m, vc, 22.0f, 3.6f, 24, 255, 85, 38, 225);
            VfxBurstManager.drawShockwaveRing(m, vc, 28.5f, 2.2f, 24, 215, 38, 160, 170);
        });
        poseStack.popPose();

        // 5 shattered cube debris chunks flying outward from the collision zone
        float[][] debris = {
            {-22f, 44f, 94f, 3.2f},
            {23f, 66f, 92f, 2.8f},
            {-14f, 74f, 96f, 2.2f},
            {18f, 38f, 96f, 3.5f},
            {2f, 76f, 90f, 2.4f}
        };
        for (int i = 0; i < debris.length; i++) {
            float[] d = debris[i];
            poseStack.pushPose();
            poseStack.translate(d[0], d[1] + (float) Math.sin(time * 2.0f + i) * 1.4f, d[2]);
            poseStack.rotateDegrees(Axis.YP, time * 9.0f + i * 50.0f);
            poseStack.rotateDegrees(Axis.XP, time * 6.0f + i * 33.0f);
            drawTexturedCube(poseStack, collector, (i % 2 == 0) ? TEX_EARTH_PRIME : TEX_EARTH_B, d[3], 255, 190, 180, 235);
            poseStack.popPose();
        }
    }

    private static void drawTexturedCube(PoseStack poseStack, SubmitNodeCollector collector, Identifier tex, float half, int r, int g, int b, int a) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(tex), (pose, vc) -> {
            Matrix4f m = pose.pose();
            // 6 faces of the Minecraft Cube Planet!
            face(vc, m, -half, -half,  half,  half, -half,  half,  half,  half,  half, -half,  half,  half, 0, 0, 1, r, g, b, a);
            face(vc, m,  half, -half, -half, -half, -half, -half, -half,  half, -half,  half,  half, -half, 0, 0, -1, r, g, b, a);
            face(vc, m, -half, -half, -half, -half, -half,  half, -half,  half,  half, -half,  half, -half, -1, 0, 0, r, g, b, a);
            face(vc, m,  half, -half,  half,  half, -half, -half,  half,  half, -half,  half,  half,  half, 1, 0, 0, r, g, b, a);
            face(vc, m, -half,  half,  half,  half,  half,  half,  half,  half, -half, -half,  half, -half, 0, 1, 0, r, g, b, a);
            face(vc, m, -half, -half, -half,  half, -half, -half,  half, -half,  half, -half, -half,  half, 0, -1, 0, r, g, b, a);
        });
    }

    private static void face(VertexConsumer vc, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float nx, float ny, float nz,
                             int r, int g, int b, int a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(nx, ny, nz);
    }
}
