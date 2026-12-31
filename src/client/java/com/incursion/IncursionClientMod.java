package com.incursion;

import com.geckolib.animatable.GeoAnimatable;
import com.incursion.client.IncursionClientState;
import com.incursion.client.hud.IncursionHudOverlay;
import com.incursion.client.render.IncursionBipedRenderer;
import com.incursion.client.screen.SanctuaryScreen;
import com.incursion.client.screen.SquadCommandScreen;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

public class IncursionClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Earth-Prime Heroes (64x64 layered skin UV)
        registerRenderer(ModRegistry.HERO_VANGUARD, "hero_vanguard", "biped", 1.0f);
        registerRenderer(ModRegistry.HERO_APEX_MK, "hero_apex_mk", "biped", 1.0f);
        registerRenderer(ModRegistry.HERO_ASTRAL_WARDEN, "hero_astral_warden", "biped", 1.0f);
        registerRenderer(ModRegistry.HERO_TITAN_BREAKER, "hero_titan_breaker", "heavy_biped", 1.18f);

        // Earth-B Heroes (64x64 layered skin UV)
        registerRenderer(ModRegistry.HERO_IRON_SOVEREIGN, "hero_iron_sovereign", "heavy_biped", 1.05f);
        registerRenderer(ModRegistry.HERO_CRIMSON_WEAVER, "hero_crimson_weaver", "biped", 1.0f);
        registerRenderer(ModRegistry.HERO_VOLT_REAPER, "hero_volt_reaper", "biped", 1.0f);
        registerRenderer(ModRegistry.HERO_OBSIDIAN_COLOSSUS, "hero_obsidian_colossus", "heavy_biped", 1.18f);

        // Herobrine Prime uses classic 64x32 texture copied from Ancient_abyss; Variants/Army use 64x64 layered skin UV
        registerRenderer(ModRegistry.HEROBRINE_PRIME, "herobrine_prime", "herobrine_classic", 1.05f);
        registerRenderer(ModRegistry.VARIANT_DREAD_BRINE, "variant_dread_brine", "heavy_biped", 1.15f);
        registerRenderer(ModRegistry.VARIANT_CHRONO_BRINE, "variant_chrono_brine", "biped", 1.05f);
        registerRenderer(ModRegistry.VARIANT_PHANTOM_BRINE, "variant_phantom_brine", "biped", 1.0f);
        registerRenderer(ModRegistry.RIFT_WALKER, "rift_walker", "biped", 0.96f);
        registerRenderer(ModRegistry.GLITCH_WATCHER, "glitch_watcher", "biped", 0.98f);
        registerRenderer(ModRegistry.RIFT_JUGGERNAUT, "rift_juggernaut", "heavy_biped", 1.15f);

        // Custom projectiles & ability entities (particle/telegraph-rendered)
        registerNoop(ModRegistry.RIFT_BOLT);
        registerNoop(ModRegistry.RICOCHET_SHIELD);
        registerNoop(ModRegistry.HOMING_MISSILE);
        registerNoop(ModRegistry.CHAOS_ORB);
        registerNoop(ModRegistry.RUNE_RING);
        registerNoop(ModRegistry.ORBITAL_BEAM);

        // Souls-like Dodge-Roll / Rift-Dash keybind [V]
        KeyMapping dodgeKey = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.incursion.dodge", InputConstants.KEY_V, KeyMapping.Category.MOVEMENT)
        );
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (dodgeKey.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    var look = client.player.getLookAngle();
                    ClientPlayNetworking.send(new IncursionPackets.DodgeRollPayload((float) look.x, (float) look.z));
                }
            }
        });

        // Networking
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.AtmospherePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.updateAtmosphere(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.VisualPulsePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.triggerPulse(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.ComicCaptionPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.showComicCaption(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.BossBannerPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.showBossBanner(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.OpenSanctuaryPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> ctx.client().gui.setScreen(new SanctuaryScreen(payload)))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.HudStatePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.updateHud(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.OpenSquadScreenPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> ctx.client().gui.setScreen(new SquadCommandScreen(payload.heroes())))
        );

        // HUD overlay (compact squad pips + Team-Up bar + comic narration panel)
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(IncursionMod.MOD_ID, "hud"), new IncursionHudOverlay());
    }

    private static <T extends net.minecraft.world.entity.Entity> void registerNoop(EntityType<T> type) {
        Registry.register(
            BuiltInClientRegistries.ENTITY_RENDERER,
            BuiltInRegistries.ENTITY_TYPE.getKey(type),
            (EntityRendererProvider<?>) NoopRenderer::new
        );
    }

    private static <T extends LivingEntity & GeoAnimatable> void registerRenderer(EntityType<T> type, String texture, String model, float scale) {
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        EntityRendererProvider<T> provider = ctx -> new IncursionBipedRenderer<>(ctx, texture, model, scale);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
    }
}
