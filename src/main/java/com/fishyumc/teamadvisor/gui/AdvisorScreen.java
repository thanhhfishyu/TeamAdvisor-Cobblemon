/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.gui;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.fishyumc.teamadvisor.I18n;
import com.fishyumc.teamadvisor.analysis.Archetype;
import com.fishyumc.teamadvisor.analysis.Matchup;
import com.fishyumc.teamadvisor.analysis.MonInfo;
import com.fishyumc.teamadvisor.analysis.Role;
import com.fishyumc.teamadvisor.analysis.RoleNames;
import com.fishyumc.teamadvisor.analysis.Suggester;
import com.fishyumc.teamadvisor.analysis.TeamAnalysis;
import com.fishyumc.teamadvisor.analysis.TypeNames;
import com.fishyumc.teamadvisor.config.AdvisorConfig;
import com.fishyumc.teamadvisor.config.AdvisorConfig.BattleMode;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Team Advisor window. All analysis is computed when the window opens or a setting changes, never per frame.
 */
public class AdvisorScreen extends Screen {
    public enum Tab { ANALYSIS, SUGGEST, OPPONENT }

    static final int C_DIM = 0xB0000000;
    static final int C_PANEL = 0xF0131620;
    static final int C_CARD = 0xFF1D2130;
    static final int C_CARD_HI = 0xFF2A2F45;
    static final int C_ACCENT = 0xFFF2B93B;
    static final int C_ACCENT_TEXT = 0xFF1A1406;
    static final int C_TEXT = 0xFFEEF0F7;
    static final int C_MUTED = 0xFFA7ADC2;
    static final int C_ROLE = 0xFFFFD36B;
    static final int C_GOOD = 0xFF7EE2A0;
    static final int C_BAD = 0xFFFF9D8A;
    static final int C_WARN = 0xFFFFC27A;
    static final int C_GOOD_BG = 0xFF1F3B2A;
    static final int C_BAD_BG = 0xFF3B2226;
    static final int C_EVEN_BG = 0xFF262B3D;

    private static final int PREVIEW_W = 150;
    private static Tab lastTab = Tab.ANALYSIS;
    private static final List<MonInfo> OPPONENTS = new ArrayList<>();
    private static List<MonInfo> allForms;

    @Nullable
    private final Screen parent;
    private Tab tab = lastTab;
    private final List<MonInfo> team = new ArrayList<>();
    private TeamAnalysis analysis;
    private List<Suggester.Candidate> candidates;
    private List<Suggester.Suggestion> suggestions;
    private Matchup.Result matchup;

    private int px, py, pw, ph, cx0, cy0, cw, ch;
    private final int[] scroll = new int[3];
    private final int[] maxScroll = new int[3];
    private final List<Hit> hits = new ArrayList<>();
    private int clipX1, clipY1, clipX2, clipY2;
    private boolean clipping;

    private EditBox search;
    private final List<MonInfo> matches = new ArrayList<>();
    private final PreviewPanel preview = new PreviewPanel();
    private MonInfo hovered, pinned;
    private List<Component> tooltip;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public AdvisorScreen(@Nullable Screen parent) {
        super(Component.literal("Team Advisor"));
        this.parent = parent;
    }

    // ================================================================== lifecycle

    @Override
    protected void init() {
        pw = Math.min(width - 12, 520);
        ph = Math.min(height - 12, 320);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx0 = px + 10;
        cy0 = py + 56;
        cw = pw - 20;
        ch = ph - 62;
        snapshotTeam();
        recompute();
        search = new EditBox(font, cx0, cy0, 120, 16, I18n.tr("teamadvisor.opp.search"));
        search.setHint(I18n.tr("teamadvisor.opp.search"));
        search.setMaxLength(32);
        search.setResponder(this::updateMatches);
        addRenderableWidget(search);
    }

    private void snapshotTeam() {
        team.clear();
        for (Pokemon p : CobblemonClient.INSTANCE.getStorage().getParty().getSlots()) {
            if (p != null) team.add(MonInfo.ofPokemon(p));
        }
    }

    private void recompute() {
        AdvisorConfig cfg = AdvisorConfig.get();
        Archetype chosen = null;
        if (cfg.targetArchetype != null) {
            try {
                chosen = Archetype.valueOf(cfg.targetArchetype);
            } catch (Exception ignored) {
            }
        }
        analysis = new TeamAnalysis(team, cfg.battleMode == BattleMode.DOUBLES, chosen);
        suggestions = null;
        matchup = null;
    }

