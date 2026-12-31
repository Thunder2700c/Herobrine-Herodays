package com.incursion;

import com.incursion.client.IncursionClientState;
import com.incursion.client.hud.IncursionHudOverlay;
import com.incursion.client.render.IncursionHumanoidRenderer;
import com.incursion.client.screen.CutsceneScreen;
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
        // Exact per-skin classic (4px) vs slim (3px Alex) arms verified from uploaded PNG alpha channels.
        // Earth-Prime Heroes
        registerHumanoid(ModRegistry.HERO_VANGUARD, "hero_vanguard", IncursionHumanoidRenderer.ModelVariant.SLIM_64x64, 1.0f);
        registerHumanoid(ModRegistry.HERO_APEX_MK, "hero_apex_mk", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.0f);
        registerHumanoid(ModRegistry.HERO_ASTRAL_WARDEN, "hero_astral_warden", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.0f);
        registerHumanoid(ModRegistry.HERO_TITAN_BREAKER, "hero_titan_breaker", IncursionHumanoidRenderer.ModelVariant.SLIM_64x64, 1.12f);

        // Earth-B Rivals -> Allies
        registerHumanoid(ModRegistry.HERO_IRON_SOVEREIGN, "hero_iron_sovereign", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.05f);
        registerHumanoid(ModRegistry.HERO_CRIMSON_WEAVER, "hero_crimson_weaver", IncursionHumanoidRenderer.ModelVariant.SLIM_64x64, 1.0f);
        registerHumanoid(ModRegistry.HERO_VOLT_REAPER, "hero_volt_reaper", IncursionHumanoidRenderer.ModelVariant.SLIM_64x64, 1.0f);
        registerHumanoid(ModRegistry.HERO_OBSIDIAN_COLOSSUS, "hero_obsidian_colossus", IncursionHumanoidRenderer.ModelVariant.SLIM_64x64, 1.12f);

        // Herobrine Prime (64x32 Ancient_abyss) + Variants (Doom, Glitch, Reaper) + Minions (Buff Villagers & Tobi!)
        registerHumanoid(ModRegistry.HEROBRINE_PRIME, "herobrine_prime", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x32, 1.05f);
        registerHumanoid(ModRegistry.VARIANT_DREAD_BRINE, "variant_dread_brine", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.15f);
        registerHumanoid(ModRegistry.VARIANT_CHRONO_BRINE, "variant_chrono_brine", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.05f);
        registerHumanoid(ModRegistry.VARIANT_PHANTOM_BRINE, "variant_phantom_brine", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.05f);
        registerHumanoid(ModRegistry.RIFT_WALKER, "rift_walker", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 0.96f);
        registerHumanoid(ModRegistry.GLITCH_WATCHER, "glitch_watcher", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.0f);
        registerHumanoid(ModRegistry.RIFT_JUGGERNAUT, "rift_juggernaut", IncursionHumanoidRenderer.ModelVariant.CLASSIC_64x64, 1.30f);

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
            if (IncursionClientState.isCameraOverridden()) {
                IncursionClientState.tickClient();
            }
            while (dodgeKey.consumeClick()) {
                if (client.player != null && client.gui.screen() == null && !IncursionClientState.isCameraOverridden()) {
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
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.CutsceneFramePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> {
                IncursionClientState.applyCutsceneFrame(payload);
                if (!(ctx.client().gui.screen() instanceof CutsceneScreen)) {
                    ctx.client().gui.setScreen(new CutsceneScreen());
                }
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.CutsceneEndPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> {
                IncursionClientState.endCutscene(payload.easeOutTicks());
                if (ctx.client().gui.screen() instanceof CutsceneScreen) {
                    ctx.client().gui.setScreen(null);
                }
            })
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

    private static <T extends Mob> void registerHumanoid(EntityType<T> type, String texture, IncursionHumanoidRenderer.ModelVariant variant, float scale) {
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        EntityRendererProvider<T> provider = ctx -> new IncursionHumanoidRenderer<>(ctx, texture, variant, scale);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
    }
}
