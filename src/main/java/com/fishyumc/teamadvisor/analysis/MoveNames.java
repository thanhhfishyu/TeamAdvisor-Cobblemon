/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.moves.Moves;

/** Move names as Cobblemon shows them. */
public final class MoveNames {
    private MoveNames() {
    }

    public static String of(String id) {
        if (id == null) return "";
        try {
            MoveTemplate t = Moves.getByName(id);
            if (t != null) {
                if (t.getDisplayName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc) {
                    return com.fishyumc.teamadvisor.I18n.game(tc.getKey());
                }
                return t.getDisplayName().getString();
            }
        } catch (Exception ignored) {
        }
        return id;
    }
}
