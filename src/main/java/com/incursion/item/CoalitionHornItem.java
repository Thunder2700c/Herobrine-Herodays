package com.incursion.item;

import com.incursion.combat.MegawarWaveDirector;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class CoalitionHornItem extends Item {
    public CoalitionHornItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        IncursionWorldState ws = IncursionWorldState.get(sl.getServer().overworld());
        if (ws.getPhase() != IncursionPhase.MEGAWAR) {
            sp.sendSystemMessage(Component.literal("§7The Coalition Horn resonates only during the Endgame Megawar."));
            return InteractionResult.SUCCESS;
        }
        if (ws.getTeamUpCharge() < 100) {
            sp.sendSystemMessage(Component.literal("§eCoalition Team-Up Charge: §f" + ws.getTeamUpCharge() + "% §7(need 100%)"));
            return InteractionResult.SUCCESS;
        }
        boolean ok = MegawarWaveDirector.triggerCombinedUltimate(sl, sp);
        if (ok) {
            sp.getCooldowns().addCooldown(sp.getItemInHand(hand), 100);
        }
        return InteractionResult.SUCCESS;
    }
}
