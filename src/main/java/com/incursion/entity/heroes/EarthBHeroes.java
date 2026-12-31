package com.incursion.entity.heroes;

import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroFaction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class EarthBHeroes {
    private EarthBHeroes() {
    }

    /** Armored Artillery — Heavy Ranged */
    public static class IronSovereignHeroEntity extends AbstractHeroEntity {
        public IronSovereignHeroEntity(EntityType<? extends IronSovereignHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 4;
        }

        @Override
        public String getHeroDisplayName() {
            return "Iron Sovereign";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_B_RIVAL;
        }

        @Override
        public double preferredCombatRange() {
            return 14.0;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Orbital beam marker strike on target cluster
            double tx = target.getX(), ty = target.getY(), tz = target.getZ();
            for (int y = 0; y < 18; y++) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, tx, ty + y * 0.7, tz, 2, 0.25, 0.05, 0.25, 0.01);
            }
            level.sendParticles(ParticleTypes.EXPLOSION, tx, ty + 0.5, tz, 3, 1.0, 0.3, 1.0, 0.02);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4.5), this::isHostileTo)) {
                dealHeroDamage(level, foe, 9.0f);
            }
            level.playSound(null, target.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.7f, 1.4f);
            return 95;
        }
    }

    /** Chaos Caster — Debuffer / Burst */
    public static class CrimsonWeaverHeroEntity extends AbstractHeroEntity {
        public CrimsonWeaverHeroEntity(EntityType<? extends CrimsonWeaverHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 5;
        }

        @Override
        public String getHeroDisplayName() {
            return "Crimson Weaver";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_B_RIVAL;
        }

        @Override
        public double preferredCombatRange() {
            return 12.0;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Blink-warp + chaos orb applying vulnerability/weakness debuff
            double ox = (random.nextDouble() - 0.5) * 10.0;
            double oz = (random.nextDouble() - 0.5) * 10.0;
            safeTeleportTo(level, target.getX() + ox, target.getY() + 0.5, target.getZ() + oz);
            level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.0, getZ(), 18, 0.5, 0.6, 0.5, 0.05);
            dealHeroDamage(level, target, 8.0f);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            level.sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.4, 0.5, 0.4, 0.04);
            return 80;
        }
    }

    /** Speedster Assassin — Flanker */
    public static class VoltReaperHeroEntity extends AbstractHeroEntity {
        public VoltReaperHeroEntity(EntityType<? extends VoltReaperHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 6;
        }

        @Override
        public String getHeroDisplayName() {
            return "Volt Reaper";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_B_RIVAL;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Lightning dash behind target
            Vec3 behind = target.position().subtract(target.getLookAngle().scale(2.0));
            safeTeleportTo(level, behind.x, target.getY(), behind.z);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 18, 0.35, 0.5, 0.35, 0.14);
            dealHeroDamage(level, target, 8.5f);
            this.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1));
            level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.6f, 1.8f);
            return 65;
        }
    }

    /** Juggernaut Tank — Frontline Wall */
    public static class ObsidianColossusHeroEntity extends AbstractHeroEntity {
        public ObsidianColossusHeroEntity(EntityType<? extends ObsidianColossusHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 7;
        }

        @Override
        public String getHeroDisplayName() {
            return "Obsidian Colossus";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_B_RIVAL;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Unstoppable bull-rush + knockback shockwave
            Vec3 dir = target.position().subtract(position()).normalize();
            this.setDeltaMovement(dir.x * 1.15, 0.22, dir.z * 1.15);
            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1));
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0), this::isHostileTo)) {
                dealHeroDamage(level, foe, 9.5f);
                foe.knockback(1.1, -dir.x, -dir.z, this.damageSources().mobAttack(this), 0.0f);
            }
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.0, getZ(), 20, 0.5, 0.5, 0.5, 0.12);
            return 90;
        }
    }
}
