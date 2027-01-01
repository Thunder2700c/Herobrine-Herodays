package com.incursion.client.render;

import com.incursion.entity.projectile.HeroAbilityEntities;
import com.incursion.entity.projectile.RiftBoltEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;

/**
 * Pure-Fabric textured VFX entity renderers (v1.4.0):
 * every projectile / ability VFX now renders with real glow, shockwave-ring, plasma-pillar and
 * fracture sprites (assets/incursion/textures/vfx/*.png) instead of flat untextured diamonds.
 */
public final class VfxRenderers {
    private VfxRenderers() {
    }

    public static class SimpleVfxState extends EntityRenderState {
        public float spinTicks = 0f;
        public boolean flag = false;
        public float param = 0f;
    }

    /** RiftBolt: crimson-violet energy orb with pulsing halo + orbiting shock ring. */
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
            float pulse = 0.9f + 0.14f * (float) Math.sin(state.spinTicks * 0.9f);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.25, 0.0);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) -> {
                VfxBurstManager.drawGlowCross(pose, vc, 0.85f * pulse, 0f, 255, 45, 150, 215);
                VfxBurstManager.drawGlowCross(pose, vc, 0.42f * pulse, 0f, 255, 215, 245, 245);
            });
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 18.0f);
            poseStack.rotateDegrees(Axis.XP, 28.0f + 12.0f * (float) Math.sin(state.spinTicks * 0.35f));
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) -> {
                VfxBurstManager.drawRing(pose, vc, 0.58f * pulse, 1f, 255, 70, 180, 200);
                VfxBurstManager.drawRing(pose, vc, 0.38f * pulse, 1f, 255, 235, 255, 220);
            });
            poseStack.popPose();
        }
    }

    /** RicochetShield: spinning cobalt-cyan kinetic shield disc with bright golden core. */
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
            poseStack.translate(0.0, 0.18, 0.0);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) -> {
                VfxBurstManager.drawRing(pose, vc, 0.74f, 1f, 48, 160, 255, 225);
                VfxBurstManager.drawRing(pose, vc, 0.48f, 1f, 240, 250, 255, 200);
            });
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) ->
                VfxBurstManager.drawGlowCross(pose, vc, 0.42f, 0f, 255, 215, 90, 220)
            );
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 28.0f);
            poseStack.rotateDegrees(Axis.ZP, state.spinTicks * 42.0f);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_CRACK), (pose, vc) ->
                VfxBurstManager.drawCrack(pose, vc, 0.62f, 150, 220, 255, 150)
            );
            poseStack.popPose();
        }
    }

    /** HomingMissile: gold-orange plasma warhead with flaring exhaust glow. */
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
            float flicker = 0.9f + 0.16f * (float) Math.sin(state.spinTicks * 1.7f);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.16, 0.0);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) -> {
                VfxBurstManager.drawGlowCross(pose, vc, 0.72f * flicker, 0f, 255, 140, 40, 215);
                VfxBurstManager.drawGlowCross(pose, vc, 0.34f * flicker, 0f, 255, 245, 195, 245);
            });
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 22.0f);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) ->
                VfxBurstManager.drawRing(pose, vc, 0.5f * flicker, 1f, 255, 165, 55, 175)
            );
            poseStack.popPose();
        }
    }

    /** ChaosOrb: pulsing magenta core wrapped in dual tilted orbital rings. */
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
            float pulse = 0.92f + 0.12f * (float) Math.sin(state.spinTicks * 0.8f);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.25, 0.0);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) -> {
                VfxBurstManager.drawGlowCross(pose, vc, 1.05f * pulse, 0f, 205, 45, 255, 205);
                VfxBurstManager.drawGlowCross(pose, vc, 0.48f * pulse, 0f, 255, 190, 245, 245);
            });
            poseStack.rotateDegrees(Axis.XP, 35.0f);
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 16.0f);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) ->
                VfxBurstManager.drawRing(pose, vc, 0.86f * pulse, 1f, 220, 55, 255, 195)
            );
            poseStack.rotateDegrees(Axis.ZP, 72.0f);
            poseStack.rotateDegrees(Axis.YP, -state.spinTicks * 20.0f);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) ->
                VfxBurstManager.drawRing(pose, vc, 0.68f * pulse, 1f, 255, 55, 130, 175)
            );
            poseStack.popPose();
        }
    }

    /** RuneRing: rotating Astral Warden golden mandala (radius 4.0). */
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
            float pulse = 0.9f + 0.1f * (float) Math.sin(state.spinTicks * 0.25f);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.2, 0.0);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) ->
                VfxBurstManager.drawGlowCross(pose, vc, 3.2f * pulse, 0f, 255, 190, 70, 95)
            );
            poseStack.rotateDegrees(Axis.YP, state.spinTicks * 2.2f);
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) -> {
                VfxBurstManager.drawRing(pose, vc, 4.0f * pulse, 1f, 255, 210, 80, 200);
                VfxBurstManager.drawRing(pose, vc, 3.05f * pulse, 1f, 255, 240, 180, 150);
            });
            collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_CRACK), (pose, vc) ->
                VfxBurstManager.drawCrack(pose, vc, 3.8f * pulse, 255, 205, 85, 175)
            );
            poseStack.popPose();
        }
    }

    /** OrbitalBeam: shrinking cyan warning reticle -> blazing 68-block orbital laser column. */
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
            poseStack.translate(0.0, 0.14, 0.0);
            if (!state.flag) {
                // Telegraph: outer target boundary + shrinking reticle + thin vertical sightline
                float shrink = 3.9f * Math.max(0.18f, state.param / 28.0f);
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) -> {
                    VfxBurstManager.drawRing(pose, vc, 3.95f, 1f, 56, 232, 255, 190);
                    VfxBurstManager.drawRing(pose, vc, shrink, 1f, 235, 255, 255, 225);
                });
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_PILLAR), (pose, vc) ->
                    VfxBurstManager.drawPillar(pose, vc, 0.26f, 48.0f, 56, 232, 255, 110)
                );
                poseStack.rotateDegrees(Axis.YP, state.spinTicks * 5.0f);
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_CRACK), (pose, vc) ->
                    VfxBurstManager.drawCrack(pose, vc, 3.4f, 120, 240, 255, 140)
                );
            } else {
                // Detonation: blazing multi-shell orbital laser column + shock ring + bloom flash
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_PILLAR), (pose, vc) -> {
                    VfxBurstManager.drawPillar(pose, vc, 2.9f, 68.0f, 56, 220, 255, 235);
                    VfxBurstManager.drawPillar(pose, vc, 1.35f, 68.0f, 225, 250, 255, 240);
                });
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_SHOCKWAVE), (pose, vc) -> {
                    VfxBurstManager.drawRing(pose, vc, 4.9f, 1f, 200, 248, 255, 235);
                    VfxBurstManager.drawRing(pose, vc, 3.2f, 1f, 255, 255, 255, 200);
                });
                collector.submitCustomGeometry(poseStack, VfxBurstManager.vfxType(VfxBurstManager.TEX_GLOW), (pose, vc) ->
                    VfxBurstManager.drawGlowCross(pose, vc, 7.5f, 0f, 150, 240, 255, 185)
                );
            }
            poseStack.popPose();
        }
    }
}
