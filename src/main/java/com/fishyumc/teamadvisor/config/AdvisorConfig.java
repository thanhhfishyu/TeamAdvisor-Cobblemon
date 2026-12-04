/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Small user settings file: config/teamadvisor.json. Read once at start, written only when a setting changes. */
public final class AdvisorConfig {
    public enum BattleMode { SINGLES, DOUBLES }

    public BattleMode battleMode = BattleMode.SINGLES;
    public boolean onlyCaught = false;
    public boolean hideLegendary = true;
    public boolean hideUltraBeastParadox = false;
    /** "vi_vn", "en_us", or null to follow the game language. */
    public String language = null;
    /** Archetype name to aim for, or null to use the detected one. */
    public String targetArchetype = null;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("teamadvisor.json");
    private static AdvisorConfig instance = new AdvisorConfig();

    public static AdvisorConfig get() {
        return instance;
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }
        try (Reader r = Files.newBufferedReader(FILE)) {
            AdvisorConfig read = GSON.fromJson(r, AdvisorConfig.class);
            if (read != null) {
                if (read.battleMode == null) read.battleMode = BattleMode.SINGLES;
                instance = read;
            }
        } catch (Exception e) {
            instance = new AdvisorConfig();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                GSON.toJson(instance, w);
            }
        } catch (IOException ignored) {
        }
    }
}
