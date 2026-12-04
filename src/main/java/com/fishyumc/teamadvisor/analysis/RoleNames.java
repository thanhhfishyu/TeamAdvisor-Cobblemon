/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.fishyumc.teamadvisor.I18n;

/** Role names in the mod's selected language. */
public final class RoleNames {
    private RoleNames() {
    }

    public static String of(Role role) {
        return I18n.str(role.key());
    }
}
