package com.incursion.item;

import com.incursion.config.IncursionConfig;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.List;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class DistressBeaconItem extends Item {
    public DistressBeaconItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        IncursionWorldState ws = IncursionWorldState.get(sl.getServer().overworld());
        if (ws.getPhase() == IncursionPhase.DORMANT) {
            sp.sendSystemMessage(Component.literal("§7No active Incursion distress signals detected."));
            return InteractionResult.SUCCESS;
        }
        BlockPos target = findNearestUnrecruitedSite(ws, sp.blockPosition());
        String label;
        if (target != null) {
            label = "§eNearest Signal Site (" + ws.getRecruitedCount() + "/4)";
        } else if (ws.isAnchorPlaced()) {
            target = ws.getAnchorPos();
            label = "§dIncursion Rift Anchor";
        } else {
            sp.sendSystemMessage(Component.literal("§aAll Earth-Prime heroes recruited!"));
            return InteractionResult.SUCCESS;
        }
        // Particle ribbon pointing toward target
        Vec3 from = sp.position().add(0, 1.4, 0);
        Vec3 to = Vec3.atCenterOf(target).add(0, 1.0, 0);
        Vec3 dir = to.subtract(from);
        double dist = dir.length();
        Vec3 step = dist > 0.1 ? dir.normalize() : new Vec3(0, 0, 1);
        for (int i = 1; i <= 18; i++) {
            Vec3 p = from.add(step.scale(i * 1.1));
            sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 2, 0.06, 0.06, 0.06, 0.01);
        }
        sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.6f);
        sp.sendSystemMessage(Component.literal(label + " §7→ §f[" + target.getX() + ", " + target.getY() + ", " + target.getZ() + "] §7(" + Math.round(dist) + "m)"));
        sp.getCooldowns().addCooldown(sp.getItemInHand(hand), IncursionConfig.get().distress_beacon_cooldown_ticks);
        return InteractionResult.SUCCESS;
    }

    private static BlockPos findNearestUnrecruitedSite(IncursionWorldState ws, BlockPos from) {
        List<BlockPos> sites = ws.getSignalSites();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < Math.min(4, sites.size()); i++) {
            if (!ws.isHeroRecruited(i)) {
                double d = sites.get(i).distSqr(from);
                if (d < bestDist) {
                    bestDist = d;
                    best = sites.get(i);
                }
            }
        }
        return best;
    }
}
