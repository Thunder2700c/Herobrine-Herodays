package com.incursion.block;

import com.incursion.combat.RecruitmentDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Interactive Act II Signal Site blocks:
 * - StasisLockBlock: shatter all 3 crystals to free Astral Warden.
 * - ArcRelayBlock: feed Redstone Dust (3 charges) to power Apex MK's relay.
 */
public final class RecruitmentBlocks {
    private RecruitmentBlocks() {
    }

    public static class StasisLockBlock extends Block {
        public StasisLockBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 16, 0.35, 0.35, 0.35, 0.1);
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.1f, 0.7f);
                RecruitmentDirector.onStasisLockBroken(sl, sp, pos);
            }
            return super.playerWillDestroy(level, pos, state, player);
        }
    }

    public static class ArcRelayBlock extends Block {
        public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 3);

        public ArcRelayBlock(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(CHARGE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(CHARGE);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.SUCCESS;
            }
            int charge = state.getValue(CHARGE);
            if (charge >= 3) {
                sp.sendSystemMessage(Component.literal("§bArc Relay is already at full power (3/3)!"));
                return InteractionResult.SUCCESS;
            }
            if (!stack.is(Items.REDSTONE)) {
                sp.sendSystemMessage(Component.literal("§eFeed §cRedstone Dust §eto charge the Arc Relay (" + charge + "/3)."));
                return InteractionResult.SUCCESS;
            }
            if (!sp.isCreative()) {
                stack.shrink(1);
            }
            int next = charge + 1;
            sl.setBlock(pos, state.setValue(CHARGE, next), Block.UPDATE_ALL);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 16, 0.3, 0.4, 0.3, 0.08);
            sl.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.9f, 0.9f + next * 0.2f);
            sp.sendSystemMessage(Component.literal("§bArc Relay Charged: §f" + next + "/3"));
            if (next >= 3) {
                RecruitmentDirector.onArcRelayCharged(sl, sp, pos);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
