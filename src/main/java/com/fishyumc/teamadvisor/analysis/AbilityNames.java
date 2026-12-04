/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.cobblemon.mod.common.api.abilities.AbilityTemplate;
import com.cobblemon.mod.common.api.abilities.Abilities;
import net.minecraft.network.chat.Component;

/** Ability names as Cobblemon shows them. */
public final class AbilityNames {
    private AbilityNames() {
    }

    public static String of(String id) {
        try {
            AbilityTemplate t = Abilities.get(id);
            if (t != null) return com.fishyumc.teamadvisor.I18n.game(t.getDisplayName());
        } catch (Exception ignored) {
        }
        return id;
    }
}
