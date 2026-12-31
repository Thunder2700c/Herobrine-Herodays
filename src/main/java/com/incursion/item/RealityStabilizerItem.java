package com.incursion.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class RealityStabilizerItem extends Item {
    public RealityStabilizerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.sendSystemMessage(Component.literal("§bUse this core on the §dIncursion Rift Anchor §bonce all 4 Earth-Prime heroes are recruited."));
        }
        return InteractionResult.SUCCESS;
    }
}
