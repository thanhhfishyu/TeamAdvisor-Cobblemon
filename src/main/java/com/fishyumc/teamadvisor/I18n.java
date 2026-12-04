/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor;

import com.fishyumc.teamadvisor.config.AdvisorConfig;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The mod's own text lookup, so the window can be switched between Vietnamese and English
 * independently of the game language. Both files are read once, on first use.
 */
public final class I18n {
    public static final String VI = "vi_vn";
    public static final String EN = "en_us";

    private static final Map<String, Map<String, String>> TABLES = new HashMap<>();

    private I18n() {
    }

    /** The language in use: the player's choice, else the game language if it is Vietnamese, else English. */
    public static String current() {
        String chosen = AdvisorConfig.get().language;
        if (VI.equals(chosen) || EN.equals(chosen)) return chosen;
        String game = Minecraft.getInstance().getLanguageManager().getSelected();
        return game != null && game.startsWith("vi") ? VI : EN;
    }

    public static void set(String lang) {
        AdvisorConfig.get().language = lang;
        AdvisorConfig.save();
    }

    public static boolean has(String key) {
        return table(current()).containsKey(key) || table(EN).containsKey(key);
    }

    public static String str(String key, Object... args) {
        String pattern = table(current()).get(key);
        if (pattern == null) pattern = table(EN).getOrDefault(key, key);
        if (args.length == 0) return pattern;
        Object[] plain = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            plain[i] = args[i] instanceof Component c ? c.getString() : args[i];
        }
        try {
            return String.format(pattern, plain);
        } catch (Exception e) {
            return pattern;
        }
    }

    private static String gameLangLoaded;
    private static net.minecraft.locale.Language gameLang;

    /**
     * Translates a key from the game's own resources (moves, abilities, biomes) in the mod's selected language,
     * even when the game itself runs in another language.
     */
    public static String game(String key) {
        String want = current();
        String game = Minecraft.getInstance().getLanguageManager().getSelected();
        boolean same = game != null && (VI.equals(want) ? game.startsWith("vi") : game.equals(want));
        if (same) return Component.translatable(key).getString();
        if (!want.equals(gameLangLoaded)) {
            gameLangLoaded = want;
            try {
                java.util.List<String> chain = EN.equals(want) ? java.util.List.of(EN) : java.util.List.of(EN, want);
                gameLang = net.minecraft.client.resources.language.ClientLanguage.loadFrom(
                        Minecraft.getInstance().getResourceManager(), chain, false);
            } catch (Exception e) {
                gameLang = null;
            }
        }
        if (gameLang == null || !gameLang.has(key)) return Component.translatable(key).getString();
        return gameLang.getOrDefault(key);
    }

    public static Component tr(String key, Object... args) {
        return Component.literal(str(key, args));
    }

    private static Map<String, String> table(String lang) {
        return TABLES.computeIfAbsent(lang, I18n::load);
    }

    private static Map<String, String> load(String lang) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(TeamAdvisorClient.MOD_ID, "lang/" + lang + ".json");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
        if (res.isEmpty()) return Map.of();
        try (Reader r = res.get().openAsReader()) {
            Map<String, String> m = new Gson().fromJson(r, new TypeToken<Map<String, String>>() {}.getType());
            return m != null ? m : Map.of();
        } catch (Exception e) {
            return Map.of();
        }
    }
}
