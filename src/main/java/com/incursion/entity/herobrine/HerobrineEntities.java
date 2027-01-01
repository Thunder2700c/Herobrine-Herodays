package com.incursion.entity.herobrine;

import com.incursion.entity.projectile.RiftBoltEntity;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class HerobrineEntities {
    private HerobrineEntities() {
    }

    /** Act I Catalyst + Act IV Stage 3 Final Boss */
    public static class HerobrinePrimeEntity extends AbstractHerobrineEntity {
        private boolean overcharged = false;
        private boolean finalBreathTriggered = false;
        private int finalBreathTicks = 0;
        private boolean shieldAt70Used = false;
        private boolean shieldAt35Used = false;
        private boolean actOnePhase2Used = false;
        private int actOneLightningWindup = 0;

        public HerobrinePrimeEntity(EntityType<? extends HerobrinePrimeEntity> type, Level level) {
            super(type, level);
            this.setPersistenceRequired();
            applyActOneBalance();
        }

        private void applyActOneBalance() {
            // Balanced 1-2 minute opening boss duel (180 HP = 90 hearts, fair 3.0-3.5 DMG vs Full Netherite!)
            var hp = this.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(180.0);
            var dmg = this.getAttribute(Attributes.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(3.5);
            var arm = this.getAttribute(Attributes.ARMOR);
            if (arm != null) arm.setBaseValue(2.0);
            var spd = this.getAttribute(Attributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(0.27);
            this.setHealth(180.0f);
        }

        public boolean isOvercharged() {
            return overcharged;
        }

        public void setOvercharged(boolean overcharged) {
            this.overcharged = overcharged;
            if (overcharged) {
                var hp = this.getAttribute(Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(280.0);
                var dmg = this.getAttribute(Attributes.ATTACK_DAMAGE);
                if (dmg != null) dmg.setBaseValue(12.0);
                var arm = this.getAttribute(Attributes.ARMOR);
                if (arm != null) arm.setBaseValue(8.0);
                var spd = this.getAttribute(Attributes.MOVEMENT_SPEED);
                if (spd != null) spd.setBaseValue(0.33);
                this.setHealth(this.getMaxHealth());
            } else {
                applyActOneBalance();
            }
        }

        public boolean isInFinalBreath() {
            return finalBreathTriggered;
        }

        public int getFinalBreathTicks() {
            return finalBreathTicks;
        }

        public void startFinalBreath(int levitateTicks) {
            this.finalBreathTriggered = true;
            this.finalBreathTicks = levitateTicks;
            this.setLevitating(true);
            this.setPermanentlyInvulnerable(true);
            this.setNoGravity(true);
            this.setDeltaMovement(0, 0.14, 0);
            this.setTarget(null);
            this.getNavigation().stop();
        }

        public boolean tickFinalBreath() {
            if (!finalBreathTriggered) {
                return false;
            }
            this.finalBreathTicks--;
            this.setDeltaMovement(0, finalBreathTicks > 40 ? 0.08 : 0.02, 0);
            return this.finalBreathTicks <= 0;
        }

        public void shatterRiftShield(ServerLevel sl, float burstDamage) {
            this.setRiftShielded(false);
            this.hurtServer(sl, this.damageSources().magic(), burstDamage);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.2, getZ(), 6, 1.4, 1.2, 1.4, 0.08);
            sl.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.2f, 0.6f);
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            if (finalBreathTriggered) {
                return false;
            }
            if (isRiftShielded()) {
                amount *= 0.20f;
            }
            boolean result = super.hurtServer(level, source, amount);
            if (overcharged && result && isAlive()) {
                float ratio = getHealth() / getMaxHealth();
                if (!shieldAt70Used && ratio <= 0.70f) {
                    shieldAt70Used = true;
                    setRiftShielded(true);
                }
                if (!shieldAt35Used && ratio <= 0.35f) {
                    shieldAt35Used = true;
                    setRiftShielded(true);
                }
            }
            return result;
        }

        @Override
        public void tick() {
            super.tick();
            if (!overcharged && !finalBreathTriggered && level() instanceof ServerLevel sl) {
                // Phase 2 mini-escalation at 50% HP for a dynamic 1-2 minute fight!
                if (!actOnePhase2Used && getHealth() <= getMaxHealth() * 0.50f && isAlive()) {
                    actOnePhase2Used = true;
                    for (int i = 0; i < 2; i++) {
                        var w = new RiftWalkerEntity(ModRegistry.RIFT_WALKER, sl);
                        w.snapTo(getX() + (i == 0 ? 4.0 : -4.0), getY(), getZ() + 2.0, 0, 0);
                        sl.addFreshEntity(w);
                    }
                    sl.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.9f, 0.85f);
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(this) <= 44.0 * 44.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                                "PRIME HEROBRINE", "Enough games — rise, my scouts!", 0xFF2B5C, 45
                            ));
                            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) getX(), (float) getY() + 0.3f, (float) getZ(), 0f, 8.0f, 0xFF2B5C, 22));
                            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.6f, 12, 6.0f));
                        }
                    }
                }
                if (actOneLightningWindup > 0) {
                    actOneLightningWindup--;
                    double r = 4.0 * (actOneLightningWindup / 20.0);
                    for (int a = 0; a < 12; a++) {
                        double ang = (Math.PI * 2.0 * a) / 12.0;
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(ang) * r, getY() + 0.25, getZ() + Math.sin(ang) * r, 1, 0, 0.02, 0, 0);
                    }
                    if (actOneLightningWindup == 0) {
                        LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, sl);
                        bolt.snapTo(getX(), getY(), getZ());
                        bolt.setVisualOnly(true);
                        sl.addFreshEntity(bolt);
                        for (LivingEntity foe : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.5), e -> !(e instanceof AbstractHerobrineEntity))) {
                            foe.hurtServer(sl, this.damageSources().magic(), 3.0f);
                        }
                        sl.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.85f, 1.3f);
                    }
                }
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putBoolean("IncursionOvercharged", overcharged);
            output.putBoolean("IncursionShield70", shieldAt70Used);
            output.putBoolean("IncursionShield35", shieldAt35Used);
            output.putBoolean("IncursionActOnePhase2", actOnePhase2Used);
            output.putBoolean("IncursionRiftShielded", isRiftShielded());
            output.putFloat("IncursionHealth", getHealth());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            boolean oc = input.getBooleanOr("IncursionOvercharged", false);
            if (oc) {
                setOvercharged(true);
            }
            shieldAt70Used = input.getBooleanOr("IncursionShield70", false);
            shieldAt35Used = input.getBooleanOr("IncursionShield35", false);
            actOnePhase2Used = input.getBooleanOr("IncursionActOnePhase2", false);
            setRiftShielded(input.getBooleanOr("IncursionRiftShielded", false));
            float savedHp = input.getFloatOr("IncursionHealth", getHealth());
            if (savedHp > 0.0f) {
                setHealth(Math.min(savedHp, getMaxHealth()));
            }
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            int roll = random.nextInt(3);
            if (roll == 0) {
                // True Java projectile volley: 3 Rift Bolts (overcharged), 1-2 gentle bolts in Act I
                Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(getX(), getEyeY() - 0.15, getZ()).normalize();
                int count = overcharged ? 3 : (actOnePhase2Used ? 2 : 1);
                for (int i = 0; i < count; i++) {
                    RiftBoltEntity bolt = new RiftBoltEntity(ModRegistry.RIFT_BOLT, level, this, overcharged ? 9.5f : 3.0f);
                    double spread = (i - (count - 1) * 0.5) * 0.16;
                    bolt.shoot(dir.x + spread, dir.y, dir.z - spread, overcharged ? 1.35f : 1.0f, 1.5f);
                    level.addFreshEntity(bolt);
                }
                level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 0.9f, 1.3f);
                return overcharged ? 55 : 115;
            }
            if (roll == 1) {
                if (!overcharged) {
                    // Readable 1.0s telegraph sky-lightning ring in Prologue!
                    actOneLightningWindup = 20;
                    for (ServerPlayer sp : level.players()) {
                        if (sp.distanceToSqr(this) <= 40.0 * 40.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                                "PRIME HEROBRINE", "Lightning Ring — Dodge [V]!", 0xFF4477, 32
                            ));
                        }
                    }
                    return 135;
                }
                LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
                bolt.snapTo(target.getX(), target.getY(), target.getZ());
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
                target.hurtServer(level, this.damageSources().magic(), 11.0f);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.6, 0.8, 0.6, 0.08);
                return 65;
            }
            // Rift blink rush
            Vec3 behind = target.position().add((random.nextDouble() - 0.5) * 4.0, 0.0, (random.nextDouble() - 0.5) * 4.0);
            this.teleportTo(behind.x, target.getY(), behind.z);
            level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 20, 0.5, 0.6, 0.5, 0.12);
            target.hurtServer(level, this.damageSources().mobAttack(this), overcharged ? 12.0f : 3.5f);
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.6f, 1.5f);
            return overcharged ? 75 : 140;
        }
    }

    /** Stage 2 Variant #1 — Doctor Doom / Baron of Ash (telegraphed seismic wave!) */
    public static class DreadBrineEntity extends AbstractHerobrineEntity {
        private int seismicWindup = 0;

        public DreadBrineEntity(EntityType<? extends DreadBrineEntity> type, Level level) {
            super(type, level);
            this.setPersistenceRequired();
        }

        @Override
        public void tick() {
            super.tick();
            if (seismicWindup > 0 && level() instanceof ServerLevel sl) {
                seismicWindup--;
                double r = 7.5 * (1.0 - seismicWindup / 20.0);
                for (int a = 0; a < 16; a++) {
                    double ang = (Math.PI * 2.0 * a) / 16.0;
                    sl.sendParticles(ParticleTypes.FLAME, getX() + Math.cos(ang) * r, getY() + 0.25, getZ() + Math.sin(ang) * r, 1, 0, 0.02, 0, 0.01);
                }
                if (seismicWindup == 0) {
                    for (LivingEntity foe : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7.8), e -> !(e instanceof AbstractHerobrineEntity))) {
                        foe.hurtServer(sl, this.damageSources().mobAttack(this), 11.0f);
                        foe.knockback(1.3, getX() - foe.getX(), getZ() - foe.getZ(), this.damageSources().mobAttack(this), 0.0f);
                    }
                    sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 4, 1.5, 0.3, 1.5, 0.04);
                    sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.6f);
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(this) <= 44.0 * 44.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) getX(), (float) getY() + 0.25f, (float) getZ(), 0f, 9.0f, 0xFF4419, 20));
                            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.8f, 14, 7.0f));
                        }
                    }
                }
            }
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            // 1.0s Souls-like telegraph windup before seismic slam!
            seismicWindup = 20;
            level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.0f, 0.7f);
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(this) <= 44.0 * 44.0) {
                    ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                        "DREAD-BRINE", "Seismic Slam — Dodge-Roll [V]!", 0xFF5533, 32
                    ));
                }
            }
            return 95;
        }
    }

    /** Stage 2 Variant #2 — Glitch Entity / Weaver of Stasis (telegraphed radial lightning!) */
    public static class ChronoBrineEntity extends AbstractHerobrineEntity {
        private int pulseWindup = 0;

        public ChronoBrineEntity(EntityType<? extends ChronoBrineEntity> type, Level level) {
            super(type, level);
            this.setPersistenceRequired();
        }

        @Override
        public void tick() {
            super.tick();
            if (pulseWindup > 0 && level() instanceof ServerLevel sl) {
                pulseWindup--;
                double r = 9.0 * (pulseWindup / 20.0);
                for (int a = 0; a < 18; a++) {
                    double ang = (Math.PI * 2.0 * a) / 18.0;
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(ang) * r, getY() + 0.4, getZ() + Math.sin(ang) * r, 1, 0, 0.03, 0, 0.01);
                }
                if (pulseWindup == 0) {
                    for (LivingEntity foe : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(9.2), e -> !(e instanceof AbstractHerobrineEntity))) {
                        foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 90, 1));
                        foe.hurtServer(sl, this.damageSources().magic(), 8.5f);
                    }
                    sl.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.9f, 1.5f);
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.distanceToSqr(this) <= 44.0 * 44.0) {
                            ServerPlayNetworking.send(sp, new IncursionPackets.VfxBurstPayload(0, (float) getX(), (float) getY() + 0.4f, (float) getZ(), 0f, 10.5f, 0x38E8FF, 20));
                            ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(0.65f, 12, 5.5f));
                        }
                    }
                }
            }
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            pulseWindup = 20;
            level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.0f, 1.4f);
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(this) <= 44.0 * 44.0) {
                    ServerPlayNetworking.send(sp, new IncursionPackets.CombatSubtitlePayload(
                        "CHRONO-BRINE", "Temporal Ring closing!", 0x38E8FF, 32
                    ));
                }
            }
            return 105;
        }
    }

    /** Stage 2 Variant #3 — Mirror shadow clones */
    public static class PhantomBrineEntity extends AbstractHerobrineEntity {
        private boolean isClone = false;

        public PhantomBrineEntity(EntityType<? extends PhantomBrineEntity> type, Level level) {
            super(type, level);
            this.setPersistenceRequired();
        }

        public boolean isClone() {
            return isClone;
        }

        public void markAsClone() {
            this.isClone = true;
            this.setHealth(18.0f);
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            if (isClone) {
                return 200;
            }
            int existingClones = level.getEntitiesOfClass(PhantomBrineEntity.class, getBoundingBox().inflate(48.0), PhantomBrineEntity::isClone).size();
            if (existingClones < 4) {
                for (int i = 0; i < 2; i++) {
                    PhantomBrineEntity clone = new PhantomBrineEntity(ModRegistry.VARIANT_PHANTOM_BRINE, level);
                    clone.markAsClone();
                    clone.snapTo(getX() + (i == 0 ? 3.0 : -3.0), getY(), getZ() + (random.nextDouble() - 0.5) * 3.0, getYRot(), 0);
                    level.addFreshEntity(clone);
                    level.sendParticles(ParticleTypes.WITCH, clone.getX(), clone.getY() + 1.0, clone.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
                }
            }
            return 300;
        }
    }

    /** Fodder army swarmer */
    public static class RiftWalkerEntity extends AbstractHerobrineEntity {
        public RiftWalkerEntity(EntityType<? extends RiftWalkerEntity> type, Level level) {
            super(type, level);
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            return 140;
        }
    }

    /** Ranged teleporting void caster */
    public static class GlitchWatcherEntity extends AbstractHerobrineEntity {
        public GlitchWatcherEntity(EntityType<? extends GlitchWatcherEntity> type, Level level) {
            super(type, level);
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            // Kamui-style short blink + void bolt volley (Tobi minion!)
            if (random.nextInt(3) == 0) {
                Vec3 off = new Vec3((random.nextDouble() - 0.5) * 9.0, 0.0, (random.nextDouble() - 0.5) * 9.0);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.0, getZ(), 16, 0.4, 0.6, 0.4, 0.08);
                this.teleportTo(target.getX() + off.x, target.getY(), target.getZ() + off.z);
                level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 16, 0.4, 0.6, 0.4, 0.08);
            }
            RiftBoltEntity bolt = new RiftBoltEntity(ModRegistry.RIFT_BOLT, level, this, 5.5f);
            Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(getX(), getEyeY() - 0.15, getZ()).normalize();
            bolt.shoot(dir.x, dir.y, dir.z, 1.15f, 2.0f);
            level.addFreshEntity(bolt);
            return 75;
        }
    }

    /** Heavy armored army brute */
    public static class RiftJuggernautEntity extends AbstractHerobrineEntity {
        public RiftJuggernautEntity(EntityType<? extends RiftJuggernautEntity> type, Level level) {
            super(type, level);
        }

        @Override
        protected int performSpecialSkill(ServerLevel level, LivingEntity target) {
            for (AbstractHerobrineEntity ally : level.getEntitiesOfClass(AbstractHerobrineEntity.class, getBoundingBox().inflate(7.0))) {
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0));
            }
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.0, getZ(), 10, 0.6, 0.5, 0.6, 0.05);
            return 120;
        }
    }
}
