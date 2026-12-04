/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.fishyumc.teamadvisor.I18n;

/** Type names in the mod's selected language. */
public final class TypeNames {
    private TypeNames() {
    }

    public static String of(String type) {
        return I18n.str("teamadvisor.type." + type);
    }
}
