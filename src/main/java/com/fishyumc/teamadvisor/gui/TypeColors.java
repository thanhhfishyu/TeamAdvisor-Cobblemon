/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.gui;

import java.util.Locale;
import java.util.Map;

/** Standard Pokemon type colours (ARGB) and a readable text colour for each chip. */
public final class TypeColors {
    private static final Map<String, Integer> BG = Map.ofEntries(
            Map.entry("normal", 0xFFA8A77A), Map.entry("fire", 0xFFEE8130), Map.entry("water", 0xFF6390F0),
            Map.entry("electric", 0xFFF7D02C), Map.entry("grass", 0xFF7AC74C), Map.entry("ice", 0xFF96D9D6),
            Map.entry("fighting", 0xFFC22E28), Map.entry("poison", 0xFFA33EA1), Map.entry("ground", 0xFFE2BF65),
            Map.entry("flying", 0xFFA98FF3), Map.entry("psychic", 0xFFF95587), Map.entry("bug", 0xFFA6B91A),
            Map.entry("rock", 0xFFB6A136), Map.entry("ghost", 0xFF735797), Map.entry("dragon", 0xFF6F35FC),
            Map.entry("dark", 0xFF705746), Map.entry("steel", 0xFFB7B7CE), Map.entry("fairy", 0xFFD685AD));

    private TypeColors() {
    }

    public static int background(String typeName) {
        return BG.getOrDefault(typeName.toLowerCase(Locale.ROOT), 0xFF68708A);
    }

    /** Dark text on light chips, white text on dark ones. */
    public static int text(String typeName) {
        int c = background(typeName);
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        double luminance = 0.299 * r + 0.587 * g + 0.114 * b;
        return luminance > 140 ? 0xFF15151F : 0xFFFFFFFF;
    }
}
