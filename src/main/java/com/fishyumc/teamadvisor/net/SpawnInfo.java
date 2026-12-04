/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Server's short summary of where a species spawns (at most a few entries, a few biomes each). */
public record SpawnInfo(String species, List<Entry> entries) implements CustomPacketPayload {
    public record Entry(String bucket, String context, String time, List<String> biomes, int biomeCount,
                        int minLevel, int maxLevel) {
    }

    public static final Type<SpawnInfo> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("teamadvisor", "spawn_info"));

    public static final StreamCodec<FriendlyByteBuf, SpawnInfo> CODEC = StreamCodec.of(SpawnInfo::write, SpawnInfo::read);

    private static void write(FriendlyByteBuf buf, SpawnInfo v) {
        buf.writeUtf(v.species, 128);
        buf.writeVarInt(v.entries.size());
        for (Entry e : v.entries) {
            buf.writeUtf(e.bucket, 64);
            buf.writeUtf(e.context, 64);
            buf.writeUtf(e.time, 64);
            buf.writeVarInt(e.biomes.size());
            for (String b : e.biomes) buf.writeUtf(b, 128);
            buf.writeVarInt(e.biomeCount);
            buf.writeVarInt(e.minLevel);
            buf.writeVarInt(e.maxLevel);
        }
    }

    private static SpawnInfo read(FriendlyByteBuf buf) {
        String species = buf.readUtf(128);
        int n = Math.min(buf.readVarInt(), 16);
        List<Entry> entries = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String bucket = buf.readUtf(64), context = buf.readUtf(64), time = buf.readUtf(64);
            int nb = Math.min(buf.readVarInt(), 16);
            List<String> biomes = new ArrayList<>(nb);
            for (int k = 0; k < nb; k++) biomes.add(buf.readUtf(128));
            entries.add(new Entry(bucket, context, time, biomes, buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        }
        return new SpawnInfo(species, entries);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
