package com.incursion;

import com.incursion.client.IncursionClientState;
import com.incursion.client.hud.IncursionHudOverlay;
import com.incursion.client.render.IncursionHumanoidRenderer;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

public class IncursionClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Pure vanilla HumanoidModel/PlayerModel renderers (zero GeckoLib dependency!)
        // Earth-Prime Heroes (64x64 layered skin UV)
        registerHumanoid(ModRegistry.HERO_VANGUARD, "hero_vanguard", false, 1.0f);
        registerHumanoid(ModRegistry.HERO_APEX_MK, "hero_apex_mk", false, 1.0f);
        registerHumanoid(ModRegistry.HERO_ASTRAL_WARDEN, "hero_astral_warden", false, 1.0f);
        registerHumanoid(ModRegistry.HERO_TITAN_BREAKER, "hero_titan_breaker", false, 1.18f);

        // Earth-B Rivals -> Allies (64x64 layered skin UV)
        registerHumanoid(ModRegistry.HERO_IRON_SOVEREIGN, "hero_iron_sovereign", false, 1.05f);
        registerHumanoid(ModRegistry.HERO_CRIMSON_WEAVER, "hero_crimson_weaver", false, 1.0f);
        registerHumanoid(ModRegistry.HERO_VOLT_REAPER, "hero_volt_reaper", false, 1.0f);
        registerHumanoid(ModRegistry.HERO_OBSIDIAN_COLOSSUS, "hero_obsidian_colossus", false, 1.18f);

        // Prime Herobrine uses classic 64x32 texture from Ancient_abyss; Variants/Army use 64x64 layered UV
        registerHumanoid(ModRegistry.HEROBRINE_PRIME, "herobrine_prime", true, 1.05f);
        registerHumanoid(ModRegistry.VARIANT_DREAD_BRINE, "variant_dread_brine", false, 1.15f);
        registerHumanoid(ModRegistry.VARIANT_CHRONO_BRINE, "variant_chrono_brine", false, 1.05f);
        registerHumanoid(ModRegistry.VARIANT_PHANTOM_BRINE, "variant_phantom_brine", false, 1.0f);
        registerHumanoid(ModRegistry.RIFT_WALKER, "rift_walker", false, 0.96f);
        registerHumanoid(ModRegistry.GLITCH_WATCHER, "glitch_watcher", false, 0.98f);
        registerHumanoid(ModRegistry.RIFT_JUGGERNAUT, "rift_juggernaut", false, 1.15f);

        // Custom projectiles & telegraphed ability entities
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

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(IncursionMod.MOD_ID, "hud"), new IncursionHudOverlay());
    }

    private static <T extends Entity> void registerNoop(EntityType<T> type) {
        Registry.register(
            BuiltInClientRegistries.ENTITY_RENDERER,
            BuiltInRegistries.ENTITY_TYPE.getKey(type),
            (EntityRendererProvider<?>) NoopRenderer::new
        );
    }

    private static <T extends Mob> void registerHumanoid(EntityType<T> type, String texture, boolean classic64x32, float scale) {
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        EntityRendererProvider<T> provider = ctx -> new IncursionHumanoidRenderer<>(ctx, texture, classic64x32, scale);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
    }
}
