/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.gui;

import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import com.cobblemon.mod.common.pokemon.RenderablePokemon;
import com.fishyumc.teamadvisor.I18n;
import com.fishyumc.teamadvisor.SpawnCache;
import com.fishyumc.teamadvisor.analysis.AbilityNames;
import com.fishyumc.teamadvisor.analysis.MonInfo;
import com.fishyumc.teamadvisor.analysis.Role;
import com.fishyumc.teamadvisor.analysis.RoleNames;
import com.fishyumc.teamadvisor.net.SpawnInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Side panel with a rotating 3D model, types, abilities, base stats and catch locations.
 * Only one model is ever drawn, and only while a Pokemon is hovered or pinned.
 */
final class PreviewPanel {
    private static final int MODEL_H = 72;

    private MonInfo shown;
    private ModelWidget model;
    private int modelX, modelY, modelW;

    void render(GuiGraphics g, Font font, MonInfo mon, int x, int y, int w, int h, int mouseX, int mouseY, float delta,
                boolean pinned) {
        g.fill(x, y, x + w, y + h, AdvisorScreen.C_CARD);
        if (mon == null) {
            List<FormattedCharSequence> lines = font.split(I18n.tr("teamadvisor.preview.hint"), w - 12);
            int ly = y + h / 2 - lines.size() * 5;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, x + (w - font.width(l)) / 2, ly, AdvisorScreen.C_MUTED, false);
                ly += 10;
            }
            return;
        }
        if (mon != shown || model == null || modelX != x || modelY != y || modelW != w) {
            shown = mon;
            modelX = x;
            modelY = y;
            modelW = w;
            try {
                RenderablePokemon rp = new RenderablePokemon(mon.species, new HashSet<>(mon.form.getAspects()), ItemStack.EMPTY);
                model = new ModelWidget(x + 2, y + 2, w - 4, MODEL_H, rp, 2.0f, 325f, -2.0, false, false, 13);
            } catch (Exception e) {
                model = null;
            }
        }
        g.fill(x + 2, y + 2, x + w - 2, y + 2 + MODEL_H, 0xFF262B3D);
        if (model != null) {
            try {
                model.render(g, mouseX, mouseY, delta);
            } catch (Exception e) {
                model = null;
            }
        }
        g.drawString(font, I18n.tr(pinned ? "teamadvisor.preview.pinned" : "teamadvisor.preview.drag"),
                x + 5, y + MODEL_H - 8, AdvisorScreen.C_MUTED, false);

        int cy = y + MODEL_H + 6;
        g.drawString(font, mon.name, x + 5, cy, AdvisorScreen.C_TEXT, false);
        cy += 11;
        int cx = x + 5;
        for (String t : mon.types) cx += AdvisorScreen.typeChip(g, font, cx, cy, t) + 3;
        cy += 14;

        StringBuilder roles = new StringBuilder();
        int rn = 0;
        for (Role r : Role.ordered(mon.roles(false))) {
            if (rn++ == 3) break;
            if (roles.length() > 0) roles.append(" · ");
            roles.append(RoleNames.of(r));
        }
        cy = wrap(g, font, Component.literal(roles.toString()), x + 5, cy, w - 10, AdvisorScreen.C_ROLE);

        StringBuilder ab = new StringBuilder();
        for (String a : mon.abilities) {
            if (ab.length() > 0) ab.append(", ");
            ab.append(AbilityNames.of(a));
        }
        cy = wrap(g, font, I18n.tr("teamadvisor.preview.abilities", ab.toString()), x + 5, cy + 2, w - 10, AdvisorScreen.C_TEXT);

        String[] labels = {"hp", "atk", "def", "spa", "spd", "spe"};
        int[] vals = {mon.hp, mon.atk, mon.def, mon.spa, mon.spd, mon.spe};
        int colW = (w - 10) / 2;
        for (int i = 0; i < 6; i++) {
            int sx = x + 5 + (i % 2) * colW, sy = cy + 3 + (i / 2) * 10;
            g.drawString(font, I18n.tr("teamadvisor.stat." + labels[i]), sx, sy, AdvisorScreen.C_MUTED, false);
            String v = String.valueOf(vals[i]);
            g.drawString(font, v, sx + colW - 8 - font.width(v), sy, AdvisorScreen.C_TEXT, false);
        }
        cy += 36;

        // Catch locations (server side of the mod)
        if (!SpawnCache.serverSupported()) {
            wrap(g, font, I18n.tr("teamadvisor.spawn.no_server"), x + 5, cy, w - 10, AdvisorScreen.C_MUTED);
            return;
        }
        SpawnInfo info = SpawnCache.get(mon.species.getResourceIdentifier().toString());
        g.drawString(font, I18n.tr("teamadvisor.spawn.title"), x + 5, cy, AdvisorScreen.C_ROLE, false);
        cy += 11;
        if (info == null) {
            g.drawString(font, I18n.tr("teamadvisor.spawn.loading"), x + 5, cy, AdvisorScreen.C_MUTED, false);
            return;
        }
        if (info.entries().isEmpty()) {
            wrap(g, font, I18n.tr("teamadvisor.spawn.none"), x + 5, cy, w - 10, AdvisorScreen.C_MUTED);
            return;
        }
        int bottom = y + h - 3;
        g.enableScissor(x, y, x + w, bottom);
        int hidden = 0;
        int firstY = cy;
        for (SpawnInfo.Entry e : info.entries()) {
            Component line = Component.literal(describe(e, 2));
            int lh = font.split(line, w - 10).size() * 10;
            if (cy + lh > bottom) {
                line = Component.literal(describe(e, 1));
                lh = font.split(line, w - 10).size() * 10;
            }
            boolean first = cy == firstY;
            if (!first && cy + lh > bottom - 10) { hidden++; continue; }
            cy = wrap(g, font, line, x + 5, cy, w - 10, AdvisorScreen.C_TEXT) + 2;
        }
        if (hidden > 0 && cy + 9 <= bottom) g.drawString(font, I18n.tr("teamadvisor.spawn.hidden", hidden), x + 5, cy, AdvisorScreen.C_MUTED, false);
        g.disableScissor();
    }

    static String describe(SpawnInfo.Entry e, int maxBiomes) {
        StringBuilder sb = new StringBuilder("• ");
        sb.append(I18n.has("teamadvisor.bucket." + e.bucket()) ? I18n.str("teamadvisor.bucket." + e.bucket()) : e.bucket());
        if (!e.biomes().isEmpty()) {
            sb.append(" · ");
            int shownB = Math.min(maxBiomes, e.biomes().size());
            for (int i = 0; i < shownB; i++) {
                if (i > 0) sb.append(", ");
                sb.append(biomeName(e.biomes().get(i)));
            }
            if (e.biomeCount() > shownB) {
                sb.append(" ").append(I18n.str("teamadvisor.spawn.more", e.biomeCount() - shownB));
            }
        }
        if (!e.time().isEmpty() && !e.time().equals("any")) {
            String tk = "teamadvisor.time." + e.time();
            sb.append(" · ").append(I18n.has(tk) ? I18n.str(tk) : e.time());
        }
        if (!e.context().isEmpty() && !e.context().equals("grounded")) {
            String ck = "teamadvisor.context." + e.context();
            if (I18n.has(ck)) sb.append(" · ").append(I18n.str(ck));
        }
        if (e.maxLevel() > 0) sb.append(" · ").append(I18n.str("teamadvisor.spawn.level", e.minLevel(), e.maxLevel()));
        return sb.toString();
    }

    private static String biomeName(String id) {
        int c = id.indexOf(':');
        String key = "biome." + (c > 0 ? id.substring(0, c) + "." + id.substring(c + 1) : "minecraft." + id);
        String s = I18n.game(key);
        if (s.equals(key)) {
            String p = c > 0 ? id.substring(c + 1) : id;
            p = p.substring(p.lastIndexOf('/') + 1).replace('_', ' ');
            return p.isEmpty() ? id : Character.toUpperCase(p.charAt(0)) + p.substring(1).toLowerCase(Locale.ROOT);
        }
        return s;
    }

    static int wrap(GuiGraphics g, Font font, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence l : font.split(text, w)) {
            g.drawString(font, l, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** Drag inside the model area spins the model. */
    boolean drag(double mouseX, double mouseY, double dx) {
        if (model == null) return false;
        if (mouseX < modelX || mouseX > modelX + modelW || mouseY < modelY || mouseY > modelY + MODEL_H) return false;
        model.getRotationVector().y += (float) dx * 2.5f;
        return true;
    }
}
