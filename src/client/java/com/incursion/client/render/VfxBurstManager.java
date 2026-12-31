package com.incursion.client.render;

import com.incursion.network.IncursionPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Client-side 3D world-space volumetric VFX bursts (clean-room MIT-style techniques adapted
 * from open-source Fabric VFX patterns like BBSVFX energy beams/slash arcs & orbital-laser rings).
 * Zero external library dependencies; uses MC 26.4.1 RenderTypes.lightning() batched submits.
 */
public final class VfxBurstManager {
    private static final int MAX_BURSTS = 48;
    private static final List<Burst> BURSTS = new ArrayList<>();

    private static final class Burst {
        final int kind; // 0=shockwave ring, 1=crescent slash arc, 2=volumetric sky pillar, 3=sky-crack halo
        final double x, y, z;
        final float yawRad;
        final float scale;
        final int r, g, b;
        final int maxTicks;
        int ageTicks = 0;

        Burst(IncursionPackets.VfxBurstPayload p) {
            this.kind = p.kind();
            this.x = p.x();
            this.y = p.y();
            this.z = p.z();
            this.yawRad = (float) Math.toRadians(p.yaw());
            this.scale = Math.max(0.5f, p.scale());
            int rgb = p.colorRgb() & 0xFFFFFF;
            this.r = (rgb >> 16) & 0xFF;
            this.g = (rgb >> 8) & 0xFF;
            this.b = rgb & 0xFF;
            this.maxTicks = Math.max(6, p.durationTicks());
        }
    }

    private VfxBurstManager() {
    }

    public static void addBurst(IncursionPackets.VfxBurstPayload p) {
        synchronized (BURSTS) {
            if (BURSTS.size() >= MAX_BURSTS) {
                BURSTS.remove(0);
            }
            BURSTS.add(new Burst(p));
        }
    }

    public static void tick() {
        synchronized (BURSTS) {
            Iterator<Burst> it = BURSTS.iterator();
            while (it.hasNext()) {
                Burst b = it.next();
                b.ageTicks++;
                if (b.ageTicks >= b.maxTicks) {
                    it.remove();
                }
            }
        }
    }

