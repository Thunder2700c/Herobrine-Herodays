package com.incursion.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

public class IncursionBipedRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T, LivingEntityRenderState> {
    public IncursionBipedRenderer(EntityRendererProvider.Context context, String textureName, String modelName, float scale) {
        super(context, new IncursionBipedModel<>(textureName, modelName));
        if (scale != 1.0f) {
            this.withScale(scale);
        }
    }
}
