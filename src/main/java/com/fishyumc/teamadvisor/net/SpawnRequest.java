/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client asks the server where a species spawns. */
public record SpawnRequest(String species) implements CustomPacketPayload {
    public static final Type<SpawnRequest> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("teamadvisor", "spawn_request"));
    public static final StreamCodec<FriendlyByteBuf, SpawnRequest> CODEC = StreamCodec.of(
            (buf, v) -> buf.writeUtf(v.species, 128),
            buf -> new SpawnRequest(buf.readUtf(128)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
