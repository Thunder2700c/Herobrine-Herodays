package com.incursion.item;

import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.state.IncursionWorldState;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Endgame relic gifted by Earth-B on Victory.
 * Teleports the bearer safely between the Overworld Anchor and the Battleworld arena.
 */
public class RecallEmblemItem extends Item {
    public RecallEmblemItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        MinecraftServer server = sl.getServer();
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        if (sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            BlockPos ret = ws.isAnchorPlaced() ? ws.getAnchorPos().offset(0, 1, 2) : server.overworld().getRespawnData().pos();
            sp.teleportTo(server.overworld(), ret.getX() + 0.5, ret.getY() + 0.5, ret.getZ() + 0.5, Set.of(), sp.getYRot(), sp.getXRot(), false);
            sp.sendOverlayMessage(Component.literal("§bRecalled to the Overworld."));
        } else {
            ServerLevel conv = ConvergenceDimensionManager.getOrOpen(server);
            ConvergenceDimensionManager.teleportPlayerToArena(sp, conv, -12.0, 0.0);
            sp.sendOverlayMessage(Component.literal("§dShifted into the Convergence Rift."));
        }
        ServerLevel dest = sp.level();
        dest.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0, sp.getZ(), 20, 0.5, 0.9, 0.5, 0.08);
        dest.playSound(null, sp.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.7f, 1.3f);
        sp.getCooldowns().addCooldown(sp.getItemInHand(hand), 100);
        return InteractionResult.SUCCESS;
    }
}
