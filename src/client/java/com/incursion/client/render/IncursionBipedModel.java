package com.incursion.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;

public class IncursionBipedModel<T extends GeoAnimatable> extends GeoModel<T> {
    private static final Identifier ANIM_BIPED = Identifier.fromNamespaceAndPath("incursion", "entity/biped");
    private final Identifier modelId;
    private final Identifier textureId;

    public IncursionBipedModel(String textureName, boolean heavy) {
        this.modelId = Identifier.fromNamespaceAndPath("incursion", heavy ? "entity/heavy_biped" : "entity/biped");
        this.textureId = Identifier.fromNamespaceAndPath("incursion", "textures/entity/" + textureName + ".png");
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return modelId;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return textureId;
    }

    @Override
    public Identifier getAnimationResource(T animatable) {
        return ANIM_BIPED;
    }
}
