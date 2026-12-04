/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.server;

import com.cobblemon.mod.common.api.spawning.CobblemonSpawnPools;
import com.cobblemon.mod.common.api.spawning.TimeRange;
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition;
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.fishyumc.teamadvisor.net.SpawnInfo;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Builds (and caches until the next data reload) a short spawn summary per species from the spawn pool. */
public final class SpawnSummaries {
    private static final Map<String, SpawnInfo> CACHE = new ConcurrentHashMap<>();
    private static final List<String> BUCKET_ORDER = List.of("common", "uncommon", "rare", "ultra-rare");

    private SpawnSummaries() {
    }

    public static void clear() {
        CACHE.clear();
    }

    public static SpawnInfo get(String speciesId) {
        return CACHE.computeIfAbsent(speciesId, SpawnSummaries::build);
    }

    private static SpawnInfo build(String speciesId) {
        String path = speciesId.contains(":") ? speciesId.substring(speciesId.indexOf(':') + 1) : speciesId;
        List<SpawnDetail> matches = new ArrayList<>();
        try {
            for (SpawnDetail d : CobblemonSpawnPools.WORLD_SPAWN_POOL.getDetails()) {
                if (!(d instanceof PokemonSpawnDetail pd)) continue;
                String sp = pd.getPokemon().getSpecies();
                if (sp == null) continue;
                String s = sp.toLowerCase(Locale.ROOT);
                if (s.contains(":")) s = s.substring(s.indexOf(':') + 1);
                if (s.equals(path)) matches.add(d);
            }
        } catch (Exception ignored) {
        }
        matches.sort((a, b) -> {
            int c = Integer.compare(bucketRank(a.getBucket()), bucketRank(b.getBucket()));
            return c != 0 ? c : Float.compare(b.getWeight(), a.getWeight());
        });
        List<SpawnInfo.Entry> entries = new ArrayList<>();
        for (SpawnDetail d : matches) {
            if (entries.size() >= 5) break;
            PokemonSpawnDetail pd = (PokemonSpawnDetail) d;
            List<String> biomes = new ArrayList<>();
            int count = 0;
            try {
                List<String> all = new ArrayList<>();
                for (ResourceLocation b : d.getValidBiomes()) all.add(b.toString());
                all.sort(String::compareTo);
                count = all.size();
                biomes.addAll(all.subList(0, Math.min(4, all.size())));
            } catch (Exception ignored) {
            }
            int min = 0, max = 0;
            try {
                min = pd.getLevelRange().getFirst();
                max = pd.getLevelRange().getLast();
            } catch (Exception ignored) {
            }
            String context = d.getSpawnablePositionType() != null ? d.getSpawnablePositionType().getName() : "";
            entries.add(new SpawnInfo.Entry(d.getBucket() == null ? "" : d.getBucket(), context, timeName(d),
                    biomes, count, min, max));
        }
        return new SpawnInfo(speciesId, entries);
    }

    private static int bucketRank(String b) {
        int i = b == null ? -1 : BUCKET_ORDER.indexOf(b.toLowerCase(Locale.ROOT));
        return i < 0 ? 9 : i;
    }

    private static String timeName(SpawnDetail d) {
        try {
            for (SpawningCondition<?> c : d.getConditions()) {
                TimeRange tr = c.getTimeRange();
                if (tr == null) continue;
                for (Map.Entry<String, TimeRange> e : TimeRange.Companion.getTimeRanges().entrySet()) {
                    if (e.getValue().equals(tr)) return e.getKey();
                }
                return "custom";
            }
        } catch (Exception ignored) {
        }
        return "";
    }
}
