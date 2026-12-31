package com.incursion.entity.herobrine;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.base.AbstractHeroEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public abstract class AbstractHerobrineEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Boolean> DATA_LEVITATING =
        SynchedEntityData.defineId(AbstractHerobrineEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED =
        SynchedEntityData.defineId(AbstractHerobrineEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_LEVITATE = RawAnimation.begin().thenLoop("levitate");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int skillCooldown = 60;
    private int attackAnimTicks = 0;

    protected AbstractHerobrineEntity(EntityType<? extends AbstractHerobrineEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createHerobrineAttributes(double hp, double speed, double damage, double armor) {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, hp)
            .add(Attributes.MOVEMENT_SPEED, speed)
            .add(Attributes.ATTACK_DAMAGE, damage)
            .add(Attributes.ARMOR, armor)
            .add(Attributes.FOLLOW_RANGE, 56.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEVITATING, false);
        builder.define(DATA_SHIELDED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
            this, AbstractHeroEntity.class, 10, true, false,
            (entity, level) -> entity instanceof AbstractHeroEntity h && h.canFight() && h.getFaction().isAlliedWithPlayer()
        ));
    }

    public boolean isLevitating() {
        return this.entityData.get(DATA_LEVITATING);
    }

    public void setLevitating(boolean value) {
        this.entityData.set(DATA_LEVITATING, value);
    }

    public boolean isRiftShielded() {
        return this.entityData.get(DATA_SHIELDED);
    }

    public void setRiftShielded(boolean value) {
        this.entityData.set(DATA_SHIELDED, value);
    }

    protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
        return 100;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (attackAnimTicks > 0) {
            attackAnimTicks--;
        }
        if (this.level() instanceof ServerLevel sl) {
            if (sl.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
                Vec3 c = ConvergenceDimensionManager.ARENA_CENTER_VEC;
                if (this.position().distanceToSqr(c) > 64.0 * 64.0) {
                    this.teleportTo(c.x + (random.nextDouble() - 0.5) * 14.0, c.y + 1.0, c.z + (random.nextDouble() - 0.5) * 14.0);
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.0, getZ(), 14, 0.4, 0.6, 0.4, 0.08);
                }
            }
            if (isRiftShielded() && this.tickCount % 6 == 0) {
                sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.2, getZ(), 6, 0.7, 0.8, 0.7, 0.04);
            }
            if (!isLevitating()) {
                if (skillCooldown > 0) {
                    skillCooldown--;
                } else {
                    LivingEntity target = getTarget();
                    if (target != null && target.isAlive()) {
                        skillCooldown = performSpecialSkill(sl, target);
                        attackAnimTicks = 10;
                    } else {
                        skillCooldown = 25;
                    }
                }
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("main", 4, test -> {
            if (isLevitating()) {
                return test.setAndContinue(ANIM_LEVITATE);
            }
            if (attackAnimTicks > 0) {
                return test.setAndContinue(ANIM_ATTACK);
            }
            if (test.isMoving()) {
                return test.setAndContinue(ANIM_WALK);
            }
            return test.setAndContinue(ANIM_IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
