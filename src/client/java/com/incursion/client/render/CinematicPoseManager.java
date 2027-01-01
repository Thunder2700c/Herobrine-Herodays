package com.incursion.client.render;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;

/**
 * Built-in multi-bone keyframe pose animator (clean-room math inspired by open-source
 * PlayerAnimator/BetterCombat style rigs — zero external library downloads needed!).
 * Works on BOTH real Full Netherite players (PlayerModelMixin) and Herobrine/heroes.
 */
public final class CinematicPoseManager {
    public static final int POSE_NONE = 0;
    public static final int POSE_CHARGE_RUN = 1;
    public static final int POSE_BLOCK_ONE_HAND = 2;
    public static final int POSE_KNOCKBACK_SLIDE = 3;
    public static final int POSE_FLANK_DASH = 4;
    public static final int POSE_SPIN_TURN_SLASH = 5;
    public static final int POSE_AIR_BOW_JUMP = 6;
    public static final int POSE_LAND_CROUCH = 7;

    private static final class ActivePose {
        final int poseId;
        final int maxTicks;
        int remaining;

        ActivePose(int poseId, int durationTicks) {
            this.poseId = poseId;
            this.maxTicks = Math.max(1, durationTicks);
            this.remaining = this.maxTicks;
        }
    }

    private static final Map<Integer, ActivePose> POSES = new ConcurrentHashMap<>();

    private CinematicPoseManager() {
    }

    public static void setPose(int entityId, int poseId, int durationTicks) {
        if (poseId <= 0 || durationTicks <= 0) {
            POSES.remove(entityId);
        } else {
            POSES.put(entityId, new ActivePose(poseId, durationTicks));
        }
    }

    public static void clearAll() {
        POSES.clear();
    }

    public static void tick() {
        Iterator<Map.Entry<Integer, ActivePose>> it = POSES.entrySet().iterator();
        while (it.hasNext()) {
            ActivePose p = it.next().getValue();
            if (--p.remaining <= 0) {
                it.remove();
            }
        }
    }

    public static void applyToModel(HumanoidModel<?> model, int entityId, float ageInTicks) {
        ActivePose active = POSES.get(entityId);
        if (active == null) {
            return;
        }
        float elapsed = active.maxTicks - active.remaining;
        float blendIn = Math.min(1.0f, elapsed / 4.0f);
        float blendOut = Math.min(1.0f, active.remaining / 5.0f);
        float w = blendIn * blendOut;
        float pulse = Mth.sin(ageInTicks * 0.45f);

        switch (active.poseId) {
            case POSE_CHARGE_RUN -> {
                // Aggressive anime sprint with sword trailing back
                lerpBone(model.body, 0.42f, -0.18f, 0.0f, w);
                lerpBone(model.head, -0.25f, 0.12f, 0.0f, w);
                lerpBone(model.rightArm, 0.95f + pulse * 0.18f, 0.25f, 0.35f, w);
                lerpBone(model.leftArm, -0.95f - pulse * 0.18f, -0.15f, -0.22f, w);
                lerpBone(model.rightLeg, 0.72f * pulse, 0.0f, 0.0f, w);
                lerpBone(model.leftLeg, -0.72f * pulse, 0.0f, 0.0f, w);
            }
            case POSE_BLOCK_ONE_HAND -> {
                // Iconic 1-hand block pose: right arm raised straight forward, left arm relaxed behind back!
                lerpBone(model.body, -0.05f, -0.35f, 0.0f, w);
                lerpBone(model.head, 0.0f, 0.32f, 0.0f, w);
                lerpBone(model.rightArm, -1.52f, -0.12f, 0.10f, w);
                lerpBone(model.leftArm, 0.55f, 0.45f, -0.25f, w);
                lerpBone(model.rightLeg, -0.18f, 0.0f, 0.12f, w);
                lerpBone(model.leftLeg, 0.28f, 0.0f, -0.12f, w);
            }
            case POSE_KNOCKBACK_SLIDE -> {
                // Leaning hard backward bracing from impact!
                lerpBone(model.body, -0.45f, 0.15f, 0.0f, w);
                lerpBone(model.head, 0.28f, 0.0f, 0.0f, w);
                lerpBone(model.rightArm, -1.25f, -0.45f, 0.55f, w);
                lerpBone(model.leftArm, -1.25f, 0.45f, -0.55f, w);
                lerpBone(model.rightLeg, -0.55f, 0.0f, 0.10f, w);
                lerpBone(model.leftLeg, 0.45f, 0.0f, -0.10f, w);
            }
            case POSE_FLANK_DASH -> {
                // Low Genshin Traveler speed-dash leaning into the curve
                lerpBone(model.body, 0.52f, 0.25f, 0.16f, w);
                lerpBone(model.head, -0.35f, -0.22f, -0.10f, w);
                lerpBone(model.rightArm, 1.15f, 0.15f, 0.48f, w);
                lerpBone(model.leftArm, 1.05f, -0.15f, -0.48f, w);
                lerpBone(model.rightLeg, 0.55f, 0.0f, 0.08f, w);
                lerpBone(model.leftLeg, -0.68f, 0.0f, -0.08f, w);
            }
            case POSE_SPIN_TURN_SLASH -> {
                // Herobrine dramatic 180 snap-turn unleashing wide purple wave!
                float spin = (1.0f - (active.remaining / (float) active.maxTicks)) * 6.283f;
                lerpBone(model.body, 0.12f, Mth.sin(spin) * 0.65f, 0.0f, w);
                lerpBone(model.rightArm, -1.35f, 0.95f * Mth.cos(spin * 0.5f), 0.72f, w);
                lerpBone(model.leftArm, -0.95f, -0.75f, -0.65f, w);
                lerpBone(model.rightLeg, -0.25f, 0.0f, 0.20f, w);
                lerpBone(model.leftLeg, 0.25f, 0.0f, -0.20f, w);
            }
            case POSE_AIR_BOW_JUMP -> {
                // Iconic mid-air anime jump bow draw! Left arm aims bow down, right arm pulls string to cheek
                lerpBone(model.body, 0.18f, -0.52f, 0.0f, w);
                lerpBone(model.head, 0.36f, 0.52f, 0.0f, w);
                lerpBone(model.leftArm, -1.05f, 0.42f, -0.10f, w);
                lerpBone(model.rightArm, -1.18f, -0.58f, 0.28f, w);
                lerpBone(model.rightLeg, -0.65f, 0.0f, 0.12f, w);
                lerpBone(model.leftLeg, 0.42f, 0.0f, -0.12f, w);
            }
            case POSE_LAND_CROUCH -> {
                // Superhero three-point landing crouch
                lerpBone(model.body, 0.58f, 0.20f, 0.0f, w);
                lerpBone(model.head, -0.42f, -0.15f, 0.0f, w);
                lerpBone(model.rightArm, -0.35f, 0.0f, 0.28f, w);
                lerpBone(model.leftArm, 0.52f, 0.0f, -0.38f, w);
                lerpBone(model.rightLeg, -0.95f, 0.0f, 0.15f, w);
                lerpBone(model.leftLeg, 0.65f, 0.0f, -0.15f, w);
            }
        }
    }

    private static void lerpBone(net.minecraft.client.model.geom.ModelPart part, float tx, float ty, float tz, float w) {
        part.xRot = Mth.lerp(w, part.xRot, tx);
        part.yRot = Mth.lerp(w, part.yRot, ty);
        part.zRot = Mth.lerp(w, part.zRot, tz);
    }
}
