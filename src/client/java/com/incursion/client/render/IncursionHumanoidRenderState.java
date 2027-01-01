package com.incursion.client.render;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public class IncursionHumanoidRenderState extends HumanoidRenderState {
    public int entityId;
    public boolean isLevitating;
    public boolean isFlying;
    public boolean isKneeling;
    public boolean isDowned;
    public boolean isAttacking;
}
