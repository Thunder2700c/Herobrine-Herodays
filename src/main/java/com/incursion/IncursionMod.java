package com.incursion;

import com.incursion.combat.ClashDirector;
import com.incursion.combat.FinalBreathHandler;
import com.incursion.combat.IncursionTickHandler;
import com.incursion.combat.MegawarWaveDirector;
import com.incursion.combat.RecruitmentDirector;
import com.incursion.command.IncursionCommands;
import com.incursion.config.IncursionConfig;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
import com.incursion.rpg.RpgManager;
import com.incursion.story.CutsceneDirector;
import com.incursion.story.StoryLockManager;
import com.incursion.story.WorldEventDirector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IncursionMod implements ModInitializer {
    public static final String MOD_ID = "incursion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        IncursionConfig.load(FabricLoader.getInstance().getConfigDir());
        ModRegistry.registerAll();
        IncursionPackets.registerPayloadTypes();

        ServerPlayNetworking.registerGlobalReceiver(IncursionPackets.SquadCommandPayload.TYPE, (payload, ctx) ->
            ctx.server().execute(() -> RecruitmentDirector.handleSquadCommand(ctx.player(), payload.action(), payload.heroIndex()))
        );
        ServerPlayNetworking.registerGlobalReceiver(IncursionPackets.DodgeRollPayload.TYPE, (payload, ctx) ->
            ctx.server().execute(() -> RpgManager.performDodgeRoll(ctx.player(), payload.dirX(), payload.dirZ()))
        );
        ServerPlayNetworking.registerGlobalReceiver(IncursionPackets.SanctuaryActionPayload.TYPE, (payload, ctx) ->
            ctx.server().execute(() -> {
                var sp = ctx.player();
                if (!RpgManager.isNearAnchor(sp)) {
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cYou must be at an Incursion Rift Anchor to use the Sanctuary."));
                    return;
                }
                if (payload.action() >= 0 && payload.action() <= 3) {
                    RpgManager.handleSanctuaryUpgrade(sp, payload.action());
                } else if (payload.action() == 4) {
                    RpgManager.restAtAnchor(sp);
                } else if (payload.action() == 5) {
                    RpgManager.tryStartClash(sp);
                }
            })
        );
        ServerPlayNetworking.registerGlobalReceiver(IncursionPackets.CutsceneActionPayload.TYPE, (payload, ctx) ->
            ctx.server().execute(() -> CutsceneDirector.handleClientAction(ctx.player(), payload.action(), payload.choiceIndex()))
        );

        StoryLockManager.register();
        RpgManager.register();
        FinalBreathHandler.register();
        MegawarWaveDirector.register();
        IncursionCommands.register();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            StoryLockManager.tick(server);
            CutsceneDirector.tick(server);
            WorldEventDirector.tick(server);
            RpgManager.tick(server);
            IncursionTickHandler.tick(server);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> FinalBreathHandler.resumeOnServerStarted(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            IncursionTickHandler.clearBossBars();
            FinalBreathHandler.clear();
            com.incursion.combat.ClashDirector.reset();
            com.incursion.combat.MegawarWaveDirector.reset();
            com.incursion.combat.RecruitmentDirector.reset();
            com.incursion.combat.IncursionHavoc.reset();
            com.incursion.story.WorldEventDirector.clear();
            com.incursion.dimension.ConvergenceDimensionManager.resetHandle();
        });

        LOGGER.info("Herobrine: Herodays initialized (mod id: {})", MOD_ID);
    }
}
