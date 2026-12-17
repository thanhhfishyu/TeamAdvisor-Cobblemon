/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Standard type chart (generation 6+) plus the abilities that change what a Pokemon takes. */
public final class TypeChart {
    public static final List<String> TYPES = List.of(
            "normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground",
            "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy");

    private static final double[][] CHART = new double[18][18];

    static {
        for (double[] row : CHART) java.util.Arrays.fill(row, 1.0);
        set("normal", 0.5, "rock", "steel");
        set("normal", 0, "ghost");
        set("fire", 2, "grass", "ice", "bug", "steel");
        set("fire", 0.5, "fire", "water", "rock", "dragon");
        set("water", 2, "fire", "ground", "rock");
        set("water", 0.5, "water", "grass", "dragon");
        set("electric", 2, "water", "flying");
        set("electric", 0.5, "electric", "grass", "dragon");
        set("electric", 0, "ground");
        set("grass", 2, "water", "ground", "rock");
        set("grass", 0.5, "fire", "grass", "poison", "flying", "bug", "dragon", "steel");
        set("ice", 2, "grass", "ground", "flying", "dragon");
        set("ice", 0.5, "fire", "water", "ice", "steel");
        set("fighting", 2, "normal", "ice", "rock", "dark", "steel");
        set("fighting", 0.5, "poison", "flying", "psychic", "bug", "fairy");
        set("fighting", 0, "ghost");
        set("poison", 2, "grass", "fairy");
        set("poison", 0.5, "poison", "ground", "rock", "ghost");
        set("poison", 0, "steel");
        set("ground", 2, "fire", "electric", "poison", "rock", "steel");
        set("ground", 0.5, "grass", "bug");
        set("ground", 0, "flying");
        set("flying", 2, "grass", "fighting", "bug");
        set("flying", 0.5, "electric", "rock", "steel");
        set("psychic", 2, "fighting", "poison");
        set("psychic", 0.5, "psychic", "steel");
        set("psychic", 0, "dark");
        set("bug", 2, "grass", "psychic", "dark");
        set("bug", 0.5, "fire", "fighting", "poison", "flying", "ghost", "steel", "fairy");
        set("rock", 2, "fire", "ice", "flying", "bug");
        set("rock", 0.5, "fighting", "ground", "steel");
        set("ghost", 2, "psychic", "ghost");
        set("ghost", 0.5, "dark");
        set("ghost", 0, "normal");
        set("dragon", 2, "dragon");
        set("dragon", 0.5, "steel");
        set("dragon", 0, "fairy");
        set("dark", 2, "psychic", "ghost");
        set("dark", 0.5, "fighting", "dark", "fairy");
        set("steel", 2, "ice", "rock", "fairy");
        set("steel", 0.5, "fire", "water", "electric", "steel");
        set("fairy", 2, "fighting", "dragon", "dark");
        set("fairy", 0.5, "fire", "poison", "steel");
    }

    /** Abilities that make a Pokemon immune to a type. */
    public static final Map<String, String> IMMUNITY_ABILITIES = Map.ofEntries(
            Map.entry("levitate", "ground"), Map.entry("eartheater", "ground"),
            Map.entry("flashfire", "fire"), Map.entry("wellbakedbody", "fire"),
            Map.entry("waterabsorb", "water"), Map.entry("stormdrain", "water"), Map.entry("dryskin", "water"),
            Map.entry("voltabsorb", "electric"), Map.entry("lightningrod", "electric"), Map.entry("motordrive", "electric"),
            Map.entry("sapsipper", "grass"));

    private TypeChart() {
    }

    private static void set(String atk, double v, String... defs) {
        int a = index(atk);
        for (String d : defs) CHART[a][index(d)] = v;
    }

    public static int index(String type) {
        return TYPES.indexOf(type.toLowerCase(Locale.ROOT));
    }

    public static double single(String atk, String def) {
        int a = index(atk), d = index(def);
        if (a < 0 || d < 0) return 1.0;
        return CHART[a][d];
    }

    /** Damage multiplier of an attacking type on a Pokemon with these types (no ability). */
    public static double against(String atk, List<String> defTypes) {
        double m = 1.0;
        for (String d : defTypes) m *= single(atk, d);
        return m;
    }

    /** Damage multiplier including the effect of one ability. */
    public static double against(String atk, List<String> defTypes, String ability) {
        double m = against(atk, defTypes);
        if (ability == null) return m;
        atk = atk.toLowerCase(Locale.ROOT);
        String a = ability.toLowerCase(Locale.ROOT);
        String immune = IMMUNITY_ABILITIES.get(a);
        if (immune != null && immune.equals(atk)) return 0;
        switch (a) {
            case "thickfat" -> { if (atk.equals("fire") || atk.equals("ice")) m *= 0.5; }
            case "heatproof", "waterbubble" -> { if (atk.equals("fire")) m *= 0.5; }
            case "purifyingsalt" -> { if (atk.equals("ghost")) m *= 0.5; }
            case "fluffy" -> { if (atk.equals("fire")) m *= 2; }
            case "wonderguard" -> { if (m <= 1) return 0; }
            default -> { }
        }
        return m;
    }

    /** Best (lowest) multiplier among several possible abilities, and which ability gives it. */
    public static double bestAgainst(String atk, List<String> defTypes, List<String> abilities) {
        double best = against(atk, defTypes);
        for (String ab : abilities) best = Math.min(best, against(atk, defTypes, ab));
        return best;
    }

    public static String abilityGivingImmunity(String atk, List<String> abilities) {
        atk = atk.toLowerCase(Locale.ROOT);
        for (String ab : abilities) {
            if (atk.equals(IMMUNITY_ABILITIES.get(ab.toLowerCase(Locale.ROOT)))) return ab;
        }
        return null;
    }
}
