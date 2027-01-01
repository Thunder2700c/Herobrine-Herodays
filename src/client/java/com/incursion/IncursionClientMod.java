package com.incursion;

import com.incursion.client.IncursionClientState;
import com.incursion.client.hud.IncursionHudOverlay;
import com.incursion.client.render.CinematicPoseManager;
import com.incursion.client.render.CubePlanetSkyRenderer;
import com.incursion.client.render.IncursionHumanoidRenderer;
import com.incursion.client.render.VfxBurstManager;
import com.incursion.client.render.VfxRenderers;
import com.incursion.client.screen.CutsceneScreen;
import com.incursion.client.screen.SanctuaryScreen;
import com.incursion.client.screen.SquadCommandScreen;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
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

        // Pure-Fabric 3D procedural glowing VFX renderers (zero extra library downloads!)
        registerCustomRenderer(ModRegistry.RIFT_BOLT, VfxRenderers.RiftBoltRenderer::new);
        registerCustomRenderer(ModRegistry.RICOCHET_SHIELD, VfxRenderers.RicochetShieldRenderer::new);
        registerCustomRenderer(ModRegistry.HOMING_MISSILE, VfxRenderers.HomingMissileRenderer::new);
        registerCustomRenderer(ModRegistry.CHAOS_ORB, VfxRenderers.ChaosOrbRenderer::new);
        registerCustomRenderer(ModRegistry.RUNE_RING, VfxRenderers.RuneRingRenderer::new);
        registerCustomRenderer(ModRegistry.ORBITAL_BEAM, VfxRenderers.OrbitalBeamRenderer::new);

        // Sky planets are rendered inside SkyRendererMixin (real sky pass) so they are never
        // hidden by fog, render distance or clouds. World VFX bursts stay in the world pass.
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            VfxBurstManager.submitWorldBursts(ctx.poseStack(), ctx.submitNodeCollector(), ctx.levelState().cameraRenderState.pos);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> CubePlanetSkyRenderer.close());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> IncursionClientState.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> IncursionClientState.reset());

        // Souls-like Dodge-Roll / Rift-Dash keybind [V]
        KeyMapping dodgeKey = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.incursion.dodge", InputConstants.KEY_V, KeyMapping.Category.MOVEMENT)
        );
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Always tick on the real 20 TPS client tick loop (v1.3.0 ticked from the HUD update path
            // during normal play, which runs per rendered frame and made VFX/shake/captions run at
            // framerate speed). The HUD update no longer ticks client state.
            if (client.player != null) {
                IncursionClientState.tickClient();
                // Keep the cutscene overlay visible when it was displaced (e.g. respawn after death) and close stale overlays.
                if (IncursionClientState.isCutsceneActive()) {
                    if (client.gui.screen() == null) {
                        client.gui.setScreen(new CutsceneScreen());
                    }
                } else if (client.gui.screen() instanceof CutsceneScreen) {
                    client.gui.setScreen(null);
                }
            }
            while (dodgeKey.consumeClick()) {
                if (client.player != null && client.gui.screen() == null && !IncursionClientState.isCameraOverridden()) {
                    var look = client.player.getLookAngle();
                    IncursionClientState.triggerShake(0.25f, 5, 7.5f);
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
            ctx.client().execute(() -> {
                if (!IncursionClientState.isCutsceneActive()) {
                    ctx.client().gui.setScreen(new SanctuaryScreen(payload));
                }
            })
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.HudStatePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.updateHud(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.OpenSquadScreenPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> {
                if (!IncursionClientState.isCutsceneActive()) {
                    ctx.client().gui.setScreen(new SquadCommandScreen(payload.heroes()));
                }
            })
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
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.VfxBurstPayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> VfxBurstManager.addBurst(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.ScreenShakePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.triggerShake(payload.intensity(), payload.durationTicks(), payload.fovPunch()))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.CombatSubtitlePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> IncursionClientState.showCombatSubtitle(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(IncursionPackets.CinematicPosePayload.TYPE, (payload, ctx) ->
            ctx.client().execute(() -> CinematicPoseManager.setPose(payload.entityId(), payload.poseId(), payload.durationTicks()))
        );

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(IncursionMod.MOD_ID, "hud"), new IncursionHudOverlay());
    }

    private static <T extends Entity> void registerCustomRenderer(EntityType<T> type, EntityRendererProvider<T> provider) {
        Registry.register(
            BuiltInClientRegistries.ENTITY_RENDERER,
            BuiltInRegistries.ENTITY_TYPE.getKey(type),
            provider
        );
    }

    private static <T extends Mob> void registerHumanoid(EntityType<T> type, String texture, IncursionHumanoidRenderer.ModelVariant variant, float scale) {
        Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        EntityRendererProvider<T> provider = ctx -> new IncursionHumanoidRenderer<>(ctx, texture, variant, scale);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, key, provider);
    }
}
