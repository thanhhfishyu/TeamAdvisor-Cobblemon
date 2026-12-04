/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor;

import com.fishyumc.teamadvisor.net.SpawnInfo;
import com.fishyumc.teamadvisor.net.SpawnRequest;
import com.fishyumc.teamadvisor.server.SpawnSummaries;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Common/server side: answers "where does this species spawn?" from the server's spawn pool, so the
 * client can show catch locations. Without the mod on the server the client simply hides that section.
 */
public class TeamAdvisorMain implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(SpawnRequest.TYPE, SpawnRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(SpawnInfo.TYPE, SpawnInfo.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SpawnRequest.TYPE, (payload, ctx) ->
                ctx.server().execute(() -> {
                    if (ServerPlayNetworking.canSend(ctx.player(), SpawnInfo.TYPE)) {
                        ServerPlayNetworking.send(ctx.player(), SpawnSummaries.get(payload.species()));
                    }
                }));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, rm, ok) -> SpawnSummaries.clear());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> SpawnSummaries.clear());
    }
}