    public static void submitWorldBursts(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
        if (BURSTS.isEmpty()) {
            return;
        }
        List<Burst> snapshot;
        synchronized (BURSTS) {
            snapshot = new ArrayList<>(BURSTS);
        }
        for (Burst burst : snapshot) {
            float progress = Math.min(1.0f, burst.ageTicks / (float) burst.maxTicks);
            float alphaF = (1.0f - progress) * (1.0f - progress * 0.4f);
            int alpha = Math.max(0, Math.min(220, Math.round(alphaF * 220)));
            if (alpha <= 4) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(burst.x - camPos.x, burst.y - camPos.y, burst.z - camPos.z);
            final int kind = burst.kind;
            final float scale = burst.scale;
            final float yawRad = burst.yawRad;
            final int r = burst.r, g = burst.g, b = burst.b;
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                switch (kind) {
                    case 0 -> drawShockwaveRing(mat, vc, scale * (0.18f + 0.82f * easeOut(progress)), 0.35f + 0.65f * (1.0f - progress), 28, r, g, b, alpha);
                    case 1 -> drawCrescentSlash(mat, vc, scale, yawRad, progress, r, g, b, alpha);
                    case 2 -> drawVolumetricPillar(mat, vc, scale * (1.0f - progress * 0.55f), 54.0f, r, g, b, alpha);
                    case 3 -> drawSkyCrackHalo(mat, vc, scale * (0.65f + 0.35f * easeOut(progress)), progress, r, g, b, alpha);
                }
            });
            poseStack.popPose();
        }
    }

    private static float easeOut(float t) {
        return 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
    }

    static void drawShockwaveRing(Matrix4f mat, VertexConsumer vc, float radius, float thickness, int segments, int r, int g, int b, int a) {
        float inner = Math.max(0.05f, radius - thickness);
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Horizontal energy ring (double-sided)
            quad(vc, mat,
                c0 * inner, 0, s0 * inner, c0 * radius, 0, s0 * radius,
                c1 * radius, 0, s1 * radius, c1 * inner, 0, s1 * inner,
                r, g, b, a);
            // Subtle vertical lip for 3D depth
            quad(vc, mat,
                c0 * radius, 0, s0 * radius, c1 * radius, 0, s1 * radius,
                c1 * radius, thickness * 1.4f, s1 * radius, c0 * radius, thickness * 1.4f, s0 * radius,
                r, g, b, a / 2);
        }
    }

    private static void drawCrescentSlash(Matrix4f mat, VertexConsumer vc, float scale, float yawRad, float progress, int r, int g, int b, int a) {
        int segs = 16;
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);
        float startAng = -1.25f + progress * 0.45f;
        float endAng = 1.25f + progress * 0.25f;
        float tilt = 0.28f;
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float ang0 = startAng + (endAng - startAng) * t0;
            float ang1 = startAng + (endAng - startAng) * t1;
            float w0 = (float) Math.sin(t0 * Math.PI) * scale * 0.34f * (1.0f - progress * 0.5f);
            float w1 = (float) Math.sin(t1 * Math.PI) * scale * 0.34f * (1.0f - progress * 0.5f);

            float ox0 = (float) Math.cos(ang0) * scale, oz0 = (float) Math.sin(ang0) * scale;
            float ix0 = (float) Math.cos(ang0) * (scale - w0), iz0 = (float) Math.sin(ang0) * (scale - w0);
            float ox1 = (float) Math.cos(ang1) * scale, oz1 = (float) Math.sin(ang1) * scale;
            float ix1 = (float) Math.cos(ang1) * (scale - w1), iz1 = (float) Math.sin(ang1) * (scale - w1);

            float oy0 = oz0 * tilt, iy0 = iz0 * tilt;
            float oy1 = oz1 * tilt, iy1 = iz1 * tilt;

            // Rotate by yaw around Y
            quad(vc, mat,
                rotX(ix0, iz0, cosY, sinY), iy0, rotZ(ix0, iz0, cosY, sinY),
                rotX(ox0, oz0, cosY, sinY), oy0, rotZ(ox0, oz0, cosY, sinY),
                rotX(ox1, oz1, cosY, sinY), oy1, rotZ(ox1, oz1, cosY, sinY),
                rotX(ix1, iz1, cosY, sinY), iy1, rotZ(ix1, iz1, cosY, sinY),
                255, 255, 255, a);
            quad(vc, mat,
                rotX(ix0, iz0, cosY, sinY), iy0 - 0.14f, rotZ(ix0, iz0, cosY, sinY),
                rotX(ox0, oz0, cosY, sinY), oy0 + 0.14f, rotZ(ox0, oz0, cosY, sinY),
                rotX(ox1, oz1, cosY, sinY), oy1 + 0.14f, rotZ(ox1, oz1, cosY, sinY),
                rotX(ix1, iz1, cosY, sinY), iy1 - 0.14f, rotZ(ix1, iz1, cosY, sinY),
                r, g, b, (int) (a * 0.72f));
        }
    }

    static void drawVolumetricPillar(Matrix4f mat, VertexConsumer vc, float radius, float height, int r, int g, int b, int a) {
        int sides = 10;
        // Inner white-hot core
        float coreR = radius * 0.42f;
        for (int i = 0; i < sides; i++) {
            double a0 = (Math.PI * 2.0 * i) / sides;
            double a1 = (Math.PI * 2.0 * (i + 1)) / sides;
            float x0 = (float) Math.cos(a0) * coreR, z0 = (float) Math.sin(a0) * coreR;
            float x1 = (float) Math.cos(a1) * coreR, z1 = (float) Math.sin(a1) * coreR;
            quad(vc, mat, x0, 0, z0, x1, 0, z1, x1, height, z1, x0, height, z0, 255, 255, 255, a);
        }
        // Outer translucent plasma shell
        for (int i = 0; i < sides; i++) {
            double a0 = (Math.PI * 2.0 * i) / sides;
            double a1 = (Math.PI * 2.0 * (i + 1)) / sides;
            float x0 = (float) Math.cos(a0) * radius, z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, z1 = (float) Math.sin(a1) * radius;
            quad(vc, mat, x0, 0, z0, x1, 0, z1, x1, height, z1, x0, height, z0, r, g, b, a / 2);
        }
    }

    private static void drawSkyCrackHalo(Matrix4f mat, VertexConsumer vc, float radius, float progress, int r, int g, int b, int a) {
        drawShockwaveRing(mat, vc, radius, 0.9f, 24, r, g, b, a);
        // Jagged radial crack spokes pointing inward/outward
        int spokes = 12;
        float spin = progress * 0.8f;
        for (int i = 0; i < spokes; i++) {
            double ang = spin + (Math.PI * 2.0 * i) / spokes;
            float len = (i % 2 == 0) ? radius * 0.55f : radius * 0.35f;
            float cx = (float) Math.cos(ang), cz = (float) Math.sin(ang);
            float px = -cz * 0.22f, pz = cx * 0.22f;
            quad(vc, mat,
                cx * radius - px, 0, cz * radius - pz,
                cx * radius + px, 0, cz * radius + pz,
                cx * (radius + len), (i % 2 == 0 ? 0.9f : -0.6f), cz * (radius + len),
                cx * (radius + len * 0.5f), 0.1f, cz * (radius + len * 0.5f),
                r, g, b, a);
        }
    }

    private static float rotX(float x, float z, float cosY, float sinY) {
        return x * cosY - z * sinY;
    }

    private static float rotZ(float x, float z, float cosY, float sinY) {
        return x * sinY + z * cosY;
    }

    static void quad(VertexConsumer vc, Matrix4f mat,
                     float x0, float y0, float z0,
                     float x1, float y1, float z1,
                     float x2, float y2, float z2,
                     float x3, float y3, float z3,
                     int r, int g, int b, int a) {
        // Front face
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
        // Back face (always visible regardless of camera angle!)
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
    }
}