    private void invalidateCandidates() {
        candidates = null;
        suggestions = null;
        matchup = null;
    }

    private List<Suggester.Candidate> candidates() {
        if (candidates == null) candidates = Suggester.pokedexCandidates(team);
        return candidates;
    }

    @Override
    public void onClose() {
        lastTab = tab;
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ================================================================== rendering basics

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, C_DIM);
        g.fill(px, py, px + pw, py + ph, C_PANEL);
        g.renderOutline(px, py, pw, ph, C_CARD_HI);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        search.visible = tab == Tab.OPPONENT;
        if (tab != Tab.OPPONENT) search.setFocused(false);
        super.render(g, mouseX, mouseY, delta);
        hits.clear();
        hovered = null;
        tooltip = null;
        drawHeader(g, mouseX, mouseY);
        switch (tab) {
            case ANALYSIS -> drawAnalysis(g, mouseX, mouseY);
            case SUGGEST -> drawSuggest(g, mouseX, mouseY, delta);
            case OPPONENT -> drawOpponent(g, mouseX, mouseY, delta);
        }
        if (tooltip != null) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    static int typeChip(GuiGraphics g, Font font, int x, int y, String type) {
        String label = TypeNames.of(type);
        int w = font.width(label) + 6;
        g.fill(x, y, x + w, y + 11, TypeColors.background(type));
        g.drawString(font, label, x + 3, y + 2, TypeColors.text(type), false);
        return w;
    }

    private void addHit(int x, int y, int w, int h, Runnable action) {
        if (clipping) {
            int x1 = Math.max(x, clipX1), y1 = Math.max(y, clipY1), x2 = Math.min(x + w, clipX2), y2 = Math.min(y + h, clipY2);
            if (x2 <= x1 || y2 <= y1) return;
            hits.add(new Hit(x1, y1, x2 - x1, y2 - y1, action));
        } else {
            hits.add(new Hit(x, y, w, h, action));
        }
    }

    private boolean over(int mouseX, int mouseY, int x, int y, int w, int h) {
        if (clipping && (mouseX < clipX1 || mouseX >= clipX2 || mouseY < clipY1 || mouseY >= clipY2)) return false;
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void clip(GuiGraphics g, int x1, int y1, int x2, int y2) {
        g.enableScissor(x1, y1, x2, y2);
        clipX1 = x1;
        clipY1 = y1;
        clipX2 = x2;
        clipY2 = y2;
        clipping = true;
    }

    private void unclip(GuiGraphics g) {
        g.disableScissor();
        clipping = false;
    }

    private void pill(GuiGraphics g, int x, int y, int w, Component label, boolean selected, int mouseX, int mouseY,
                      Runnable action) {
        int h = 16;
        boolean hover = over(mouseX, mouseY, x, y, w, h);
        g.fill(x, y, x + w, y + h, selected ? C_ACCENT : (hover ? C_CARD_HI : C_CARD));
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + 4, selected ? C_ACCENT_TEXT : C_TEXT, false);
        addHit(x, y, w, h, action);
    }

    private int pillAuto(GuiGraphics g, int x, int y, Component label, boolean selected, int mouseX, int mouseY, Runnable action) {
        int w = font.width(label) + 12;
        pill(g, x, y, w, label, selected, mouseX, mouseY, action);
        return w;
    }

