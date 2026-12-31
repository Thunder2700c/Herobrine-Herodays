package com.incursion;

import com.geckolib.animatable.GeoAnimatable;
import com.incursion.client.IncursionClientState;
import com.incursion.client.hud.IncursionHudOverlay;
import com.incursion.client.render.IncursionBipedRenderer;
import com.incursion.client.screen.SquadCommandScreen;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

public class IncursionClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Earth-Prime Heroes
        registerRenderer(ModRegistry.HERO_VANGUARD, "hero_vanguard", false, 1.0f);
        registerRenderer(ModRegistry.HERO_APEX_MK, "hero_apex_mk", false, 1.0f);
        registerRenderer(ModRegistry.HERO_ASTRAL_WARDEN, "hero_astral_warden", false, 1.0f);
        registerRenderer(ModRegistry.HERO_TITAN_BREAKER, "hero_titan_breaker", true, 1.18f);

        // Earth-B Heroes
        registerRenderer(ModRegistry.HERO_IRON_SOVEREIGN, "hero_iron_sovereign", true, 1.05f);
        registerRenderer(ModRegistry.HERO_CRIMSON_WEAVER, "hero_crimson_weaver", false, 1.0f);
        registerRenderer(ModRegistry.HERO_VOLT_REAPER, "hero_volt_reaper", false, 1.0f);
        registerRenderer(ModRegistry.HERO_OBSIDIAN_COLOSSUS, "hero_obsidian_colossus", true, 1.18f);

        // Herobrine & Army
        registerRenderer(ModRegistry.HEROBRINE_PRIME, "herobrine_prime", false, 1.05f);
        registerRenderer(ModRegistry.VARIANT_DREAD_BRINE, "variant_dread_brine", true, 1.15f);
        registerRenderer(ModRegistry.VARIANT_CHRONO_BRINE, "variant_chrono_brine", false, 1.05f);
        registerRenderer(ModRegistry.VARIANT_PHANTOM_BRINE, "variant_phantom_brine", false, 1.0f);
        registerRenderer(ModRegistry.RIFT_WALKER, "rift_walker", false, 0.96f);
        registerRenderer(ModRegistry.GLITCH_WATCHER, "glitch_watcher", false, 0.98f);
        registerRenderer(ModRegistry.RIFT_JUGGERNAUT, "rift_juggernaut", true, 1.15f);

        // Networking
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.AtmospherePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.updateAtmosphere(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.VisualPulsePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.triggerPulse(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.HudStatePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.updateHud(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.OpenSquadScreenPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> ctx.client().gui.setScreen(new SquadCommandScreen(payload.heroes())))
        );

        // HUD overlay
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(IncursionMod.MOD_ID, "hud"), new IncursionHudOverlay());
    }

    private static <T extends LivingEntity & GeoAnimatable> void registerRenderer(EntityType<T> type, String texture, boolean heavy, float scale) {
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        EntityRendererProvider<T> provider = ctx -> new IncursionBipedRenderer<>(ctx, texture, heavy, scale);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
    }
}
