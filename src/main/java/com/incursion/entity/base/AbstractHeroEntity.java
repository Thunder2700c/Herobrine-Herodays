package com.incursion.entity.base;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.incursion.config.IncursionConfig;
import com.incursion.dimension.ConvergenceDimensionManager;
import com.incursion.entity.ai.HeroGoals;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public abstract class AbstractHeroEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_FACTION =
        SynchedEntityData.defineId(AbstractHeroEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COMBAT_STATE =
        SynchedEntityData.defineId(AbstractHeroEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STANCE =
        SynchedEntityData.defineId(AbstractHeroEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DOWNED_TICKS =
        SynchedEntityData.defineId(AbstractHeroEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ANIM_FLY = RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation ANIM_KNEEL = RawAnimation.begin().thenLoop("kneel");
    private static final RawAnimation ANIM_DOWNED = RawAnimation.begin().thenLoop("downed");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int abilityCooldown = 40;
    private int attackAnimTicks = 0;
    private boolean sparringMode = false;
    private boolean recruitedAlly = false;

    protected AbstractHeroEntity(EntityType<? extends AbstractHeroEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.entityData.set(DATA_FACTION, defaultFaction().id());
    }

    public static AttributeSupplier.Builder createHeroAttributes(double maxHealth, double speed, double attackDamage, double armor) {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, maxHealth)
            .add(Attributes.MOVEMENT_SPEED, speed)
            .add(Attributes.ATTACK_DAMAGE, attackDamage)
            .add(Attributes.ARMOR, armor)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** 0..3 for Earth-Prime, 4..7 for Earth-B */
    public abstract int getHeroIndex();

    public abstract String getHeroDisplayName();

    public abstract HeroFaction defaultFaction();

    public boolean isEarthB() {
        return getHeroIndex() >= 4;
    }

    public boolean isFlyingHero() {
        return false;
    }

    public double preferredCombatRange() {
        return 3.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FACTION, HeroFaction.EARTH_PRIME.id());
        builder.define(DATA_COMBAT_STATE, HeroCombatState.ACTIVE.id());
        builder.define(DATA_STANCE, HeroStance.FOLLOW.id());
        builder.define(DATA_DOWNED_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HeroGoals.ArenaLeashGoal(this));
        this.goalSelector.addGoal(2, new HeroGoals.HeroCombatGoal(this));
        this.goalSelector.addGoal(4, new HeroGoals.HeroFollowGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HeroGoals.HeroTargetGoal(this));
    }

    public HeroFaction getFaction() {
        return HeroFaction.byId(this.entityData.get(DATA_FACTION));
    }

    public void setFaction(HeroFaction faction) {
        this.entityData.set(DATA_FACTION, faction.id());
        if (faction == HeroFaction.COALITION_ALLY) {
            this.setTarget(null);
        }
    }

    public HeroCombatState getCombatState() {
        return HeroCombatState.byId(this.entityData.get(DATA_COMBAT_STATE));
    }

    public void setCombatState(HeroCombatState state) {
        this.entityData.set(DATA_COMBAT_STATE, state.id());
        if (state != HeroCombatState.ACTIVE) {
            this.setTarget(null);
            this.getNavigation().stop();
        }
    }

    public HeroStance getStance() {
        return HeroStance.byId(this.entityData.get(DATA_STANCE));
    }

    public void setStance(HeroStance stance) {
        this.entityData.set(DATA_STANCE, stance.id());
    }

    public boolean isSparringMode() {
        return sparringMode;
    }

    public void setSparringMode(boolean sparringMode) {
        this.sparringMode = sparringMode;
    }

    public boolean isRecruitedAlly() {
        return recruitedAlly;
    }

    public void setRecruitedAlly(boolean recruitedAlly) {
        this.recruitedAlly = recruitedAlly;
    }

    public boolean canFight() {
        return this.isAlive() && this.getCombatState() == HeroCombatState.ACTIVE;
    }

    public boolean isHostileTo(LivingEntity other) {
        if (other == null || other == this || !other.isAlive()) {
            return false;
        }
        if (sparringMode) {
            return other instanceof Player player && !player.isCreative() && !player.isSpectator();
        }
        HeroFaction myFaction = getFaction();
        if (other instanceof AbstractHeroEntity otherHero) {
            if (otherHero.getCombatState() != HeroCombatState.ACTIVE) {
                return false;
            }
            HeroFaction theirFaction = otherHero.getFaction();
            if (myFaction == HeroFaction.COALITION_ALLY || theirFaction == HeroFaction.COALITION_ALLY) {
                return false;
            }
            return myFaction != theirFaction;
        }
        if (other instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
            return myFaction == HeroFaction.EARTH_B_RIVAL;
        }
        if (other instanceof AbstractHerobrineEntity) {
            return myFaction.isAlliedWithPlayer();
        }
        return false;
    }

    public boolean isFriendlyTo(Entity other) {
        if (other == null) {
            return false;
        }
        if (sparringMode && other instanceof Player) {
            return false;
        }
        if (other == this) {
            return true;
        }
        HeroFaction myFaction = getFaction();
        if (other instanceof Player) {
            return myFaction.isAlliedWithPlayer();
        }
        if (other instanceof AbstractHeroEntity otherHero) {
            if (myFaction == HeroFaction.COALITION_ALLY || otherHero.getFaction() == HeroFaction.COALITION_ALLY) {
                return true;
            }
            return myFaction == otherHero.getFaction();
        }
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.getCombatState() != HeroCombatState.ACTIVE) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && isFriendlyTo(attacker)) {
            return false;
        }
        // Earth-B non-lethal truce stagger at <= 10% HP in Act III
        float projected = this.getHealth() - amount;
        if (getFaction() == HeroFaction.EARTH_B_RIVAL && projected <= this.getMaxHealth() * 0.10f) {
            enterStaggeredState(level);
            return false;
        }
        // Allied heroes never permanently die — enter DOWNED state with revive timer
        if (getFaction().isAlliedWithPlayer() && projected <= 0.0f) {
            enterDownedState(level);
            return false;
        }
        // Sparring mode never dies either
        if (sparringMode && projected <= 2.0f) {
            this.setHealth(this.getMaxHealth());
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    public void enterStaggeredState(ServerLevel level) {
        setCombatState(HeroCombatState.STAGGERED);
        this.setHealth(Math.max(2.0f, this.getMaxHealth() * 0.10f));
        this.setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 20, 0.5, 0.5, 0.5, 0.06);
        level.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0f, 0.8f);
    }

    public void enterDownedState(ServerLevel level) {
        setCombatState(HeroCombatState.DOWNED);
        this.entityData.set(DATA_DOWNED_TICKS, 400); // 20 seconds auto-recovery
        this.setHealth(1.0f);
        this.setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1.0, getZ(), 18, 0.4, 0.5, 0.4, 0.08);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(Component.literal("§e" + getHeroDisplayName() + " §7is DOWNED! Right-click to revive."));
        }
    }

    public void reviveHero(ServerLevel level) {
        setCombatState(HeroCombatState.ACTIVE);
        this.entityData.set(DATA_DOWNED_TICKS, 0);
        this.setHealth(this.getMaxHealth());
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.1, getZ(), 20, 0.5, 0.6, 0.5, 0.08);
        level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.3f);
    }

    public void rallyToCoalition(ServerLevel level) {
        setFaction(HeroFaction.COALITION_ALLY);
        setCombatState(HeroCombatState.ACTIVE);
        this.entityData.set(DATA_DOWNED_TICKS, 0);
        this.setHealth(this.getMaxHealth());
        this.sparringMode = false;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.2, getZ(), 24, 0.5, 0.8, 0.5, 0.12);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide() && hand == InteractionHand.MAIN_HAND && this.level() instanceof ServerLevel serverLevel) {
            if (this.getCombatState() == HeroCombatState.DOWNED && getFaction().isAlliedWithPlayer()) {
                reviveHero(serverLevel);
                player.sendSystemMessage(Component.literal("§aRevived " + getHeroDisplayName() + "!"));
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        super.tick();
        if (attackAnimTicks > 0) {
            attackAnimTicks--;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            if (getCombatState() == HeroCombatState.DOWNED) {
                int left = this.entityData.get(DATA_DOWNED_TICKS) - 1;
                if (this.tickCount % 10 == 0) {
                    serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.8, getZ(), 3, 0.1, 1.2, 0.1, 0.02);
                }
                if (left <= 0) {
                    reviveHero(serverLevel);
                } else {
                    this.entityData.set(DATA_DOWNED_TICKS, left);
                }
                return;
            }
            if (getCombatState() == HeroCombatState.STAGGERED) {
                if (this.tickCount % 12 == 0) {
                    serverLevel.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 0.9, getZ(), 4, 0.35, 0.35, 0.35, 0.05);
                }
                return;
            }
            // Flying hover support for Apex MK
            if (isFlyingHero() && getTarget() != null && getTarget().isAlive()) {
                double targetY = getTarget().getY() + 4.5;
                double dy = targetY - getY();
                Vec3 vel = this.getDeltaMovement();
                this.setDeltaMovement(vel.x, Math.max(-0.25, Math.min(0.28, dy * 0.12)), vel.z);
                this.fallDistance = 0;
            }
            // Arena leash enforcement
            if (serverLevel.dimension().equals(ConvergenceDimensionManager.CONVERGENCE_KEY)) {
                double radius = IncursionConfig.get().arena_leash_radius;
                Vec3 center = ConvergenceDimensionManager.ARENA_CENTER_VEC;
                if (this.position().distanceToSqr(center) > radius * radius) {
                    this.teleportTo(center.x + (random.nextDouble() - 0.5) * 8.0, center.y + 1.0, center.z + (random.nextDouble() - 0.5) * 8.0);
                    serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.0, getZ(), 16, 0.4, 0.6, 0.4, 0.1);
                }
            }
            if (abilityCooldown > 0) {
                abilityCooldown--;
            } else {
                LivingEntity target = getTarget();
                if (target != null && target.isAlive() && isHostileTo(target)) {
                    abilityCooldown = performSignatureAbility(serverLevel, target);
                    attackAnimTicks = 8;
                } else {
                    abilityCooldown = 20;
                }
            }
        }
    }

    protected void triggerAttackAnim() {
        this.attackAnimTicks = 8;
    }

    protected void dealHeroDamage(ServerLevel level, LivingEntity target, float amount) {
        if (!isHostileTo(target)) {
            return;
        }
        int cmdLv = com.incursion.state.IncursionWorldState.get(level.getServer().overworld()).getCommandLevel();
        float scaled = getFaction().isAlliedWithPlayer() ? amount * (1.0f + cmdLv * 0.15f) : amount;
        target.hurtServer(level, this.damageSources().mobAttack(this), scaled);
    }

    /** Executes this hero's signature skill; returns cooldown ticks until next cast. */
    protected abstract int performSignatureAbility(ServerLevel level, LivingEntity target);

    public void performCombinedUltimateBurst(ServerLevel level, LivingEntity boss) {
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.4, getZ(), 18, 0.4, 0.4, 0.4, 0.15);
        Vec3 dir = boss.position().add(0, 1.2, 0).subtract(position().add(0, 1.2, 0));
        int steps = Math.min(20, Math.max(6, (int) dir.length()));
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                getX() + dir.x * t, getY() + 1.2 + dir.y * t, getZ() + dir.z * t,
                2, 0.08, 0.08, 0.08, 0.02);
        }
        attackAnimTicks = 12;
    }

    public void safeTeleportTo(ServerLevel level, double x, double y, double z) {
        this.teleportTo(level, x, y, z, Set.of(), this.getYRot(), this.getXRot(), false);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("IncursionFaction", getFaction().id());
        output.putInt("IncursionState", getCombatState().id());
        output.putInt("IncursionStance", getStance().id());
        output.putBoolean("IncursionSparring", sparringMode);
        output.putBoolean("IncursionRecruited", recruitedAlly);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setFaction(HeroFaction.byId(input.getIntOr("IncursionFaction", defaultFaction().id())));
        setCombatState(HeroCombatState.byId(input.getIntOr("IncursionState", HeroCombatState.ACTIVE.id())));
        setStance(HeroStance.byId(input.getIntOr("IncursionStance", HeroStance.FOLLOW.id())));
        this.sparringMode = input.getBooleanOr("IncursionSparring", false);
        this.recruitedAlly = input.getBooleanOr("IncursionRecruited", false);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("main", 4, test -> {
            HeroCombatState state = getCombatState();
            if (state == HeroCombatState.DOWNED) {
                return test.setAndContinue(ANIM_DOWNED);
            }
            if (state == HeroCombatState.STAGGERED) {
                return test.setAndContinue(ANIM_KNEEL);
            }
            if (attackAnimTicks > 0) {
                return test.setAndContinue(ANIM_ATTACK);
            }
            if (isFlyingHero() && !onGround()) {
                return test.setAndContinue(ANIM_FLY);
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
