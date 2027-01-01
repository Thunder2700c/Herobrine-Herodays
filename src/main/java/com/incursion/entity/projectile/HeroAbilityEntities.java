package com.incursion.entity.projectile;

import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.incursion.network.IncursionPackets;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * True Java combat entities for all hero & rival signature abilities.
 * Telegraphed, dodgeable, owner-safe, zero friendly fire.
 */
public final class HeroAbilityEntities {
    private HeroAbilityEntities() {
    }

    private static boolean canHeroProjectileHit(Entity owner, Entity target) {
        if (!(target instanceof LivingEntity le) || !le.isAlive() || target == owner) {
            return false;
        }
        if (owner instanceof AbstractHeroEntity hero) {
            return hero.isHostileTo(le);
        }
        return true;
    }

    /** Vanguard: bouncing kinetic shield hitting up to 3 enemies. */
    public static class RicochetShieldEntity extends Projectile {
        private final Set<UUID> hitIds = new HashSet<>();
        private int bouncesLeft = 3;
        private float damage = 9.0f;

        public RicochetShieldEntity(EntityType<? extends RicochetShieldEntity> type, Level level) {
            super(type, level);
            this.setNoGravity(true);
        }

        public RicochetShieldEntity(EntityType<? extends RicochetShieldEntity> type, Level level, LivingEntity owner, float damage) {
            this(type, level);
            this.setOwner(owner);
            this.damage = damage;
            this.snapTo(owner.getX(), owner.getEyeY() - 0.2, owner.getZ(), owner.getYRot(), owner.getXRot());
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        public void tick() {
            super.tick();
            if (this.tickCount > 90) {
                this.discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
            }
            Vec3 m = getDeltaMovement();
            setPos(getX() + m.x, getY() + m.y, getZ() + m.z);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 2, 0.14, 0.06, 0.14, 0.02);
                sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0.08, 0.04, 0.08, 0.0);
            }
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return super.canHitEntity(entity) && !hitIds.contains(entity.getUUID()) && canHeroProjectileHit(getOwner(), entity);
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (!(level() instanceof ServerLevel sl)) {
                return;
            }
            Entity target = result.getEntity();
            hitIds.add(target.getUUID());
            Entity owner = getOwner();
            target.hurtServer(sl, damageSources().mobAttack(owner instanceof LivingEntity le ? le : null), damage);
            if (target instanceof LivingEntity le) {
                le.knockback(0.55, getX() - le.getX(), getZ() - le.getZ(), damageSources().mobAttack(owner instanceof LivingEntity o ? o : null), 0.0f);
            }
            sl.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 0.9f, 1.45f);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 12, 0.25, 0.25, 0.25, 0.1);
            bouncesLeft--;
            if (bouncesLeft <= 0) {
                discard();
                return;
            }
            // Seek next un-hit hostile for true ricochet
            List<LivingEntity> next = sl.getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(12.0),
                e -> !hitIds.contains(e.getUUID()) && canHeroProjectileHit(owner, e)
            );
            next.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).ifPresentOrElse(
                e -> {
                    Vec3 dir = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(1.2);
                    setDeltaMovement(dir);
                },
                this::discard
            );
        }

        @Override
        protected void onHitBlock(BlockHitResult result) {
            super.onHitBlock(result);
            this.discard();
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putFloat("ShieldDmg", damage);
            output.putInt("ShieldBounces", bouncesLeft);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            this.damage = input.getFloatOr("ShieldDmg", 9.0f);
            this.bouncesLeft = input.getIntOr("ShieldBounces", 3);
        }
    }

    /** Apex MK: curving homing micro-missile. */
    public static class HomingMissileEntity extends Projectile {
        private UUID targetId;
        private float damage = 7.5f;

        public HomingMissileEntity(EntityType<? extends HomingMissileEntity> type, Level level) {
            super(type, level);
            this.setNoGravity(true);
        }

        public HomingMissileEntity(EntityType<? extends HomingMissileEntity> type, Level level, LivingEntity owner, LivingEntity target, float damage) {
            this(type, level);
            this.setOwner(owner);
            this.targetId = target.getUUID();
            this.damage = damage;
            this.snapTo(owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), owner.getYRot(), owner.getXRot());
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        public void tick() {
            super.tick();
            if (tickCount > 80) {
                discard();
                return;
            }
            if (level() instanceof ServerLevel sl && targetId != null && sl.getEntity(targetId) instanceof LivingEntity target && target.isAlive()) {
                Vec3 desired = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(0.95);
                Vec3 blended = getDeltaMovement().scale(0.76).add(desired.scale(0.24));
                setDeltaMovement(blended.normalize().scale(0.92));
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                onHit(hit);
            }
            Vec3 m = getDeltaMovement();
            setPos(getX() + m.x, getY() + m.y, getZ() + m.z);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.01);
                sl.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 1, 0.04, 0.04, 0.04, 0.01);
            }
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return super.canHitEntity(entity) && canHeroProjectileHit(getOwner(), entity);
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (level() instanceof ServerLevel sl) {
                Entity owner = getOwner();
                result.getEntity().hurtServer(sl, damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.2, 0.2, 0.2, 0.02);
                sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.55f, 1.7f);
                discard();
            }
        }

        @Override
        protected void onHitBlock(BlockHitResult result) {
            super.onHitBlock(result);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.15, 0.15, 0.15, 0.01);
                discard();
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putFloat("MissileDmg", damage);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            this.damage = input.getFloatOr("MissileDmg", 7.5f);
        }
    }

    /** Crimson Weaver: swirling hex orb applying Weakness & Glowing. */
    public static class ChaosOrbEntity extends Projectile {
        private float damage = 8.0f;

        public ChaosOrbEntity(EntityType<? extends ChaosOrbEntity> type, Level level) {
            super(type, level);
            this.setNoGravity(true);
        }

        public ChaosOrbEntity(EntityType<? extends ChaosOrbEntity> type, Level level, LivingEntity owner, float damage) {
            this(type, level);
            this.setOwner(owner);
            this.damage = damage;
            this.snapTo(owner.getX(), owner.getEyeY() - 0.15, owner.getZ(), owner.getYRot(), owner.getXRot());
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        public void tick() {
            super.tick();
            if (tickCount > 90) {
                discard();
                return;
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                onHit(hit);
            }
            Vec3 m = getDeltaMovement();
            setPos(getX() + m.x, getY() + m.y, getZ() + m.z);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.WITCH, getX(), getY(), getZ(), 3, 0.14, 0.14, 0.14, 0.02);
            }
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return super.canHitEntity(entity) && canHeroProjectileHit(getOwner(), entity);
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (level() instanceof ServerLevel sl && result.getEntity() instanceof LivingEntity le) {
                Entity owner = getOwner();
                le.hurtServer(sl, damageSources().indirectMagic(this, owner != null ? owner : this), damage);
                le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                sl.sendParticles(ParticleTypes.WITCH, getX(), getY(), getZ(), 14, 0.4, 0.4, 0.4, 0.06);
                discard();
            }
        }

        @Override
        protected void onHitBlock(BlockHitResult result) {
            super.onHitBlock(result);
            discard();
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putFloat("ChaosDmg", damage);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            this.damage = input.getFloatOr("ChaosDmg", 8.0f);
        }
    }

    /** Astral Warden: persistent golden rune circle pulsing roots, heal, and projectile deflection. */
    public static class RuneRingEntity extends Entity {
        private int lifetime = 100;
        private UUID ownerId;

        public RuneRingEntity(EntityType<? extends RuneRingEntity> type, Level level) {
            super(type, level);
            this.setNoGravity(true);
        }

        public RuneRingEntity(EntityType<? extends RuneRingEntity> type, Level level, LivingEntity owner, double x, double y, double z) {
            this(type, level);
            this.ownerId = owner.getUUID();
            this.snapTo(x, y, z, 0, 0);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
        }

        @Override
        public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (--lifetime <= 0) {
                discard();
                return;
            }
            if (!(level() instanceof ServerLevel sl)) {
                return;
            }
            if (tickCount % 4 == 0) {
                double spin = tickCount * 0.25;
                for (int i = 0; i < 16; i++) {
                    double ang = spin + (Math.PI * 2.0 * i) / 16.0;
                    sl.sendParticles(ParticleTypes.END_ROD, getX() + Math.cos(ang) * 4.0, getY() + 0.2, getZ() + Math.sin(ang) * 4.0, 1, 0, 0.02, 0, 0);
                }
            }
            if (tickCount % 20 == 0) {
                Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
                AABB area = new AABB(getX() - 4.2, getY() - 1.0, getZ() - 4.2, getX() + 4.2, getY() + 3.0, getZ() + 4.2);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area)) {
                    boolean hostile = owner instanceof AbstractHeroEntity h
                        ? h.isHostileTo(e)
                        : e instanceof AbstractHerobrineEntity;
                    if (hostile) {
                        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2));
                        e.hurtServer(sl, damageSources().magic(), 3.0f);
                    } else if (e instanceof Player || (e instanceof AbstractHeroEntity h && h.getFaction().isAlliedWithPlayer())) {
                        e.heal(3.0f);
                    }
                }
                // Deflect incoming enemy RiftBolts
                for (RiftBoltEntity bolt : sl.getEntitiesOfClass(RiftBoltEntity.class, area)) {
                    bolt.setDeltaMovement(bolt.getDeltaMovement().scale(-1.0));
                }
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            output.putInt("RuneLife", lifetime);
            if (ownerId != null) {
                output.putString("RuneOwner", ownerId.toString());
            }
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            this.lifetime = input.getIntOr("RuneLife", 100);
            String ownerStr = input.getStringOr("RuneOwner", "");
            if (!ownerStr.isEmpty()) {
                try {
                    this.ownerId = UUID.fromString(ownerStr);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    /** Iron Sovereign: Dark Souls-style telegraphed ground warning -> delayed orbital beam strike! */
    public static class OrbitalBeamEntity extends Entity {
        private static final EntityDataAccessor<Integer> DATA_WINDUP =
            SynchedEntityData.defineId(OrbitalBeamEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<Boolean> DATA_STRUCK =
            SynchedEntityData.defineId(OrbitalBeamEntity.class, EntityDataSerializers.BOOLEAN);

        private int windupTicks = 28; // 1.4s readable telegraph so player can dodge-roll!
        private UUID ownerId;
        private boolean struck = false;

        public OrbitalBeamEntity(EntityType<? extends OrbitalBeamEntity> type, Level level) {
            super(type, level);
            this.setNoGravity(true);
        }

        public OrbitalBeamEntity(EntityType<? extends OrbitalBeamEntity> type, Level level, LivingEntity owner, double x, double y, double z) {
            this(type, level);
            this.ownerId = owner.getUUID();
            this.snapTo(x, y, z, 0, 0);
        }

        public int getClientWindupTicks() {
            return this.entityData.get(DATA_WINDUP);
        }

        public boolean isClientStruck() {
            return this.entityData.get(DATA_STRUCK);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            builder.define(DATA_WINDUP, 28);
            builder.define(DATA_STRUCK, false);
        }

        @Override
        public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (!(level() instanceof ServerLevel sl)) {
                return;
            }
            if (!struck) {
                windupTicks--;
                this.entityData.set(DATA_WINDUP, Math.max(0, windupTicks));
                double r = 3.8 * Math.max(0.2, windupTicks / 28.0);
                for (int i = 0; i < 14; i++) {
                    double ang = (Math.PI * 2.0 * i) / 14.0;
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(ang) * r, getY() + 0.15, getZ() + Math.sin(ang) * r, 1, 0, 0.02, 0, 0);
                }
                if (windupTicks == 27) {
                    sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 0.8f, 1.5f);
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(this) <= 42.0 * 42.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                                "IRON SOVEREIGN", "Orbital Lock acquired — Dodge [V]!", 0x38E8FF, 38
                            ));
                        }
                    }
                }
                if (windupTicks <= 0) {
                    struck = true;
                    this.entityData.set(DATA_STRUCK, true);
                    for (int y = 0; y < 22; y++) {
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + y * 0.7, getZ(), 3, 0.35, 0.08, 0.35, 0.02);
                    }
                    sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.6, getZ(), 4, 1.2, 0.3, 1.2, 0.04);
                    sl.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.0f, 1.2f);
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(this) <= 40.0 * 40.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) getX(), (float) getY() + 0.25f, (float) getZ(), 0f, 6.5f, 0x38E8FF, 18));
                            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.65f, 12, 5.0f));
                        }
                    }
                    Entity owner = ownerId != null ? sl.getEntity(ownerId) : null;
                    AABB area = new AABB(getX() - 4.0, getY() - 1.0, getZ() - 4.0, getX() + 4.0, getY() + 6.0, getZ() + 4.0);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area)) {
                        boolean hostile = owner instanceof AbstractHeroEntity h
                            ? h.isHostileTo(e)
                            : e instanceof AbstractHerobrineEntity;
                        if (hostile) {
                            e.hurtServer(sl, damageSources().magic(), 11.0f);
                        }
                    }
                }
            } else if (tickCount > 36) {
                discard();
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            output.putInt("BeamWindup", windupTicks);
            output.putBoolean("BeamStruck", struck);
            if (ownerId != null) {
                output.putString("BeamOwner", ownerId.toString());
            }
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            this.windupTicks = input.getIntOr("BeamWindup", 0);
            this.struck = input.getBooleanOr("BeamStruck", true);
            String ownerStr = input.getStringOr("BeamOwner", "");
            if (!ownerStr.isEmpty()) {
                try {
                    this.ownerId = UUID.fromString(ownerStr);
                } catch (IllegalArgumentException ignored) {
                }
            }
            this.entityData.set(DATA_WINDUP, Math.max(0, windupTicks));
            this.entityData.set(DATA_STRUCK, struck);
        }
    }
}
