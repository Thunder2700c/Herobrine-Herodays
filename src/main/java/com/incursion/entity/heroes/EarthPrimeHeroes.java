package com.incursion.entity.heroes;

import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.base.HeroFaction;
import com.incursion.entity.projectile.HeroAbilityEntities;
import com.incursion.registry.ModRegistry;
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
            // Real bouncing kinetic shield projectile entity + allied Resistance/Absorption aura
            var shield = new HeroAbilityEntities.RicochetShieldEntity(ModRegistry.RICOCHET_SHIELD, level, this, 9.5f);
            Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(getX(), getEyeY() - 0.2, getZ()).normalize();
            shield.shoot(dir.x, dir.y, dir.z, 1.25f, 0.5f);
            level.addFreshEntity(shield);

            for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12.0), e -> isFriendlyTo(e) || e instanceof Player)) {
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0, false, true));
                ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 0, false, true));
            }
            level.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1.0f, 1.4f);
            return 85;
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
            // Real curving Homing Micro-Missiles!
            Vec3 base = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(getX(), getEyeY() - 0.1, getZ()).normalize();
            for (int i = -1; i <= 1; i += 2) {
                var missile = new HeroAbilityEntities.HomingMissileEntity(ModRegistry.HOMING_MISSILE, level, this, target, 7.5f);
                missile.shoot(base.x + i * 0.25, base.y + 0.18, base.z - i * 0.25, 0.9f, 1.0f);
                level.addFreshEntity(missile);
            }
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.55f, 1.8f);
            return 60;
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
            // Persistent golden RuneRingEntity (roots foes, heals allies, deflects RiftBolts!)
            var ring = new HeroAbilityEntities.RuneRingEntity(ModRegistry.RUNE_RING, level, this, target.getX(), target.getY(), target.getZ());
            level.addFreshEntity(ring);
            level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.7f, 1.5f);
            return 115;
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
            // Leap-slam AoE with Souls-style warning puff + airborne launch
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
