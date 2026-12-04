/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor;

import com.fishyumc.teamadvisor.net.SpawnInfo;
import com.fishyumc.teamadvisor.net.SpawnRequest;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client cache of spawn summaries; each species is asked for at most once per connection. */
public final class SpawnCache {
    private static final Map<String, SpawnInfo> DATA = new HashMap<>();
    private static final Set<String> PENDING = new HashSet<>();

    private SpawnCache() {
    }

    public static boolean serverSupported() {
        try {
            return ClientPlayNetworking.canSend(SpawnRequest.TYPE);
        } catch (Exception e) {
            return false;
        }
    }

    /** The summary if known; otherwise sends one request and returns null. */
    public static SpawnInfo get(String speciesId) {
        SpawnInfo info = DATA.get(speciesId);
        if (info == null && serverSupported() && PENDING.add(speciesId)) {
            ClientPlayNetworking.send(new SpawnRequest(speciesId));
        }
        return info;
    }

    static void put(SpawnInfo info) {
        DATA.put(info.species(), info);
        PENDING.remove(info.species());
    }

    static void clear() {
        DATA.clear();
        PENDING.clear();
    }
}
