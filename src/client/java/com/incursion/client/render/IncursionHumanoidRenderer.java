package com.incursion.client.render;

import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroCombatState;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

public class IncursionHumanoidRenderer<T extends Mob> extends HumanoidMobRenderer<T, IncursionHumanoidRenderState, IncursionHumanoidModel> {
    private final Identifier texture;
    private final float renderScale;

    public enum ModelVariant {
        CLASSIC_64x64,
        SLIM_64x64,
        CLASSIC_64x32
    }

    public IncursionHumanoidRenderer(EntityRendererProvider.Context context, String textureName, ModelVariant variant, float scale) {
        super(
            context,
            new IncursionHumanoidModel(switch (variant) {
                case CLASSIC_64x32 -> IncursionHumanoidModel.bakeClassic64x32();
                case SLIM_64x64 -> IncursionHumanoidModel.bakeLayered64x64(true);
                case CLASSIC_64x64 -> IncursionHumanoidModel.bakeLayered64x64(false);
            }),
            0.5f
        );
        this.texture = Identifier.fromNamespaceAndPath("incursion", "textures/entity/" + textureName + ".png");
        this.renderScale = scale;
    }

    @Override
    public IncursionHumanoidRenderState createRenderState() {
        return new IncursionHumanoidRenderState();
    }

    @Override
    public Identifier getTextureLocation(IncursionHumanoidRenderState state) {
        return texture;
    }

    @Override
    public void extractRenderState(T entity, IncursionHumanoidRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.entityId = entity.getId();
        state.isLevitating = false;
        state.isFlying = false;
        state.isKneeling = false;
        state.isDowned = false;
        state.isAttacking = false;
        if (entity instanceof AbstractHeroEntity hero) {
            HeroCombatState cs = hero.getCombatState();
            state.isKneeling = cs == HeroCombatState.STAGGERED;
            state.isDowned = cs == HeroCombatState.DOWNED;
            state.isFlying = hero.isFlyingHero() && !hero.onGround();
            state.isAttacking = hero.isAttackAnimating();
        } else if (entity instanceof AbstractHerobrineEntity hb) {
            state.isLevitating = hb.isLevitating();
            state.isAttacking = hb.isAttackAnimating();
        }
    }

    @Override
    protected void scale(IncursionHumanoidRenderState state, PoseStack poseStack) {
        if (renderScale != 1.0f) {
            poseStack.scale(renderScale, renderScale, renderScale);
        }
        if (state.isKneeling) {
            poseStack.translate(0.0f, 0.34f, 0.0f);
        } else if (state.isLevitating) {
            float bob = Mth.sin(state.ageInTicks * 0.14f) * 0.12f;
            poseStack.translate(0.0f, -0.45f + bob, 0.0f);
        }
    }

    @Override
    protected void setupRotations(IncursionHumanoidRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.isDowned) {
            poseStack.translate(0.0f, 0.18f, 0.0f);
            poseStack.rotateDegrees(Axis.XP, -85.0f);
        } else if (state.isFlying) {
            poseStack.rotateDegrees(Axis.XP, 14.0f);
        }
    }
}
