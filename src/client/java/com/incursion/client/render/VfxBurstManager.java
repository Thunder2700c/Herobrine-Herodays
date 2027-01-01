package com.incursion.client.render;

import com.incursion.network.IncursionPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side textured 3D world-space VFX bursts.
 *
 * v1.4.0 upgrade: every effect is now drawn with real artwork (soft shockwave rings, crescent slash
 * arcs, plasma beam columns, radial sky-cracks and bloom glows) instead of flat untextured color quads.
 * Textures live at assets/incursion/textures/vfx/*.png and are tinted per-effect via vertex color.
 * Rendering uses the vanilla textured additive-style beacon-beam pipeline (POSITION_COLOR_TEX_LIGHTMAP,
 * no depth write) so the effects never write into the depth buffer and glow over the world.
 */
public final class VfxBurstManager {
    private static final int MAX_BURSTS = 48;
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final int FULL_BRIGHT = 0xF000F0;

    public static final Identifier TEX_SHOCKWAVE = Identifier.fromNamespaceAndPath("incursion", "textures/vfx/vfx_shockwave.png");
    public static final Identifier TEX_SLASH = Identifier.fromNamespaceAndPath("incursion", "textures/vfx/vfx_slash.png");
    public static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("incursion", "textures/vfx/vfx_glow.png");
    public static final Identifier TEX_PILLAR = Identifier.fromNamespaceAndPath("incursion", "textures/vfx/vfx_pillar.png");
    public static final Identifier TEX_CRACK = Identifier.fromNamespaceAndPath("incursion", "textures/vfx/vfx_crack.png");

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

    /** Textured translucent/glowing render type (vanilla beacon-beam pipeline, no depth write). */
    public static RenderType vfxType(Identifier texture) {
        return RenderTypes.beaconBeam(texture, true);
    }

    public static void addBurst(IncursionPackets.VfxBurstPayload p) {
        synchronized (BURSTS) {
            if (BURSTS.size() >= MAX_BURSTS) {
                BURSTS.remove(0);
            }
            BURSTS.add(new Burst(p));
        }
    }

