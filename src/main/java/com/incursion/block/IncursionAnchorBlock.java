package com.incursion.block;

import com.incursion.combat.ClashDirector;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.registry.ModRegistry;
import com.incursion.state.IncursionPhase;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class IncursionAnchorBlock extends Block {
    public IncursionAnchorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        return handleInteract(sl, pos, sp, ItemStack.EMPTY);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        return handleInteract(sl, pos, sp, stack);
    }

    private InteractionResult handleInteract(ServerLevel sl, BlockPos pos, ServerPlayer sp, ItemStack held) {
        MinecraftServer server = sl.getServer();
        IncursionWorldState ws = IncursionWorldState.get(server.overworld());

        // Inside Convergence Dimension: return portal to Overworld
        if (sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
            if (ws.getPhase() == IncursionPhase.VICTORY || ws.isPausedStandby()) {
                BlockPos ret = ws.isAnchorPlaced() ? ws.getAnchorPos().offset(0, 1, 2) : server.overworld().getRespawnData().pos();
                sp.teleportTo(server.overworld(), ret.getX() + 0.5, ret.getY() + 0.5, ret.getZ() + 0.5, Set.of(), sp.getYRot(), sp.getXRot(), false);
                sp.sendSystemMessage(Component.literal("§bReturned to the Overworld."));
            } else {
                sp.sendSystemMessage(Component.literal("§cThe Rift Anchor is locked until the battle concludes!"));
            }
            return InteractionResult.SUCCESS;
        }

        // Overworld Anchor logic
        if (ws.getPhase() == IncursionPhase.VICTORY) {
            sp.sendSystemMessage(Component.literal("§aThe Convergence Rift is sealed. Use /incursion reset to replay."));
            return InteractionResult.SUCCESS;
        }
        if (ws.getPhase() == IncursionPhase.CLASH || ws.getPhase() == IncursionPhase.MEGAWAR) {
            ServerLevel conv = ConvergenceDimensionManager.getOrOpen(server);
            ws.setPausedStandby(false);
            ConvergenceDimensionManager.teleportPlayerToArena(sp, conv, -18.0, 0.0);
            sp.sendSystemMessage(Component.literal("§dEntering the Convergence Rift!"));
            return InteractionResult.SUCCESS;
        }
        if (!ws.allPrimeRecruited()) {
            sl.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.02);
            sl.playSound(null, pos, SoundEvents.SHIELD_BLOCK.value(), SoundSource.BLOCKS, 1.0f, 0.6f);
            sp.knockback(0.9, pos.getX() + 0.5 - sp.getX(), pos.getZ() + 0.5 - sp.getZ(), sl.damageSources().magic(), 0.0f);
            sp.sendSystemMessage(Component.literal("§cRecruit Earth-Prime Strike Team (" + ws.getRecruitedCount() + "/4)"));
            return InteractionResult.SUCCESS;
        }
        if (!held.is(ModRegistry.REALITY_STABILIZER) && !sp.getInventory().contains(new ItemStack(ModRegistry.REALITY_STABILIZER))) {
            sp.sendSystemMessage(Component.literal("§eYou need the §bReality Stabilizer Core §eto open the Convergence Rift!"));
            return InteractionResult.SUCCESS;
        }
        ClashDirector.beginClash(server, sp);
        return InteractionResult.SUCCESS;
    }
}
