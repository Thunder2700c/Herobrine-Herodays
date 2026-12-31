package com.incursion.item;

import com.incursion.combat.RecruitmentDirector;
import com.incursion.config.IncursionConfig;
import com.incursion.network.IncursionPackets;
import com.incursion.state.IncursionWorldState;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class TacticalRelayItem extends Item {
    public TacticalRelayItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        IncursionWorldState ws = IncursionWorldState.get(sl.getServer().overworld());
        if (sp.isShiftKeyDown()) {
            var pips = RecruitmentDirector.buildHeroPips(sl);
            ServerPlayNetworking.send(sp, new IncursionPackets.OpenSquadScreenPayload(pips));
            return InteractionResult.SUCCESS;
        }
        if (ws.getRecruitedCount() == 0) {
            sp.sendSystemMessage(Component.literal("§7No Earth-Prime heroes recruited yet."));
            return InteractionResult.SUCCESS;
        }
        int rallied = RecruitmentDirector.rallyAlliedHeroesTo(sl, sp);
        sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.25f);
        sp.sendSystemMessage(Component.literal("§bRallied §f" + rallied + " §ballied heroes to your position. §7(Shift+Right-Click for Squad Menu)"));
        sp.getCooldowns().addCooldown(sp.getItemInHand(hand), IncursionConfig.get().tactical_relay_cooldown_ticks);
        return InteractionResult.SUCCESS;
    }
}