    public static void clear() {
        synchronized (BURSTS) {
            BURSTS.clear();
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
        List<Burst> snapshot;
        synchronized (BURSTS) {
            if (BURSTS.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(BURSTS);
        }
        for (Burst burst : snapshot) {
            float progress = Math.min(1.0f, burst.ageTicks / (float) burst.maxTicks);
            float alphaF = (1.0f - progress) * (1.0f - progress * 0.4f);
            int alpha = Math.max(0, Math.min(235, Math.round(alphaF * 235)));
            if (alpha <= 4) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(burst.x - camPos.x, burst.y - camPos.y, burst.z - camPos.z);
            final int kind = burst.kind;
            final float scale = burst.scale;
            final float yawRad = burst.yawRad;
            final int r = burst.r, g = burst.g, b = burst.b;
            switch (kind) {
                case 0 -> {
                    final float ringRadius = scale * (0.22f + 0.95f * easeOut(progress));
                    final float ringThickness = 0.35f + 0.65f * (1.0f - progress);
                    int bright = Math.min(255, (int) (r + (255 - r) * 0.35f));
                    int brightG = Math.min(255, (int) (g + (255 - g) * 0.35f));
                    int brightB = Math.min(255, (int) (b + (255 - b) * 0.35f));
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_SHOCKWAVE), (pose, vc) -> {
                        drawRing(pose, vc, ringRadius, 1.0f, r, g, b, alpha);
                        if (progress < 0.7f) {
                            // bright white-hot leading wave just inside the main ring
                            drawRing(pose, vc, ringRadius * (0.72f + 0.1f * ringThickness), 1.0f, bright, brightG, brightB,
                                (int) (alpha * 0.72f));
                        }
                    });
                    if (progress < 0.42f) {
                        final float flashR = scale * (0.45f + 1.2f * progress);
                        final int flashA = Math.min(255, Math.round((1.0f - progress / 0.42f) * 235));
                        final int fr = Math.min(255, r + 70), fg = Math.min(255, g + 70), fb = Math.min(255, b + 70);
                        collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) ->
                            drawGlowCross(pose, vc, flashR, 0.25f, fr, fg, fb, flashA)
                        );
                    }
                }
                case 1 -> {
                    final float arcScale = scale * (0.82f + 0.26f * easeOut(Math.min(1.0f, progress * 1.6f)));
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_SLASH), (pose, vc) -> {
                        drawSlashArc(pose, vc, arcScale, yawRad, 0.32f, r, g, b, alpha);
                        // trailing after-image arc
                        drawSlashArc(pose, vc, arcScale * 0.9f, yawRad, 0.46f, 255, 255, 255, (int) (alpha * 0.45f));
                    });
                    if (progress < 0.30f) {
                        int flashA = Math.min(255, Math.round((1.0f - progress / 0.30f) * 200));
                        collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) ->
                            drawGlowCross(pose, vc, scale * 0.85f, 1.4f, 255, 245, 235, flashA)
                        );
                    }
                }
                case 2 -> {
                    final float radius = scale * (1.0f - progress * 0.5f);
                    final int core = Math.min(255, (int) (r + (255 - r) * 0.45f));
                    final int coreG = Math.min(255, (int) (g + (255 - g) * 0.45f));
                    final int coreB = Math.min(255, (int) (b + (255 - b) * 0.45f));
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_PILLAR), (pose, vc) -> {
                        drawPillar(pose, vc, radius, 54.0f, r, g, b, alpha);
                        drawPillar(pose, vc, radius * 0.46f, 54.0f, core, coreG, coreB, Math.min(255, (int) (alpha * 0.9f)));
                    });
                    if (progress < 0.6f) {
                        int glowA = Math.min(255, Math.round((1.0f - progress / 0.6f) * 220));
                        collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) ->
                            drawGlowCross(pose, vc, radius * (2.6f + progress * 3.0f), 0.12f, core, coreG, coreB, glowA)
                        );
                    }
                }
                case 3 -> {
                    final float crackRadius = scale * (0.65f + 0.5f * easeOut(progress));
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_CRACK), (pose, vc) -> {
                        drawCrack(pose, vc, crackRadius, r, g, b, alpha);
                        drawRing(pose, vc, crackRadius * 1.08f, 1.0f, 255, 255, 255, (int) (alpha * 0.35f));
                    });
                }
                case 4 -> {
                    // Singularity / black-hole vortex (inspired by Cosmic Disasters' gravitational collapse):
                    // concentric accretion rings + vertical polar ring + white-hot core pulled inward.
                    final float pull = easeOut(progress);
                    final float core = scale * (1.0f - 0.62f * pull);
                    final int cr = Math.min(255, r + 110), cg = Math.min(255, g + 110), cb = Math.min(255, b + 110);
                    final int spin = (int) (progress * 140.0f);
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_SHOCKWAVE), (pose, vc) -> {
                        drawRing(pose, vc, core, 1.0f, r, g, b, alpha);
                        drawRing(pose, vc, core * 0.72f, 1.0f, cr, cg, cb, (int) (alpha * 0.85f));
                        drawRing(pose, vc, core * 0.46f, 1.0f, 255, 255, 255, (int) (alpha * 0.7f));
                        drawVerticalRing(pose, vc, core * 0.92f, yawRad + spin, r, g, b, (int) (alpha * 0.65f));
                        drawVerticalRing(pose, vc, core * 0.60f, yawRad + spin + 1.2f, cr, cg, cb, (int) (alpha * 0.55f));
                    });
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) -> {
                        drawGlowCross(pose, vc, core * 1.55f, 0.1f, r, g, b, (int) (alpha * 0.55f));
                        drawGlowCross(pose, vc, core * 0.55f, 0.1f, 255, 250, 255, alpha);
                    });
                }
                case 5 -> {
                    // Meteor / comet streak (Doomsday-style falling debris): blazing column + white-hot head
                    // + ground flare ring as it arrives.
                    final float length = scale * (2.6f + 1.4f * progress);
                    final float rad = Math.max(0.25f, scale * 0.28f * (1.0f - 0.35f * progress));
                    final int hr = Math.min(255, r + 70), hg = Math.min(255, g + 70), hb = Math.min(255, b + 70);
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_PILLAR), (pose, vc) -> {
                        drawPillar(pose, vc, rad * 1.8f, length, r, g, b, (int) (alpha * 0.7f));
                        drawPillar(pose, vc, rad * 0.8f, length, hr, hg, hb, alpha);
                    });
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) -> {
                        drawGlowCross(pose, vc, rad * 3.2f, 0.1f, r, g, b, alpha);
                        drawGlowCross(pose, vc, rad * 1.3f, 0.1f, 255, 250, 235, alpha);
                    });
                    if (progress > 0.55f) {
                        final float ground = scale * (0.8f + 2.4f * (progress - 0.55f) / 0.45f);
                        final int ga = Math.max(0, (int) (alpha * (1.0f - (progress - 0.55f) / 0.45f) * 0.9f));
                        collector.submitCustomGeometry(poseStack, vfxType(TEX_SHOCKWAVE), (pose, vc) ->
                            drawRing(pose, vc, ground, 1.0f, hr, hg, hb, ga)
                        );
                    }
                }
                case 6 -> {
                    // Rift lightning arc: jagged vertical bolt with a hot core and ground discharge flare.
                    final float height = scale * (1.0f + 0.35f * easeOut(Math.min(1.0f, progress * 2.0f)));
                    final float width = Math.max(0.12f, scale * 0.07f);
                    final int flickerA = (int) (alpha * (0.7f + 0.3f * Math.sin(progress * 42.0f + yawRad)));
                    collector.submitCustomGeometry(poseStack, vfxType(TEX_GLOW), (pose, vc) -> {
                        drawBolt(pose, vc, height, yawRad, width * 2.6f, r, g, b, (int) (flickerA * 0.6f));
                        drawBolt(pose, vc, height, yawRad, width, 255, 250, 255, Math.max(0, flickerA));
                        drawGlowCross(pose, vc, scale * 0.55f, 0.08f, r, g, b, Math.max(0, flickerA));
                        drawRing(pose, vc, scale * (0.4f + 0.6f * progress), 1.0f, r, g, b, Math.max(0, (int) (flickerA * 0.7f)));
                    });
                }
                default -> {
                }
            }
            poseStack.popPose();
        }
    }

    private static float easeOut(float t) {
        return 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
    }

    // ------------------------------------------------------------------
    // Textured VFX primitives (shared with VfxRenderers)
    // ------------------------------------------------------------------

    /** Double-sided textured quad. Vertices in order: bottom-left, bottom-right, top-right, top-left (CCW from front). */
    public static void texturedQuad(PoseStack.Pose pose, VertexConsumer vc,
                                    float x0, float y0, float z0, float u0, float v0,
                                    float x1, float y1, float z1, float u1, float v1,
                                    float x2, float y2, float z2, float u2, float v2,
                                    float x3, float y3, float z3, float u3, float v3,
                                    float nx, float ny, float nz,
                                    int r, int g, int b, int a) {
        // Front face
        vertex(vc, pose, x0, y0, z0, u0, v0, nx, ny, nz, r, g, b, a);
        vertex(vc, pose, x1, y1, z1, u1, v1, nx, ny, nz, r, g, b, a);
        vertex(vc, pose, x2, y2, z2, u2, v2, nx, ny, nz, r, g, b, a);
        vertex(vc, pose, x3, y3, z3, u3, v3, nx, ny, nz, r, g, b, a);
        // Back face (reversed winding, flipped normal) so the quad is visible from both sides
        vertex(vc, pose, x3, y3, z3, u3, v3, -nx, -ny, -nz, r, g, b, a);
        vertex(vc, pose, x2, y2, z2, u2, v2, -nx, -ny, -nz, r, g, b, a);
        vertex(vc, pose, x1, y1, z1, u1, v1, -nx, -ny, -nz, r, g, b, a);
        vertex(vc, pose, x0, y0, z0, u0, v0, -nx, -ny, -nz, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int r, int g, int b, int a) {
        vc.addVertex(pose, x, y, z)
            .setColor(r, g, b, a)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }

    /** Horizontal textured ring on the XZ plane. The texture ring sits at 0.80 of the quad half-size. */
    public static void drawRing(PoseStack.Pose pose, VertexConsumer vc, float radius, float unusedThickness,
                                int r, int g, int b, int a) {
        float half = radius / 0.80f;
        texturedQuad(pose, vc,
            -half, 0.02f, half, 0f, 1f,
            half, 0.02f, half, 1f, 1f,
            half, 0.02f, -half, 1f, 0f,
            -half, 0.02f, -half, 0f, 0f,
            0f, 1f, 0f, r, g, b, a);
    }

    /** Soft bloom glow as a horizontal + vertical cross so it reads from any camera angle. */
    public static void drawGlowCross(PoseStack.Pose pose, VertexConsumer vc, float radius, float unusedLift,
                                     int r, int g, int b, int a) {
        // horizontal plane
        texturedQuad(pose, vc,
            -radius, 0.05f, radius, 0f, 1f,
            radius, 0.05f, radius, 1f, 1f,
            radius, 0.05f, -radius, 1f, 0f,
            -radius, 0.05f, -radius, 0f, 0f,
            0f, 1f, 0f, r, g, b, a);
        // vertical plane (XY)
        texturedQuad(pose, vc,
            -radius, 0.05f, 0f, 0f, 1f,
            radius, 0.05f, 0f, 1f, 1f,
            radius, radius * 2f + 0.05f, 0f, 1f, 0f,
            -radius, radius * 2f + 0.05f, 0f, 0f, 0f,
            0f, 0f, 1f, (int) (r * 0.85f), (int) (g * 0.85f), (int) (b * 0.85f), (int) (a * 0.7f));
        // vertical plane (ZY)
        texturedQuad(pose, vc,
            0f, 0.05f, radius, 0f, 1f,
            0f, 0.05f, -radius, 1f, 1f,
            0f, radius * 2f + 0.05f, -radius, 1f, 0f,
            0f, radius * 2f + 0.05f, radius, 0f, 0f,
            1f, 0f, 0f, (int) (r * 0.85f), (int) (g * 0.85f), (int) (b * 0.85f), (int) (a * 0.7f));
    }

    /** Crescent slash arc drawn as a single textured quad on the horizontal plane, yawed and slightly tilted. */
    public static void drawSlashArc(PoseStack.Pose pose, VertexConsumer vc, float scale, float yawRad, float tiltRad,
                                    int r, int g, int b, int a) {
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);
        float cosT = (float) Math.cos(tiltRad);
        float sinT = (float) Math.sin(tiltRad);
        // local corner (lx, lz) -> yaw rotation + tilt around X
        float[] p = new float[12];
        float[] cx = {-scale, scale, scale, -scale};
        float[] cz = {-scale, -scale, scale, scale};
        float[] uu = {0f, 1f, 1f, 0f};
        float[] vv = {1f, 1f, 0f, 0f};
        for (int i = 0; i < 4; i++) {
            float lx = cx[i], lz = cz[i];
            float rx = lx * cosY - lz * sinY;
            float rz = lx * sinY + lz * cosY;
            float ry = lz * sinT; // lift the far edge slightly
            p[i * 3] = rx;
            p[i * 3 + 1] = ry * cosT + 0.12f;
            p[i * 3 + 2] = rz;
        }
        texturedQuad(pose, vc,
            p[0], p[1], p[2], uu[0], vv[0],
            p[3], p[4], p[5], uu[1], vv[1],
            p[6], p[7], p[8], uu[2], vv[2],
            p[9], p[10], p[11], uu[3], vv[3],
            0f, 1f, 0f, r, g, b, a);
    }

    /** Volumetric-looking plasma column built from three crossed textured planes. */
    public static void drawPillar(PoseStack.Pose pose, VertexConsumer vc, float radius, float height,
                                  int r, int g, int b, int a) {
        float halfWidth = radius * 1.55f;
        for (int k = 0; k < 3; k++) {
            double ang = k * (Math.PI / 3.0);
            float dx = (float) Math.cos(ang);
            float dz = (float) Math.sin(ang);
            float x0 = -dx * halfWidth, z0 = -dz * halfWidth;
            float x1 = dx * halfWidth, z1 = dz * halfWidth;
            texturedQuad(pose, vc,
                x0, 0f, z0, 0f, 1f,
                x1, 0f, z1, 1f, 1f,
                x1, height, z1, 1f, 0f,
                x0, height, z0, 0f, 0f,
                dz, 0f, -dx, r, g, b, a);
        }
    }

    /** Radial glowing fracture halo on the horizontal plane. */
    public static void drawCrack(PoseStack.Pose pose, VertexConsumer vc, float radius,
                                 int r, int g, int b, int a) {
        float half = radius / 0.80f;
        texturedQuad(pose, vc,
            -half, 0.06f, half, 0f, 1f,
            half, 0.06f, half, 1f, 1f,
            half, 0.06f, -half, 1f, 0f,
            -half, 0.06f, -half, 0f, 0f,
            0f, 1f, 0f, r, g, b, a);
    }

    /** Textured ring standing in a vertical plane, rotated around Y by yawRad. */
    public static void drawVerticalRing(PoseStack.Pose pose, VertexConsumer vc, float radius, float yawRad,
                                        int r, int g, int b, int a) {
        float half = radius / 0.80f;
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);
        float ax = half * cosY, az = half * sinY; // along the plane
        // Quad spans along the yawed X axis and vertically in Y, sitting just above ground.
        texturedQuad(pose, vc,
            -ax, 0.07f, -az, 0f, 1f,
            ax, 0.07f, az, 1f, 1f,
            ax, 0.07f + half * 2f, az, 1f, 0f,
            -ax, 0.07f + half * 2f, -az, 0f, 0f,
            -sinY, 0f, cosY, r, g, b, a);
    }

    /** Jagged vertical lightning bolt rising from the origin, deterministic per yaw seed. */
    public static void drawBolt(PoseStack.Pose pose, VertexConsumer vc, float height, float yawRad,
                                float halfWidth, int r, int g, int b, int a) {
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);
        int segments = 5;
        float[] lx = new float[segments + 1];
        float[] ly = new float[segments + 1];
        for (int i = 0; i <= segments; i++) {
            float t = i / (float) segments;
            ly[i] = t * height;
            lx[i] = (i == 0 || i == segments) ? 0f
                : (float) (Math.sin(i * 2.7 + yawRad * 3.1) * height * 0.09);
        }
        for (int i = 0; i < segments; i++) {
            float dx = lx[i + 1] - lx[i];
            float dy = ly[i + 1] - ly[i];
            float len = Math.max(1e-4f, (float) Math.sqrt(dx * dx + dy * dy));
            float px = -dy / len * halfWidth;
            float py = dx / len * halfWidth;
            float a0x = lx[i] - px, a0y = ly[i] - py;
            float a1x = lx[i] + px, a1y = ly[i] + py;
            float b0x = lx[i + 1] - px, b0y = ly[i + 1] - py;
            float b1x = lx[i + 1] + px, b1y = ly[i + 1] + py;
            texturedQuad(pose, vc,
                a0x * cosY, 0.09f + a0y, a0x * sinY, 0f, 1f,
                a1x * cosY, 0.09f + a1y, a1x * sinY, 1f, 1f,
                b1x * cosY, 0.09f + b1y, b1x * sinY, 1f, 0f,
                b0x * cosY, 0.09f + b0y, b0x * sinY, 0f, 0f,
                -sinY, 0f, cosY, r, g, b, a);
        }
    }
}
