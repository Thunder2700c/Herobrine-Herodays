package com.incursion.entity.projectile;

import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * True Java Projectile entity used by Prime Herobrine (and reusable by heroes/variants).
 * Zero gravity, glowing rift particle trail, owner-safe collision, burst damage on impact.
 */
public class RiftBoltEntity extends Projectile {
    private float damage = 8.0f;
    private int maxLife = 100;

    public RiftBoltEntity(EntityType<? extends RiftBoltEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public RiftBoltEntity(EntityType<? extends RiftBoltEntity> type, Level level, LivingEntity owner, float damage) {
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
        if (this.tickCount > maxLife) {
            this.discard();
            return;
        }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
        }
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);

        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY(), getZ(), 3, 0.12, 0.12, 0.12, 0.01);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 2, 0.08, 0.08, 0.08, 0.04);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) {
            return false;
        }
        Entity owner = this.getOwner();
        if (owner == entity) {
            return false;
        }
        if (owner instanceof AbstractHerobrineEntity && entity instanceof AbstractHerobrineEntity) {
            return false;
        }
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel sl) {
            Entity target = result.getEntity();
            Entity owner = this.getOwner();
            target.hurtServer(sl, this.damageSources().indirectMagic(this, owner != null ? owner : this), damage);
            detonate(sl);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) {
            detonate(sl);
        }
    }

    private void detonate(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.2, 0.2, 0.2, 0.01);
        sl.sendParticles(ParticleTypes.PORTAL, getX(), getY(), getZ(), 12, 0.35, 0.35, 0.35, 0.1);
        sl.playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 0.7f, 1.4f);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("RiftBoltDamage", damage);
        output.putInt("RiftBoltMaxLife", maxLife);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.damage = input.getFloatOr("RiftBoltDamage", 8.0f);
        this.maxLife = input.getIntOr("RiftBoltMaxLife", 100);
    }
}
