package com.incursion.entity.ai;

import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroStance;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HeroGoals {
    private HeroGoals() {
    }

    public static final class ArenaLeashGoal extends Goal {
        private final AbstractHeroEntity hero;

        public ArenaLeashGoal(AbstractHeroEntity hero) {
            this.hero = hero;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!hero.canFight() || !(hero.level() instanceof ServerLevel sl)) {
                return false;
            }
            if (!sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
                return false;
            }
            return hero.position().distanceToSqr(ConvergenceDimensionManager.ARENA_CENTER_VEC) > 48.0 * 48.0;
        }

        @Override
        public void start() {
            Vec3 c = ConvergenceDimensionManager.ARENA_CENTER_VEC;
            hero.getNavigation().moveTo(c.x, c.y, c.z, 1.35);
        }
    }

    public static final class HeroTargetGoal extends Goal {
        private final AbstractHeroEntity hero;
        private int scanCooldown = 0;

        public HeroTargetGoal(AbstractHeroEntity hero) {
            this.hero = hero;
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!hero.canFight()) {
                return false;
            }
            LivingEntity current = hero.getTarget();
            if (current != null && current.isAlive() && hero.isHostileTo(current)) {
                return false;
            }
            return --scanCooldown <= 0;
        }

        @Override
        public void start() {
            scanCooldown = 12;
            AABB box = hero.getBoundingBox().inflate(44.0);
            List<LivingEntity> candidates = hero.level().getEntitiesOfClass(
                LivingEntity.class,
                box,
                e -> hero.isHostileTo(e) && (e instanceof AbstractHerobrineEntity || e instanceof AbstractHeroEntity || e instanceof Player)
            );
            candidates.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(hero)))
                .ifPresent(hero::setTarget);
        }
    }

    public static final class HeroCombatGoal extends Goal {
        private final AbstractHeroEntity hero;
        private int meleeCooldown = 0;

        public HeroCombatGoal(AbstractHeroEntity hero) {
            this.hero = hero;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = hero.getTarget();
            return hero.canFight() && target != null && target.isAlive() && hero.isHostileTo(target);
        }

        @Override
        public void tick() {
            LivingEntity target = hero.getTarget();
            if (target == null || !target.isAlive() || !hero.isHostileTo(target)) {
                hero.setTarget(null);
                return;
            }
            hero.getLookControl().setLookAt(target, 30.0f, 30.0f);
            double distSq = hero.distanceToSqr(target);
            double desired = hero.preferredCombatRange();
            if (distSq > (desired + 1.5) * (desired + 1.5)) {
                hero.getNavigation().moveTo(target, 1.25);
            } else if (desired > 6.0 && distSq < (desired - 3.5) * (desired - 3.5)) {
                Vec3 away = hero.position().subtract(target.position()).normalize().scale(desired);
                hero.getNavigation().moveTo(target.getX() + away.x, hero.getY(), target.getZ() + away.z, 1.05);
            } else {
                hero.getNavigation().stop();
            }

            if (meleeCooldown > 0) {
                meleeCooldown--;
            } else if (distSq <= 9.0 && hero.level() instanceof ServerLevel sl) {
                double dmg = hero.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                target.hurtServer(sl, hero.damageSources().mobAttack(hero), (float) dmg);
                meleeCooldown = 16;
            }
        }
    }

    public static final class HeroFollowGoal extends Goal {
        private final AbstractHeroEntity hero;

        public HeroFollowGoal(AbstractHeroEntity hero) {
            this.hero = hero;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!hero.canFight() || !hero.getFaction().isAlliedWithPlayer() || hero.isSparringMode()) {
                return false;
            }
            if (hero.getStance() != HeroStance.FOLLOW) {
                return false;
            }
            if (hero.getTarget() != null && hero.getTarget().isAlive()) {
                return false;
            }
            Player nearest = hero.level().getNearestPlayer(hero, 48.0);
            return nearest != null && hero.distanceToSqr(nearest) > 7.5 * 7.5;
        }

        @Override
        public void tick() {
            Player nearest = hero.level().getNearestPlayer(hero, 48.0);
            if (nearest != null) {
                hero.getNavigation().moveTo(nearest, 1.2);
                if (hero.distanceToSqr(nearest) > 36.0 * 36.0 && hero.level() instanceof ServerLevel sl) {
                    hero.safeTeleportTo(sl, nearest.getX() + 2.0, nearest.getY(), nearest.getZ() + 2.0);
                }
            }
        }
    }
}
