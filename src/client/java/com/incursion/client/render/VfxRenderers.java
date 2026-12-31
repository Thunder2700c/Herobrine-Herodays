package com.incursion.client.render;

import com.incursion.entity.projectile.HeroAbilityEntities;
import com.incursion.entity.projectile.RiftBoltEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * Pure-Fabric 3D procedural glowing renderers replacing all 6 NoopRenderers:
 * - RiftBolt: crimson-violet energy diamond + halo
 * - RicochetShield: spinning cobalt-cyan kinetic shield disc with gold core
 * - HomingMissile: gold-orange plasma warhead dart + flaring exhaust cone
 * - ChaosOrb: pulsing magenta core wrapped in dual tilted orbital rings
 * - RuneRing: rotating Astral Warden golden hexagram mandala (R = 4.0)
 * - OrbitalBeam: synced shrinking cyan warning reticle -> blazing 64m orbital laser column!
 */
public final class VfxRenderers {
    private VfxRenderers() {
    }

    public static class SimpleVfxState extends EntityRenderState {
        public float spinTicks = 0f;
        public boolean flag = false;
        public float param = 0f;
    }

    public static class RiftBoltRenderer extends EntityRenderer<RiftBoltEntity, SimpleVfxState> {
        public RiftBoltRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(RiftBoltEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.2, 0.0);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 18.0f);
            poseStack.rotateDegrees(Axis.XP, state.spinTicks * 11.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                drawDiamond(mat, vc, 0.24f, 255, 220, 240, 235);
                drawDiamond(mat, vc, 0.44f, 220, 32, 130, 125);
            });
            poseStack.popPose();
        }
    }

    public static class RicochetShieldRenderer extends EntityRenderer<HeroAbilityEntities.RicochetShieldEntity, SimpleVfxState> {
        public RicochetShieldRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(HeroAbilityEntities.RicochetShieldEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.15, 0.0);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 28.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                VfxBurstManager.drawShockwaveRing(mat, vc, 0.62f, 0.16f, 16, 48, 155, 255, 230);
                VfxBurstManager.drawShockwaveRing(mat, vc, 0.42f, 0.14f, 14, 240, 250, 255, 210);
                drawDiamond(mat, vc, 0.18f, 255, 220, 90, 240);
            });
            poseStack.popPose();
        }
    }

    public static class HomingMissileRenderer extends EntityRenderer<HeroAbilityEntities.HomingMissileEntity, SimpleVfxState> {
        public HomingMissileRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(HeroAbilityEntities.HomingMissileEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.12, 0.0);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 22.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                drawDiamond(mat, vc, 0.22f, 255, 245, 190, 240);
                drawDiamond(mat, vc, 0.36f, 255, 130, 35, 150);
            });
            poseStack.popPose();
        }
    }

    public static class ChaosOrbRenderer extends EntityRenderer<HeroAbilityEntities.ChaosOrbEntity, SimpleVfxState> {
        public ChaosOrbRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(HeroAbilityEntities.ChaosOrbEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.2, 0.0);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                drawDiamond(mat, vc, 0.28f, 255, 180, 235, 225);
            });
            poseStack.rotateDegrees(Axis.XP, 35.0f);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 16.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) ->
                VfxBurstManager.drawShockwaveRing(pose.pose(), vc, 0.65f, 0.12f, 16, 220, 45, 255, 195)
            );
            poseStack.rotateDegrees(Axis.ZP, 72.0f);
            poseStack.rotateDegrees(Axis.YP, -state.spinTicks * 20.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) ->
                VfxBurstManager.drawShockwaveRing(pose.pose(), vc, 0.52f, 0.10f, 14, 255, 45, 120, 175)
            );
            poseStack.popPose();
        }
    }

    public static class RuneRingRenderer extends EntityRenderer<HeroAbilityEntities.RuneRingEntity, SimpleVfxState> {
        public RuneRingRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(HeroAbilityEntities.RuneRingEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.18, 0.0);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 2.2f);
            collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                Matrix4f mat = pose.pose();
                // Double golden mandala circle
                VfxBurstManager.drawShockwaveRing(mat, vc, 4.0f, 0.22f, 28, 255, 210, 77, 190);
                VfxBurstManager.drawShockwaveRing(mat, vc, 3.1f, 0.14f, 24, 255, 240, 170, 150);
                // Inscribed rotating hexagram (2 overlapping triangles)
                drawStarTriangle(mat, vc, 3.6f, 0.0f, 255, 215, 90, 170);
                drawStarTriangle(mat, vc, 3.6f, (float) (Math.PI / 3.0), 255, 180, 50, 155);
            });
            poseStack.popPose();
        }
    }

    public static class OrbitalBeamRenderer extends EntityRenderer<HeroAbilityEntities.OrbitalBeamEntity, SimpleVfxState> {
        public OrbitalBeamRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public SimpleVfxState createRenderState() {
            return new SimpleVfxState();
        }

        @Override
        public void extractRenderState(HeroAbilityEntities.OrbitalBeamEntity entity, SimpleVfxState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.spinTicks = entity.tickCount + partialTick;
            state.flag = entity.isClientStruck();
            state.param = entity.getClientWindupTicks();
        }

        @Override
        public void submit(SimpleVfxState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.12, 0.0);
            if (!state.flag) {
                // Telegraph: outer target boundary + shrinking reticle + vertical sightline
                float shrink = 3.8f * Math.max(0.18f, state.param / 28.0f);
                poseStack.rotateDegrees(Axis.YP, state.spinTicks * 5.0f);
                collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                    Matrix4f mat = pose.pose();
                    VfxBurstManager.drawShockwaveRing(mat, vc, 3.9f, 0.20f, 24, 56, 232, 255, 180);
                    VfxBurstManager.drawShockwaveRing(mat, vc, shrink, 0.26f, 24, 255, 255, 255, 220);
                    VfxBurstManager.drawVolumetricPillar(mat, vc, 0.22f, 48.0f, 56, 232, 255, 95);
                });
            } else {
                // Detonation: blazing multi-shell orbital laser column!
                collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
                    Matrix4f mat = pose.pose();
                    VfxBurstManager.drawVolumetricPillar(mat, vc, 2.5f, 68.0f, 56, 232, 255, 225);
                    VfxBurstManager.drawShockwaveRing(mat, vc, 4.6f, 0.7f, 28, 220, 252, 255, 230);
                });
            }
            poseStack.popPose();
        }
    }

    private static void drawDiamond(Matrix4f mat, VertexConsumer vc, float r, int cr, int cg, int cb, int ca) {
        // Simple 8-face octahedron rendered as 4-vertex double-sided quads
        VfxBurstManager.quad(vc, mat, 0, r, 0, r, 0, 0, 0, -r, 0, -r, 0, 0, cr, cg, cb, ca);
        VfxBurstManager.quad(vc, mat, 0, r, 0, 0, 0, r, 0, -r, 0, 0, 0, -r, cr, cg, cb, ca);
        VfxBurstManager.quad(vc, mat, r, 0, 0, 0, 0, r, -r, 0, 0, 0, 0, -r, cr, cg, cb, ca);
    }

    private static void drawStarTriangle(Matrix4f mat, VertexConsumer vc, float radius, float offset, int r, int g, int b, int a) {
        for (int i = 0; i < 3; i++) {
            double a0 = offset + (Math.PI * 2.0 * i) / 3.0;
            double a1 = offset + (Math.PI * 2.0 * (i + 1)) / 3.0;
            float x0 = (float) Math.cos(a0) * radius, z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, z1 = (float) Math.sin(a1) * radius;
            float nx = -(z1 - z0), nz = (x1 - x0);
            float len = Math.max(0.001f, (float) Math.sqrt(nx * nx + nz * nz));
            nx = (nx / len) * 0.11f;
            nz = (nz / len) * 0.11f;
            VfxBurstManager.quad(vc, mat,
                x0 - nx, 0.04f, z0 - nz,
                x0 + nx, 0.04f, z0 + nz,
                x1 + nx, 0.04f, z1 + nz,
                x1 - nx, 0.04f, z1 - nz,
                r, g, b, a);
        }
    }
}
