package com.incursion.entity.heroes;

import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroFaction;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class EarthPrimeHeroes {
    private EarthPrimeHeroes() {
    }

    /** Shield Commander — Tank / Buffer */
    public static class VanguardHeroEntity extends AbstractHeroEntity {
        public VanguardHeroEntity(EntityType<? extends VanguardHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 0;
        }

        @Override
        public String getHeroDisplayName() {
            return "Vanguard";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_PRIME;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Ricocheting kinetic shield pulse + allied Resistance/Absorption aura
            List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(7.0), this::isHostileTo);
            int bounces = Math.min(3, hits.size());
            for (int i = 0; i < bounces; i++) {
                LivingEntity hit = hits.get(i);
                dealHeroDamage(level, hit, 9.0f);
                hit.knockback(0.6, getX() - hit.getX(), getZ() - hit.getZ(), this.damageSources().mobAttack(this), 0.0f);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.getX(), hit.getY() + 1.0, hit.getZ(), 10, 0.2, 0.2, 0.2, 0.08);
            }
            for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12.0), e -> isFriendlyTo(e) || e instanceof Player)) {
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0, false, true));
                ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 0, false, true));
            }
            level.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0f, 1.4f);
            return 90;
        }
    }

    /** Tech Striker — Flying Ranged DPS */
    public static class ApexMkHeroEntity extends AbstractHeroEntity {
        public ApexMkHeroEntity(EntityType<? extends ApexMkHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 1;
        }

        @Override
        public String getHeroDisplayName() {
            return "Apex MK";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_PRIME;
        }

        @Override
        public boolean isFlyingHero() {
            return true;
        }

        @Override
        public double preferredCombatRange() {
            return 13.0;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Repulsor beam + homing micro-missile burst
            Vec3 from = position().add(0, 1.4, 0);
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0);
            Vec3 diff = to.subtract(from);
            int steps = Math.max(8, Math.min(24, (int) (diff.length() * 1.5)));
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                level.sendParticles(ParticleTypes.FLAME, from.x + diff.x * t, from.y + diff.y * t, from.z + diff.z * t, 1, 0.04, 0.04, 0.04, 0.01);
            }
            dealHeroDamage(level, target, 12.0f);
            level.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 2, 0.3, 0.3, 0.3, 0.02);
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.7f, 1.6f);
            return 55;
        }
    }

    /** Rift Mage — Control / Healer */
    public static class AstralWardenHeroEntity extends AbstractHeroEntity {
        public AstralWardenHeroEntity(EntityType<? extends AstralWardenHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 2;
        }

        @Override
        public String getHeroDisplayName() {
            return "Astral Warden";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_PRIME;
        }

        @Override
        public double preferredCombatRange() {
            return 11.0;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Golden rune ring rooting enemies & pulsing heal to allies
            for (int a = 0; a < 18; a++) {
                double ang = (Math.PI * 2.0 * a) / 18.0;
                level.sendParticles(ParticleTypes.END_ROD, target.getX() + Math.cos(ang) * 3.5, target.getY() + 0.25, target.getZ() + Math.sin(ang) * 3.5, 1, 0.02, 0.02, 0.02, 0.0);
            }
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4.0), this::isHostileTo)) {
                foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 3));
                dealHeroDamage(level, foe, 6.0f);
            }
            for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(14.0), e -> isFriendlyTo(e) || e instanceof Player)) {
                ally.heal(5.0f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 1.0, ally.getZ(), 4, 0.3, 0.4, 0.3, 0.02);
            }
            level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.7f, 1.5f);
            return 100;
        }
    }

    /** Heavy Brawler — Melee Bruiser */
    public static class TitanBreakerHeroEntity extends AbstractHeroEntity {
        public TitanBreakerHeroEntity(EntityType<? extends TitanBreakerHeroEntity> type, Level level) {
            super(type, level);
        }

        @Override
        public int getHeroIndex() {
            return 3;
        }

        @Override
        public String getHeroDisplayName() {
            return "Titan Breaker";
        }

        @Override
        public HeroFaction defaultFaction() {
            return HeroFaction.EARTH_PRIME;
        }

        @Override
        protected int performSignatureAbility(ServerLevel level, LivingEntity target) {
            // Leap-slam AoE launching nearby foes airborne
            Vec3 lunge = target.position().subtract(position()).normalize();
            this.setDeltaMovement(lunge.x * 0.9, 0.42, lunge.z * 0.9);
            level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 2, 0.6, 0.1, 0.6, 0.02);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6.0), this::isHostileTo)) {
                dealHeroDamage(level, foe, 10.0f);
                foe.setDeltaMovement(foe.getDeltaMovement().add(0, 0.55, 0));
            }
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.9f, 0.7f);
            return 85;
        }
    }
}
