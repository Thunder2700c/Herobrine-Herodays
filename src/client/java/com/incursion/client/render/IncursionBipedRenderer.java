package com.incursion.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

public class IncursionBipedRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T, LivingEntityRenderState> {
    public IncursionBipedRenderer(EntityRendererProvider.Context context, String textureName, boolean heavy, float scale) {
        super(context, new IncursionBipedModel<>(textureName, heavy));
        if (scale != 1.0f) {
            this.withScale(scale);
        }
    }
}
