package com.incursion;

import com.incursion.combat.FinalBreathHandler;
import com.incursion.combat.IncursionTickHandler;
import com.incursion.combat.MegawarWaveDirector;
import com.incursion.combat.RecruitmentDirector;
import com.incursion.command.IncursionCommands;
import com.incursion.config.IncursionConfig;
import com.incursion.network.IncursionPackets;
import com.incursion.registry.ModRegistry;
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

        FinalBreathHandler.register();
        MegawarWaveDirector.register();
        IncursionCommands.register();

        ServerTickEvents.END_SERVER_TICK.register(IncursionTickHandler::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> IncursionTickHandler.clearBossBars());

        LOGGER.info("Herobrine: Herodays initialized (mod id: {})", MOD_ID);
    }
}
