package com.incursion.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Pure vanilla Minecraft Java humanoid model (ZERO GeckoLib dependency).
 * Supports both modern 64x64 layered skins (hat, jacket, sleeves, pants) and classic 64x32 Herobrine skin,
 * with crisp procedural animations for idle, walk, attack, fly, levitate, stagger-kneel, and downed poses.
 */
public class IncursionHumanoidModel extends HumanoidModel<IncursionHumanoidRenderState> {
    public IncursionHumanoidModel(ModelPart root) {
        super(root);
    }

    public static ModelPart bakeLayered64x64(boolean slim) {
        return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot();
    }

    public static ModelPart bakeClassic64x32() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0f), 64, 32).bakeRoot();
    }

    @Override
    public void setupAnim(IncursionHumanoidRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;

        if (state.isDowned) {
            this.body.xRot = 0.0f;
            this.rightArm.xRot = -0.35f;
            this.rightArm.zRot = 0.45f;
            this.leftArm.xRot = -0.35f;
            this.leftArm.zRot = -0.45f;
            this.rightLeg.xRot = 0.1f;
            this.leftLeg.xRot = -0.1f;
            CinematicPoseManager.applyToModel(this, state.entityId, t);
            return;
        }
        if (state.isKneeling) {
            this.body.xRot = 0.32f;
            this.head.xRot += 0.25f;
            this.rightArm.xRot = -0.55f;
            this.leftArm.xRot = -0.25f;
            this.rightLeg.xRot = -1.15f;
            this.leftLeg.xRot = 0.65f;
            CinematicPoseManager.applyToModel(this, state.entityId, t);
            return;
        }
        if (state.isLevitating) {
            this.rightArm.xRot = -2.35f + Mth.sin(t * 0.35f) * 0.12f;
            this.rightArm.zRot = 0.42f;
            this.leftArm.xRot = -2.35f + Mth.cos(t * 0.35f) * 0.12f;
            this.leftArm.zRot = -0.42f;
            this.rightLeg.xRot = 0.28f + Mth.sin(t * 0.25f) * 0.08f;
            this.leftLeg.xRot = 0.12f - Mth.sin(t * 0.25f) * 0.08f;
            CinematicPoseManager.applyToModel(this, state.entityId, t);
            return;
        }
        if (state.isFlying) {
            this.rightArm.xRot = 0.35f;
            this.rightArm.zRot = 0.30f;
            this.leftArm.xRot = 0.35f;
            this.leftArm.zRot = -0.30f;
            this.rightLeg.xRot = 0.22f;
            this.leftLeg.xRot = 0.16f;
            CinematicPoseManager.applyToModel(this, state.entityId, t);
            return;
        }
        if (state.isAttacking) {
            float swing = Mth.sin((t % 10.0f) * 0.314f);
            this.rightArm.xRot = -1.7f * swing;
            this.rightArm.yRot = -0.25f;
            this.body.yRot = -0.22f * swing;
        }
        // Keyframe cutscene animation override (1-hand block, snap-turn slash, etc.)
        CinematicPoseManager.applyToModel(this, state.entityId, t);
    }
}