    private int wrap(GuiGraphics g, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence l : font.split(text, w)) {
            g.drawString(font, l, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** A Pokemon name that previews on hover and pins on click. */
    private void monName(GuiGraphics g, MonInfo m, int x, int y, int color, int mouseX, int mouseY) {
        int w = font.width(m.name);
        boolean over = over(mouseX, mouseY, x - 1, y - 1, w + 2, 10);
        if (over) hovered = m;
        g.drawString(font, m.name, x, y, over || m == pinned ? C_ACCENT : color, false);
        g.fill(x, y + 9, x + w, y + 10, m == pinned ? C_ACCENT : 0x55F2B93B);
        addHit(x - 1, y - 1, w + 2, 10, () -> pinned = pinned == m ? null : m);
    }

    // ================================================================== header

    private void drawHeader(GuiGraphics g, int mouseX, int mouseY) {
        int x = px + 10, y = py + 8;
        g.drawString(font, I18n.tr("teamadvisor.title"), x, y + 4, C_TEXT, false);

        String lang = I18n.current();
        Component vi = Component.literal("VI"), en = Component.literal("EN");
        int lw = font.width(vi) + 10;
        int lx = px + pw - 10 - lw * 2 - 2;
        pill(g, lx, y, lw, vi, I18n.VI.equals(lang), mouseX, mouseY, () -> { I18n.set(I18n.VI); recompute(); });
        pill(g, lx + lw + 2, y, lw, en, I18n.EN.equals(lang), mouseX, mouseY, () -> { I18n.set(I18n.EN); recompute(); });

        AdvisorConfig cfg = AdvisorConfig.get();
        Component singles = I18n.tr("teamadvisor.mode.singles");
        Component doubles = I18n.tr("teamadvisor.mode.doubles");
        int sw = font.width(singles) + 10, dw = font.width(doubles) + 10;
        int mx = lx - 10 - sw - dw - 2;
        pill(g, mx, y, sw, singles, cfg.battleMode == BattleMode.SINGLES, mouseX, mouseY, () -> setMode(BattleMode.SINGLES));
        pill(g, mx + sw + 2, y, dw, doubles, cfg.battleMode == BattleMode.DOUBLES, mouseX, mouseY, () -> setMode(BattleMode.DOUBLES));

        int ty = y + 20, tx = x;
        for (Tab t : Tab.values()) {
            tx += pillAuto(g, tx, ty, I18n.tr("teamadvisor.tab." + t.name().toLowerCase(Locale.ROOT)), tab == t,
                    mouseX, mouseY, () -> { tab = t; pinned = null; }) + 3;
        }
        Component sub = I18n.tr("teamadvisor.subtitle", team.size());
        g.drawString(font, sub, px + pw - 10 - font.width(sub), ty + 4, C_MUTED, false);
        g.fill(px + 10, ty + 21, px + pw - 10, ty + 22, C_CARD_HI);
    }

    private void setMode(BattleMode mode) {
        AdvisorConfig cfg = AdvisorConfig.get();
        if (cfg.battleMode != mode) {
            cfg.battleMode = mode;
            AdvisorConfig.save();
            recompute();
        }
    }

    private void cycleArchetype() {
        AdvisorConfig cfg = AdvisorConfig.get();
        Archetype[] all = Archetype.values();
        if (cfg.targetArchetype == null) cfg.targetArchetype = all[0].name();
        else {
            int i = Archetype.valueOf(cfg.targetArchetype).ordinal() + 1;
            cfg.targetArchetype = i >= all.length ? null : all[i].name();
        }
        AdvisorConfig.save();
        recompute();
    }

    private Component archetypeLabel() {
        AdvisorConfig cfg = AdvisorConfig.get();
        if (cfg.targetArchetype == null) {
            return I18n.tr("teamadvisor.archetype.auto", I18n.str(analysis.detected.key()));
        }
        return Component.literal(I18n.str(analysis.target.key()));
    }

    // ================================================================== tab 1: analysis

    private void drawAnalysis(GuiGraphics g, int mouseX, int mouseY) {
        int colW = Math.min(160, cw * 36 / 100);
        int x = cx0;
        g.drawString(font, I18n.tr("teamadvisor.section.team"), x, cy0, C_MUTED, false);
        int y = cy0 + 11;
        if (team.isEmpty()) g.drawString(font, I18n.tr("teamadvisor.team.empty"), x, y, C_TEXT, false);
        for (MonInfo m : team) {
            g.fill(x, y, x + colW, y + 28, C_CARD);
            monName(g, m, x + 4, y + 3, C_TEXT, mouseX, mouseY);
            Set<Role> roles = Role.ordered(m.roles(analysis.doubles));
            String role = roles.isEmpty() ? "" : RoleNames.of(roles.iterator().next());
            g.drawString(font, role, x + colW - 4 - font.width(role), y + 3, C_ROLE, false);
            int tx = x + 4;
            for (String t : m.types) tx += typeChip(g, font, tx, y + 14, t) + 3;
            if (over(mouseX, mouseY, x, y, colW, 28) && hovered == null) {
                List<Component> tip = new ArrayList<>();
                tip.add(m.name);
                StringBuilder sb = new StringBuilder();
                for (Role r : roles) sb.append(sb.length() > 0 ? ", " : "").append(RoleNames.of(r));
                tip.add(I18n.tr("teamadvisor.tip.roles", sb.toString()));
                tooltip = tip;
            }
            y += 30;
        }
        // Archetype box (click to change the target)
        int ay = Math.max(y + 2, cy0 + 11 + 30 * 6 + 2);
        if (ay + 30 <= cy0 + ch) {
            boolean hover = over(mouseX, mouseY, x, ay, colW, 30);
            g.fill(x, ay, x + colW, ay + 30, hover ? C_CARD_HI : C_CARD);
            g.drawString(font, I18n.tr("teamadvisor.archetype.title"), x + 4, ay + 4, C_MUTED, false);
            g.drawString(font, archetypeLabel(), x + 4, ay + 16, C_ACCENT, false);
            addHit(x, ay, colW, 30, this::cycleArchetype);
            if (hover) tooltip = List.of(I18n.tr("teamadvisor.archetype.tip"), I18n.tr(analysis.target.key() + ".desc"));
        }

        // Right column, scrollable
        int rx = x + colW + 10, rw = cx0 + cw - rx;
        clip(g, rx, cy0, rx + rw, cy0 + ch);
        int ry = cy0 - scroll[0];
        int start = ry;

        // Shared weaknesses
        ry = section(g, rx, ry, rw, "teamadvisor.section.weakness");
        if (analysis.weaknesses.isEmpty()) {
            ry = wrap(g, I18n.tr("teamadvisor.weak.none"), rx + 6, ry, rw - 12, C_GOOD);
        }
        int shown = 0;
        for (TeamAnalysis.Weakness w : analysis.weaknesses) {
            if (shown++ >= 4) break;
            int chipW = typeChip(g, font, rx + 6, ry, w.type());
            StringBuilder who = new StringBuilder();
            for (Component c : w.quad()) who.append(who.length() > 0 ? ", " : "").append(c.getString()).append(" ×4");
            for (Component c : w.weak()) who.append(who.length() > 0 ? ", " : "").append(c.getString());
            int color = w.count() >= 3 ? C_BAD : C_WARN;
            int ny = wrap(g, I18n.tr("teamadvisor.weak.line", w.count(), team.size(), who.toString()), rx + 12 + chipW, ry + 2,
                    rw - 18 - chipW, color);
            List<Component> cover = new ArrayList<>(w.immune());
            cover.addAll(w.resist());
            StringBuilder cv = new StringBuilder();
            for (Component c : cover) cv.append(cv.length() > 0 ? ", " : "").append(c.getString());
            Component second = cover.isEmpty() ? I18n.tr("teamadvisor.weak.nobody") : I18n.tr("teamadvisor.weak.covered", cv.toString());
            ry = wrap(g, second, rx + 12 + chipW, ny, rw - 18 - chipW, C_MUTED) + 3;
        }
        ry = endSection(g, rx, ry, rw);

        // Offensive coverage
        ry = section(g, rx, ry, rw, "teamadvisor.section.coverage");
        if (analysis.uncovered.isEmpty()) ry = wrap(g, I18n.tr("teamadvisor.cov.all"), rx + 6, ry, rw - 12, C_GOOD);
        else ry = wrap(g, I18n.tr("teamadvisor.cov.missing", Suggester.joinTypes(analysis.uncovered)), rx + 6, ry, rw - 12, C_WARN);
        ry = endSection(g, rx, ry, rw);

        // Roles
        ry = section(g, rx, ry, rw, "teamadvisor.section.roles");
        int half = (rw - 12) / 2, i = 0;
        for (Role r : Role.values()) {
            int cxr = rx + 6 + (i % 2) * half, cyr = ry + (i / 2) * 10;
            Integer need = analysis.missingRoles.get(r);
            int color = need != null ? C_BAD : C_TEXT;
            g.drawString(font, RoleNames.of(r), cxr, cyr, color, false);
            String n = String.valueOf(analysis.roleCounts.getOrDefault(r, 0));
            if (need != null) n = n + " (+" + need + ")";
            g.drawString(font, n, cxr + half - 8 - font.width(n), cyr, color, false);
            i++;
        }
        ry += ((Role.values().length + 1) / 2) * 10;
        ry = wrap(g, I18n.tr("teamadvisor.roles.target", I18n.str(analysis.target.key())), rx + 6, ry + 2, rw - 12, C_MUTED);
        ry = endSection(g, rx, ry, rw);

        // Golden rules
        ry = section(g, rx, ry, rw, "teamadvisor.section.rules");
        for (TeamAnalysis.Rule rule : analysis.rules) {
            Component line = Component.literal((rule.ok() ? "✔ " : "⚠ ") + I18n.str(rule.key(), rule.args()));
            ry = wrap(g, line, rx + 6, ry, rw - 12, rule.ok() ? C_GOOD : C_WARN) + 2;
        }
        ry = endSection(g, rx, ry, rw);

        // Next steps
        ry = section(g, rx, ry, rw, "teamadvisor.section.next");
        if (analysis.advice.isEmpty()) ry = wrap(g, I18n.tr("teamadvisor.advice.none"), rx + 6, ry, rw - 12, C_GOOD);
        for (TeamAnalysis.Advice a : analysis.advice) {
            ry = wrap(g, Component.literal("• " + I18n.str(a.key(), a.args())), rx + 6, ry, rw - 12, C_TEXT) + 1;
        }
        ry += 3;
        pillAuto(g, rx + 6, ry, I18n.tr("teamadvisor.next.button"), true, mouseX, mouseY, () -> tab = Tab.SUGGEST);
        ry += 18;
        ry = endSection(g, rx, ry, rw);
        unclip(g);
        maxScroll[0] = Math.max(0, ry - start - ch);
        scrollBar(g, rx + rw - 2, 0);
    }

    private int section(GuiGraphics g, int x, int y, int w, String titleKey) {
        g.fill(x, y, x + w, y + 14, C_CARD);
        g.drawString(font, I18n.tr(titleKey), x + 6, y + 4, C_ROLE, false);
        sectionStart = y;
        return y + 16;
    }

    private int sectionStart;

    private int endSection(GuiGraphics g, int x, int y, int w) {
        // background behind the body (drawn after text would cover it, so draw a thin frame instead)
        g.fill(x, sectionStart + 14, x + 1, y + 2, C_CARD);
        g.fill(x + w - 1, sectionStart + 14, x + w, y + 2, C_CARD);
        g.fill(x, y + 2, x + w, y + 3, C_CARD);
        return y + 8;
    }

    private void scrollBar(GuiGraphics g, int x, int idx) {
        if (maxScroll[idx] <= 0) return;
        int total = ch + maxScroll[idx];
        int barH = Math.max(12, ch * ch / total);
        int barY = cy0 + (ch - barH) * scroll[idx] / maxScroll[idx];
        g.fill(x, cy0, x + 2, cy0 + ch, 0x40FFFFFF);
        g.fill(x, barY, x + 2, barY + barH, C_ACCENT);
    }

    // ================================================================== tab 2: suggestions

    private void drawSuggest(GuiGraphics g, int mouseX, int mouseY, float delta) {
        AdvisorConfig cfg = AdvisorConfig.get();
        int fx = cx0;
        fx += pillAuto(g, fx, cy0, I18n.tr(cfg.onlyCaught ? "teamadvisor.filter.caught" : "teamadvisor.filter.seen"),
                false, mouseX, mouseY, () -> { cfg.onlyCaught = !cfg.onlyCaught; AdvisorConfig.save(); invalidateCandidates(); }) + 3;
        fx += pillAuto(g, fx, cy0, I18n.tr(cfg.hideLegendary ? "teamadvisor.filter.legend.hide" : "teamadvisor.filter.legend.show"),
                false, mouseX, mouseY, () -> { cfg.hideLegendary = !cfg.hideLegendary; AdvisorConfig.save(); invalidateCandidates(); }) + 3;
        fx += pillAuto(g, fx, cy0, I18n.tr(cfg.hideUltraBeastParadox ? "teamadvisor.filter.ub.hide" : "teamadvisor.filter.ub.show"),
                false, mouseX, mouseY, () -> { cfg.hideUltraBeastParadox = !cfg.hideUltraBeastParadox; AdvisorConfig.save(); invalidateCandidates(); }) + 3;
        Component target = I18n.tr("teamadvisor.filter.target", archetypeLabel().getString());
        int tw = font.width(target) + 12;
        int rowY = cy0;
        if (fx + tw > cx0 + cw) {
            fx = cx0;
            rowY += 18;
        }
        pill(g, fx, rowY, tw, target, false, mouseX, mouseY, this::cycleArchetype);

        int lx = cx0, ly = rowY + 20, lw = cw - PREVIEW_W - 8, lh = cy0 + ch - ly;
        int pvx = cx0 + cw - PREVIEW_W;
        if (team.isEmpty()) {
            wrap(g, I18n.tr("teamadvisor.suggest.noteam"), lx, ly + 4, lw, C_TEXT);
        } else {
            if (suggestions == null) suggestions = Suggester.suggest(analysis, candidates(), 12);
            clip(g, lx, ly, lx + lw, ly + lh);
            int y = ly - scroll[1], start = y;
            if (suggestions.isEmpty()) y = wrap(g, I18n.tr("teamadvisor.suggest.none"), lx + 4, y + 4, lw - 8, C_MUTED);
            for (Suggester.Suggestion s : suggestions) y = suggestionCard(g, s, lx, y, lw - 4, mouseX, mouseY) + 5;
            unclip(g);
            maxScroll[1] = Math.max(0, y - start - lh);
            int idx = 1;
            if (maxScroll[idx] > 0) {
                int total = lh + maxScroll[idx];
                int barH = Math.max(12, lh * lh / total);
                int barY = ly + (lh - barH) * scroll[idx] / maxScroll[idx];
                g.fill(lx + lw - 2, ly, lx + lw, ly + lh, 0x40FFFFFF);
                g.fill(lx + lw - 2, barY, lx + lw, barY + barH, C_ACCENT);
            }
        }
        preview.render(g, font, hovered != null ? hovered : pinned, pvx, ly, PREVIEW_W, lh, mouseX, mouseY, delta,
                hovered == null && pinned != null);
    }

    private int suggestionCard(GuiGraphics g, Suggester.Suggestion s, int x, int y, int w, int mouseX, int mouseY) {
        int top = y;
        int textX = x + 5;
        y += 4;
        monName(g, s.mon, textX, y, C_TEXT, mouseX, mouseY);
        int tx = textX + font.width(s.mon.name) + 6;
        for (String t : s.mon.types) tx += typeChip(g, font, tx, y - 1, t) + 3;
        String tag = s.inPc ? I18n.str("teamadvisor.tag.pc")
                : I18n.str(s.knowledge == Suggester.Knowledge.CAUGHT ? "teamadvisor.tag.caught" : "teamadvisor.tag.seen");
        int tagW = font.width(tag) + 8;
        g.fill(x + w - 4 - tagW, y - 1, x + w - 4, y + 10, s.inPc ? C_GOOD_BG : C_CARD_HI);
        g.drawString(font, tag, x + w - tagW, y + 1, s.inPc ? C_GOOD : C_MUTED, false);
        y += 13;
        StringBuilder roles = new StringBuilder();
        int nRoles = 0;
        for (Role r : Role.ordered(s.roles)) {
            if (nRoles++ >= 3) break;
            roles.append(roles.length() > 0 ? " · " : "").append(RoleNames.of(r));
        }
        y = wrap(g, Component.literal(roles.toString()), textX, y, w - 10, C_ROLE);
        for (Suggester.Line l : s.pros) {
            y = wrap(g, Component.literal("+ " + I18n.str(l.key(), l.args())), textX, y + 1, w - 10, C_GOOD);
        }
        for (int i = 0; i < Math.min(2, s.cons.size()); i++) {
            Suggester.Line l = s.cons.get(i);
            y = wrap(g, Component.literal("! " + I18n.str(l.key(), l.args())), textX, y + 1, w - 10, C_BAD);
        }
        y += 4;
        // card frame
        g.fill(x, top, x + 2, y, s.mon == pinned ? C_ACCENT : C_CARD_HI);
        g.fill(x, y, x + w, y + 1, C_CARD_HI);
        return y;
    }

    // ================================================================== tab 3: opponent

    private static List<MonInfo> allForms() {
        if (allForms == null) {
            allForms = new ArrayList<>();
            for (Species s : PokemonSpecies.getImplemented()) {
                allForms.add(Suggester.profile(s, s.getStandardForm()));
                for (FormData f : s.getForms()) {
                    String n = f.getName().toLowerCase(Locale.ROOT);
                    if (f == s.getStandardForm() || Suggester.battleOnlyForm(f)) continue;
                    allForms.add(Suggester.profile(s, f));
                }
            }
        }
        return allForms;
    }

    private void updateMatches(String q) {
        matches.clear();
        String query = q.trim().toLowerCase(Locale.ROOT);
        if (query.length() < 2) return;
        List<MonInfo> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (MonInfo m : allForms()) {
            String n = m.name.getString().toLowerCase(Locale.ROOT);
            String id = m.species.getName().toLowerCase(Locale.ROOT);
            if (n.startsWith(query) || id.startsWith(query)) starts.add(m);
            else if (n.contains(query)) contains.add(m);
        }
        for (MonInfo m : starts) if (matches.size() < 7) matches.add(m);
        for (MonInfo m : contains) if (matches.size() < 7) matches.add(m);
    }

    private void addOpponent(MonInfo m) {
        if (OPPONENTS.size() < 6 && !OPPONENTS.contains(m)) OPPONENTS.add(m);
        matchup = null;
        search.setValue("");
        matches.clear();
    }

    private void drawOpponent(GuiGraphics g, int mouseX, int mouseY, float delta) {
        search.setX(cx0);
        search.setY(cy0);
        int rowX = cx0 + search.getWidth() + 6, rowY = cy0, gridW = cw - PREVIEW_W - 8;
        if (OPPONENTS.isEmpty()) g.drawString(font, I18n.tr("teamadvisor.opp.hint"), rowX, rowY + 4, C_MUTED, false);
        for (MonInfo m : new ArrayList<>(OPPONENTS)) {
            Component label = Component.literal(m.name.getString() + " ✕");
            int w = font.width(label) + 10;
            if (rowX + w > cx0 + gridW) {
                rowX = cx0 + search.getWidth() + 6;
                rowY += 18;
            }
            boolean hover = over(mouseX, mouseY, rowX, rowY, w, 16);
            if (hover) hovered = m;
            g.fill(rowX, rowY, rowX + w, rowY + 16, hover ? C_BAD_BG : C_CARD_HI);
            g.drawString(font, label, rowX + 5, rowY + 4, C_TEXT, false);
            addHit(rowX, rowY, w, 16, () -> { OPPONENTS.remove(m); matchup = null; });
            rowX += w + 3;
        }

        int gy = Math.max(cy0 + 22, rowY + 22), gx = cx0;
        int areaH = cy0 + ch - gy;
        int pvx = cx0 + cw - PREVIEW_W;

        if (team.isEmpty()) {
            wrap(g, I18n.tr("teamadvisor.suggest.noteam"), gx, gy + 4, gridW, C_TEXT);
        } else if (!OPPONENTS.isEmpty()) {
            if (matchup == null) matchup = Matchup.analyse(team, OPPONENTS, analysis, candidates());
            clip(g, gx, gy, gx + gridW, gy + areaH);
            int y = gy - scroll[2], start = y;
            y = drawGrid(g, matchup, gx, y, gridW, mouseX, mouseY);
            y = drawTactics(g, matchup, gx, y + 6, gridW, mouseX, mouseY);
            unclip(g);
            maxScroll[2] = Math.max(0, y - start - areaH);
        }

        preview.render(g, font, hovered != null ? hovered : pinned, pvx, cy0 + 22, PREVIEW_W, ch - 22, mouseX, mouseY,
                delta, hovered == null && pinned != null);

        // Dropdown last so it sits on top
        if (search.visible && !matches.isEmpty()) {
            int dx = cx0, dy = cy0 + 17, dw = 170;
            g.fill(dx, dy, dx + dw, dy + matches.size() * 12 + 2, 0xFF0D0F19);
            g.renderOutline(dx, dy, dw, matches.size() * 12 + 2, C_CARD_HI);
            for (int i = 0; i < matches.size(); i++) {
                MonInfo m = matches.get(i);
                int ey = dy + 1 + i * 12;
                boolean hover = over(mouseX, mouseY, dx, ey, dw, 12);
                if (hover) {
                    hovered = m;
                    g.fill(dx + 1, ey, dx + dw - 1, ey + 12, C_CARD_HI);
                }
                g.drawString(font, m.name, dx + 4, ey + 2, hover ? C_ACCENT : C_TEXT, false);
                hits.add(0, new Hit(dx, ey, dw, 12, () -> addOpponent(m)));
            }
        }
    }

    private int drawGrid(GuiGraphics g, Matchup.Result r, int x, int y, int w, int mouseX, int mouseY) {
        int nameW = 66;
        int n = r.theirs().size();
        int cellW = Math.max(18, (w - nameW) / Math.max(1, n));
        g.drawString(font, I18n.tr("teamadvisor.opp.grid"), x, y, C_MUTED, false);
        String legend = "▲ " + I18n.str("teamadvisor.opp.good") + "  ● " + I18n.str("teamadvisor.opp.even") + "  ▼ " + I18n.str("teamadvisor.opp.bad");
        g.drawString(font, legend, x + w - font.width(legend), y, C_MUTED, false);
        y += 12;
        for (int j = 0; j < n; j++) {
            String nm = font.plainSubstrByWidth(r.theirs().get(j).name.getString(), cellW - 2);
            g.drawString(font, nm, x + nameW + j * cellW + (cellW - font.width(nm)) / 2, y, C_MUTED, false);
        }
        y += 11;
        for (int i = 0; i < r.mine().size(); i++) {
            MonInfo me = r.mine().get(i);
            g.drawString(font, font.plainSubstrByWidth(me.name.getString(), nameW - 4), x, y + 3, C_TEXT, false);
            for (int j = 0; j < n; j++) {
                Matchup.Cell c = r.cells()[i][j];
                int cx = x + nameW + j * cellW;
                int bg = switch (c.verdict()) { case GOOD -> C_GOOD_BG; case BAD -> C_BAD_BG; default -> C_EVEN_BG; };
                int fg = switch (c.verdict()) { case GOOD -> C_GOOD; case BAD -> C_BAD; default -> C_MUTED; };
                String sym = switch (c.verdict()) { case GOOD -> "▲"; case BAD -> "▼"; default -> "●"; };
                g.fill(cx + 1, y, cx + cellW - 1, y + 13, bg);
                g.drawString(font, sym, cx + (cellW - font.width(sym)) / 2, y + 3, fg, false);
                if (over(mouseX, mouseY, cx + 1, y, cellW - 2, 13)) tooltip = cellTooltip(me, r.theirs().get(j), c);
            }
            y += 15;
        }
        return y;
    }

    private List<Component> cellTooltip(MonInfo me, MonInfo them, Matchup.Cell c) {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.literal(me.name.getString() + "  vs  " + them.name.getString()));
        if (c.dealtType() != null) tip.add(I18n.tr("teamadvisor.tip.dealt", TypeNames.of(c.dealtType()), fmt(c.dealt())));
        if (c.takenType() != null) tip.add(I18n.tr("teamadvisor.tip.taken", TypeNames.of(c.takenType()), fmt(c.taken())));
        tip.add(I18n.tr(c.speedCmp() > 0 ? "teamadvisor.tip.faster" : c.speedCmp() < 0 ? "teamadvisor.tip.slower" : "teamadvisor.tip.tie",
                me.spe, them.spe));
        return tip;
    }

    private static String fmt(double x) {
        if (x == 0) return "×0";
        if (x == 0.25) return "×¼";
        if (x == 0.5) return "×½";
        return "×" + (x == Math.floor(x) ? String.valueOf((int) x) : String.valueOf(x));
    }

    private int drawTactics(GuiGraphics g, Matchup.Result r, int x, int y, int w, int mouseX, int mouseY) {
        if (r.dangerous() >= 0) {
            MonInfo d = r.theirs().get(r.dangerous());
            int bad = 0;
            for (int i = 0; i < r.mine().size(); i++) if (r.cells()[i][r.dangerous()].verdict() == Matchup.Verdict.BAD) bad++;
            y = wrap(g, I18n.tr("teamadvisor.opp.dangerous", d.name.getString(), bad, r.mine().size()), x, y, w, C_BAD) + 2;
        }
        if (r.lead() >= 0) {
            MonInfo l = r.mine().get(r.lead());
            int good = 0;
            for (int j = 0; j < r.theirs().size(); j++) if (r.cells()[r.lead()][j].verdict() == Matchup.Verdict.GOOD) good++;
            y = wrap(g, I18n.tr("teamadvisor.opp.lead", l.name.getString(), good, r.theirs().size()), x, y, w, C_GOOD) + 2;
        }
        StringBuilder keep = new StringBuilder();
        for (int j = 0; j < r.theirs().size(); j++) {
            int k = r.keepFor()[j];
            if (k < 0) continue;
            keep.append(keep.length() > 0 ? "; " : "").append(r.mine().get(k).name.getString()).append(" → ")
                    .append(r.theirs().get(j).name.getString());
        }
        if (keep.length() > 0) y = wrap(g, I18n.tr("teamadvisor.opp.keep", keep.toString()), x, y, w, C_TEXT) + 2;

        if (!r.counters().isEmpty()) {
            g.drawString(font, I18n.tr("teamadvisor.opp.counters"), x, y + 2, C_ROLE, false);
            y += 13;
            for (Suggester.Suggestion s : r.counters()) {
                monName(g, s.mon, x + 4, y, C_TEXT, mouseX, mouseY);
                Suggester.Line l = s.pros.get(0);
                String extra = " — " + I18n.str(l.key(), l.args());
                g.drawString(font, extra, x + 6 + font.width(s.mon.name), y, C_MUTED, false);
                y += 12;
            }
        }
        y = wrap(g, I18n.tr("teamadvisor.opp.disclaimer"), x, y + 4, w, C_MUTED);
        return y;
    }

    // ================================================================== input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Hit h : new ArrayList<>(hits)) {
                if (h.contains(mouseX, mouseY)) {
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int idx = tab.ordinal();
        scroll[idx] = Math.max(0, Math.min(maxScroll[idx], scroll[idx] - (int) (scrollY * 14)));
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (preview.drag(mouseX, mouseY, dx)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (tab == Tab.OPPONENT && search.isFocused() && keyCode == 257 && !matches.isEmpty()) {
            addOpponent(matches.get(0));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
