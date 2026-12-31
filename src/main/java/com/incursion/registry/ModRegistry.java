package com.incursion.registry;

import com.incursion.block.IncursionAnchorBlock;
import com.incursion.block.RecruitmentBlocks;
import com.incursion.entity.base.AbstractHeroEntity;
import com.incursion.entity.herobrine.AbstractHerobrineEntity;
import com.incursion.entity.herobrine.HerobrineEntities;
import com.incursion.entity.heroes.EarthBHeroes;
import com.incursion.entity.heroes.EarthPrimeHeroes;
import com.incursion.entity.projectile.HeroAbilityEntities;
import com.incursion.entity.projectile.RiftBoltEntity;
import com.incursion.item.CoalitionHornItem;
import com.incursion.item.DistressBeaconItem;
import com.incursion.item.RealityStabilizerItem;
import com.incursion.item.RecallEmblemItem;
import com.incursion.item.TacticalRelayItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModRegistry {
    public static final String MOD_ID = "incursion";

    // Block
    public static Block INCURSION_ANCHOR;
    public static Item INCURSION_ANCHOR_ITEM;
    public static Block STASIS_LOCK;
    public static Item STASIS_LOCK_ITEM;
    public static Block ARC_RELAY;
    public static Item ARC_RELAY_ITEM;

    // Items
    public static Item DISTRESS_BEACON;
    public static Item TACTICAL_RELAY;
    public static Item REALITY_STABILIZER;
    public static Item COALITION_HORN;
    public static Item RECALL_EMBLEM;

    // Earth-Prime Heroes
    public static EntityType<EarthPrimeHeroes.VanguardHeroEntity> HERO_VANGUARD;
    public static EntityType<EarthPrimeHeroes.ApexMkHeroEntity> HERO_APEX_MK;
    public static EntityType<EarthPrimeHeroes.AstralWardenHeroEntity> HERO_ASTRAL_WARDEN;
    public static EntityType<EarthPrimeHeroes.TitanBreakerHeroEntity> HERO_TITAN_BREAKER;

    // Earth-B Heroes
    public static EntityType<EarthBHeroes.IronSovereignHeroEntity> HERO_IRON_SOVEREIGN;
    public static EntityType<EarthBHeroes.CrimsonWeaverHeroEntity> HERO_CRIMSON_WEAVER;
    public static EntityType<EarthBHeroes.VoltReaperHeroEntity> HERO_VOLT_REAPER;
    public static EntityType<EarthBHeroes.ObsidianColossusHeroEntity> HERO_OBSIDIAN_COLOSSUS;

    // Herobrine & Army
    public static EntityType<HerobrineEntities.HerobrinePrimeEntity> HEROBRINE_PRIME;
    public static EntityType<HerobrineEntities.DreadBrineEntity> VARIANT_DREAD_BRINE;
    public static EntityType<HerobrineEntities.ChronoBrineEntity> VARIANT_CHRONO_BRINE;
    public static EntityType<HerobrineEntities.PhantomBrineEntity> VARIANT_PHANTOM_BRINE;
    public static EntityType<HerobrineEntities.RiftWalkerEntity> RIFT_WALKER;
    public static EntityType<HerobrineEntities.GlitchWatcherEntity> GLITCH_WATCHER;
    public static EntityType<HerobrineEntities.RiftJuggernautEntity> RIFT_JUGGERNAUT;
    public static EntityType<RiftBoltEntity> RIFT_BOLT;
    public static EntityType<HeroAbilityEntities.RicochetShieldEntity> RICOCHET_SHIELD;
    public static EntityType<HeroAbilityEntities.HomingMissileEntity> HOMING_MISSILE;
    public static EntityType<HeroAbilityEntities.ChaosOrbEntity> CHAOS_ORB;
    public static EntityType<HeroAbilityEntities.RuneRingEntity> RUNE_RING;
    public static EntityType<HeroAbilityEntities.OrbitalBeamEntity> ORBITAL_BEAM;

    public static CreativeModeTab INCURSION_TAB;

    private ModRegistry() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static <T extends Item> T registerItem(String name, java.util.function.Function<Item.Properties, T> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        T item = factory.apply(props.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Block registerBlock(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        Block block = factory.apply(props.setId(key));
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    private static <T extends Entity> EntityType<T> registerEntity(String name, EntityType.EntityFactory<T> factory, MobCategory cat, float w, float h, boolean fireImmune) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
        EntityType.Builder<T> builder = EntityType.Builder.of(factory, cat)
            .sized(w, h)
            .clientTrackingRange(10);
        if (fireImmune) {
            builder.fireImmune();
        }
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void registerAll() {
        INCURSION_ANCHOR = registerBlock(
            "incursion_anchor",
            IncursionAnchorBlock::new,
            BlockBehaviour.Properties.of()
                .strength(-1.0f, 3600000.0f)
                .sound(BlockSoundSets.AMETHYST_BLOCK)
                .lightLevel(s -> 14)
        );
        INCURSION_ANCHOR_ITEM = registerItem(
            "incursion_anchor",
            p -> new BlockItem(INCURSION_ANCHOR, p),
            new Item.Properties().rarity(Rarity.EPIC)
        );
        STASIS_LOCK = registerBlock(
            "stasis_lock",
            RecruitmentBlocks.StasisLockBlock::new,
            BlockBehaviour.Properties.of()
                .strength(2.5f, 12.0f)
                .sound(BlockSoundSets.AMETHYST_CLUSTER)
                .lightLevel(s -> 12)
                .noOcclusion()
        );
        STASIS_LOCK_ITEM = registerItem("stasis_lock", p -> new BlockItem(STASIS_LOCK, p), new Item.Properties().rarity(Rarity.RARE));
        ARC_RELAY = registerBlock(
            "arc_relay",
            RecruitmentBlocks.ArcRelayBlock::new,
            BlockBehaviour.Properties.of()
                .strength(-1.0f, 3600000.0f)
                .sound(BlockSoundSets.METAL)
                .lightLevel(s -> 6 + s.getValue(RecruitmentBlocks.ArcRelayBlock.CHARGE) * 3)
        );
        ARC_RELAY_ITEM = registerItem("arc_relay", p -> new BlockItem(ARC_RELAY, p), new Item.Properties().rarity(Rarity.RARE));

        DISTRESS_BEACON = registerItem("distress_beacon", DistressBeaconItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        TACTICAL_RELAY = registerItem("tactical_relay", TacticalRelayItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        REALITY_STABILIZER = registerItem("reality_stabilizer", RealityStabilizerItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        COALITION_HORN = registerItem("coalition_horn", CoalitionHornItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        RECALL_EMBLEM = registerItem("recall_emblem", RecallEmblemItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

        // Heroes
        HERO_VANGUARD = registerEntity("hero_vanguard", EarthPrimeHeroes.VanguardHeroEntity::new, MobCategory.CREATURE, 0.6f, 1.95f, true);
        HERO_APEX_MK = registerEntity("hero_apex_mk", EarthPrimeHeroes.ApexMkHeroEntity::new, MobCategory.CREATURE, 0.6f, 1.95f, true);
        HERO_ASTRAL_WARDEN = registerEntity("hero_astral_warden", EarthPrimeHeroes.AstralWardenHeroEntity::new, MobCategory.CREATURE, 0.6f, 1.95f, true);
        HERO_TITAN_BREAKER = registerEntity("hero_titan_breaker", EarthPrimeHeroes.TitanBreakerHeroEntity::new, MobCategory.CREATURE, 0.85f, 2.3f, true);

        HERO_IRON_SOVEREIGN = registerEntity("hero_iron_sovereign", EarthBHeroes.IronSovereignHeroEntity::new, MobCategory.MONSTER, 0.65f, 2.0f, true);
        HERO_CRIMSON_WEAVER = registerEntity("hero_crimson_weaver", EarthBHeroes.CrimsonWeaverHeroEntity::new, MobCategory.MONSTER, 0.6f, 1.95f, true);
        HERO_VOLT_REAPER = registerEntity("hero_volt_reaper", EarthBHeroes.VoltReaperHeroEntity::new, MobCategory.MONSTER, 0.6f, 1.95f, true);
        HERO_OBSIDIAN_COLOSSUS = registerEntity("hero_obsidian_colossus", EarthBHeroes.ObsidianColossusHeroEntity::new, MobCategory.MONSTER, 0.85f, 2.3f, true);

        // Enemies
        HEROBRINE_PRIME = registerEntity("herobrine_prime", HerobrineEntities.HerobrinePrimeEntity::new, MobCategory.MONSTER, 0.65f, 2.0f, true);
        VARIANT_DREAD_BRINE = registerEntity("variant_dread_brine", HerobrineEntities.DreadBrineEntity::new, MobCategory.MONSTER, 0.8f, 2.25f, true);
        VARIANT_CHRONO_BRINE = registerEntity("variant_chrono_brine", HerobrineEntities.ChronoBrineEntity::new, MobCategory.MONSTER, 0.65f, 2.0f, true);
        VARIANT_PHANTOM_BRINE = registerEntity("variant_phantom_brine", HerobrineEntities.PhantomBrineEntity::new, MobCategory.MONSTER, 0.65f, 2.0f, true);
        RIFT_WALKER = registerEntity("rift_walker", HerobrineEntities.RiftWalkerEntity::new, MobCategory.MONSTER, 0.6f, 1.95f, false);
        GLITCH_WATCHER = registerEntity("glitch_watcher", HerobrineEntities.GlitchWatcherEntity::new, MobCategory.MONSTER, 0.6f, 1.95f, false);
        RIFT_JUGGERNAUT = registerEntity("rift_juggernaut", HerobrineEntities.RiftJuggernautEntity::new, MobCategory.MONSTER, 0.85f, 2.25f, true);
        RIFT_BOLT = registerEntity("rift_bolt", RiftBoltEntity::new, MobCategory.MISC, 0.45f, 0.45f, true);
        RICOCHET_SHIELD = registerEntity("ricochet_shield", HeroAbilityEntities.RicochetShieldEntity::new, MobCategory.MISC, 0.55f, 0.25f, true);
        HOMING_MISSILE = registerEntity("homing_missile", HeroAbilityEntities.HomingMissileEntity::new, MobCategory.MISC, 0.35f, 0.35f, true);
        CHAOS_ORB = registerEntity("chaos_orb", HeroAbilityEntities.ChaosOrbEntity::new, MobCategory.MISC, 0.45f, 0.45f, true);
        RUNE_RING = registerEntity("rune_ring", HeroAbilityEntities.RuneRingEntity::new, MobCategory.MISC, 0.5f, 0.5f, true);
        ORBITAL_BEAM = registerEntity("orbital_beam", HeroAbilityEntities.OrbitalBeamEntity::new, MobCategory.MISC, 0.5f, 0.5f, true);

        // Attributes
        FabricDefaultAttributeRegistry.register(HERO_VANGUARD, AbstractHeroEntity.createHeroAttributes(110.0, 0.30, 8.0, 10.0));
        FabricDefaultAttributeRegistry.register(HERO_APEX_MK, AbstractHeroEntity.createHeroAttributes(85.0, 0.34, 7.0, 6.0));
        FabricDefaultAttributeRegistry.register(HERO_ASTRAL_WARDEN, AbstractHeroEntity.createHeroAttributes(80.0, 0.31, 6.0, 5.0));
        FabricDefaultAttributeRegistry.register(HERO_TITAN_BREAKER, AbstractHeroEntity.createHeroAttributes(130.0, 0.29, 11.0, 8.0));

        FabricDefaultAttributeRegistry.register(HERO_IRON_SOVEREIGN, AbstractHeroEntity.createHeroAttributes(95.0, 0.28, 8.0, 9.0));
        FabricDefaultAttributeRegistry.register(HERO_CRIMSON_WEAVER, AbstractHeroEntity.createHeroAttributes(85.0, 0.32, 7.0, 4.0));
        FabricDefaultAttributeRegistry.register(HERO_VOLT_REAPER, AbstractHeroEntity.createHeroAttributes(80.0, 0.38, 8.5, 5.0));
        FabricDefaultAttributeRegistry.register(HERO_OBSIDIAN_COLOSSUS, AbstractHeroEntity.createHeroAttributes(135.0, 0.26, 10.0, 12.0));

        FabricDefaultAttributeRegistry.register(HEROBRINE_PRIME, AbstractHerobrineEntity.createHerobrineAttributes(280.0, 0.33, 12.0, 8.0));
        FabricDefaultAttributeRegistry.register(VARIANT_DREAD_BRINE, AbstractHerobrineEntity.createHerobrineAttributes(160.0, 0.29, 10.5, 10.0));
        FabricDefaultAttributeRegistry.register(VARIANT_CHRONO_BRINE, AbstractHerobrineEntity.createHerobrineAttributes(140.0, 0.31, 8.5, 6.0));
        FabricDefaultAttributeRegistry.register(VARIANT_PHANTOM_BRINE, AbstractHerobrineEntity.createHerobrineAttributes(130.0, 0.34, 8.0, 4.0));
        FabricDefaultAttributeRegistry.register(RIFT_WALKER, AbstractHerobrineEntity.createHerobrineAttributes(24.0, 0.34, 4.0, 1.0));
        FabricDefaultAttributeRegistry.register(GLITCH_WATCHER, AbstractHerobrineEntity.createHerobrineAttributes(28.0, 0.30, 5.0, 2.0));
        FabricDefaultAttributeRegistry.register(RIFT_JUGGERNAUT, AbstractHerobrineEntity.createHerobrineAttributes(65.0, 0.24, 7.5, 8.0));

        // Custom ChunkGenerator codec for Battleworld / Convergence Rift
        Registry.register(
            BuiltInRegistries.CHUNK_GENERATOR,
            id("battleworld"),
            com.incursion.dimension.BattleworldChunkGenerator.CODEC
        );

        // Creative Tab
        ResourceKey<CreativeModeTab> tabKey = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("main"));
        INCURSION_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            tabKey,
            FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.incursion.main"))
                .icon(() -> new ItemStack(REALITY_STABILIZER))
                .displayItems((params, out) -> {
                    out.accept(INCURSION_ANCHOR_ITEM);
                    out.accept(STASIS_LOCK_ITEM);
                    out.accept(ARC_RELAY_ITEM);
                    out.accept(DISTRESS_BEACON);
                    out.accept(TACTICAL_RELAY);
                    out.accept(REALITY_STABILIZER);
                    out.accept(COALITION_HORN);
                    out.accept(RECALL_EMBLEM);
                })
                .build()
        );
    }

    public static AbstractHeroEntity createPrimeHero(int index, net.minecraft.world.level.Level level) {
        return switch (index) {
            case 0 -> new EarthPrimeHeroes.VanguardHeroEntity(HERO_VANGUARD, level);
            case 1 -> new EarthPrimeHeroes.ApexMkHeroEntity(HERO_APEX_MK, level);
            case 2 -> new EarthPrimeHeroes.AstralWardenHeroEntity(HERO_ASTRAL_WARDEN, level);
            default -> new EarthPrimeHeroes.TitanBreakerHeroEntity(HERO_TITAN_BREAKER, level);
        };
    }

    public static AbstractHeroEntity createEarthBHero(int index, net.minecraft.world.level.Level level) {
        return switch (index) {
            case 0 -> new EarthBHeroes.IronSovereignHeroEntity(HERO_IRON_SOVEREIGN, level);
            case 1 -> new EarthBHeroes.CrimsonWeaverHeroEntity(HERO_CRIMSON_WEAVER, level);
            case 2 -> new EarthBHeroes.VoltReaperHeroEntity(HERO_VOLT_REAPER, level);
            default -> new EarthBHeroes.ObsidianColossusHeroEntity(HERO_OBSIDIAN_COLOSSUS, level);
        };
    }
}
