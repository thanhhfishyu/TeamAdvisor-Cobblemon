/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.cobblemon.mod.common.api.abilities.PotentialAbility;
import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.pokemon.stats.Stat;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Everything the analysis needs about one Pokemon, either a real party member (its actual ability and
 * four moves) or a species/form from the Pokedex (all possible abilities and every move it can learn).
 */
public final class MonInfo {
    public record MoveData(String id, String type, String category, double power, int priority) {
        public boolean damaging() {
            return !"status".equals(category) && power > 0;
        }
    }

    public final Species species;
    public final FormData form;
    public final Component name;
    public final List<String> types;
    public final List<String> abilities;
    public final Map<String, MoveData> moves;
    public final boolean isPartyMember;
    public final int hp, atk, def, spa, spd, spe;
    public final Set<String> labels;

    private Set<Role> roles;

    private MonInfo(Species species, FormData form, Component name, List<String> types, List<String> abilities,
                    Map<String, MoveData> moves, boolean party, Map<? extends Stat, Integer> stats, Set<String> labels) {
        this.species = species;
        this.form = form;
        this.name = name;
        this.types = types;
        this.abilities = abilities;
        this.moves = moves;
        this.isPartyMember = party;
        this.hp = stats.getOrDefault(Stats.HP, 50);
        this.atk = stats.getOrDefault(Stats.ATTACK, 50);
        this.def = stats.getOrDefault(Stats.DEFENCE, 50);
        this.spa = stats.getOrDefault(Stats.SPECIAL_ATTACK, 50);
        this.spd = stats.getOrDefault(Stats.SPECIAL_DEFENCE, 50);
        this.spe = stats.getOrDefault(Stats.SPEED, 50);
        this.labels = labels;
    }

    public static MonInfo ofPokemon(Pokemon p) {
        FormData form = p.getForm();
        List<String> types = typeNames(p.getTypes());
        List<String> abilities = new ArrayList<>();
        if (p.getAbility() != null) abilities.add(p.getAbility().getName().toLowerCase(Locale.ROOT));
        Map<String, MoveData> moves = new HashMap<>();
        for (Move m : p.getMoveSet().getMoves()) addMove(moves, m.getTemplate());
        Set<String> labels = new HashSet<>(p.getSpecies().getLabels());
        labels.addAll(form.getLabels());
        return new MonInfo(p.getSpecies(), form, p.getDisplayName(false), types, abilities, moves, true,
                form.getBaseStats(), labels);
    }

    public static MonInfo ofForm(Species species, FormData form) {
        List<String> types = new ArrayList<>();
        types.add(form.getPrimaryType().getName().toLowerCase(Locale.ROOT));
        if (form.getSecondaryType() != null) types.add(form.getSecondaryType().getName().toLowerCase(Locale.ROOT));
        List<String> abilities = new ArrayList<>();
        for (PotentialAbility pa : form.getAbilities()) {
            String n = pa.getTemplate().getName().toLowerCase(Locale.ROOT);
            if (!abilities.contains(n)) abilities.add(n);
        }
        Map<String, MoveData> moves = new HashMap<>();
        try {
            Collection<MoveTemplate> all = form.getMoves().getAllLegalMoves();
            for (MoveTemplate t : all) addMove(moves, t);
        } catch (Exception ignored) {
        }
        Set<String> labels = new HashSet<>(species.getLabels());
        labels.addAll(form.getLabels());
        return new MonInfo(species, form, displayName(species, form), types, abilities, moves, false,
                form.getBaseStats(), labels);
    }

    public static Component displayName(Species species, FormData form) {
        Component base = species.getTranslatedName();
        String fn = form.getName();
        if (fn == null || fn.equalsIgnoreCase("normal") || form == species.getStandardForm()) return base;
        return Component.empty().append(base).append(" (" + fn + ")");
    }

    private static void addMove(Map<String, MoveData> moves, MoveTemplate t) {
        if (t == null) return;
        String cat = t.getDamageCategory() != null ? t.getDamageCategory().getName().toLowerCase(Locale.ROOT) : "status";
        moves.put(t.getName().toLowerCase(Locale.ROOT), new MoveData(t.getName().toLowerCase(Locale.ROOT),
                t.getElementalType().getName().toLowerCase(Locale.ROOT), cat, t.getPower(), t.getPriority()));
    }

    private static List<String> typeNames(Iterable<ElementalType> types) {
        List<String> out = new ArrayList<>();
        for (ElementalType t : types) out.add(t.getName().toLowerCase(Locale.ROOT));
        return out;
    }

    public boolean hasMove(String id) {
        return moves.containsKey(id);
    }

    public boolean hasAnyMove(Set<String> ids) {
        for (String id : ids) if (moves.containsKey(id)) return true;
        return false;
    }

    public String firstMove(Set<String> ids) {
        for (String id : ids) if (moves.containsKey(id)) return id;
        return null;
    }

    public boolean hasAbility(Set<String> ids) {
        for (String a : abilities) if (ids.contains(a)) return true;
        return false;
    }

    public int offense() {
        return Math.max(atk, spa);
    }

    public boolean physicalLeaning() {
        if (isPartyMember) {
            int phys = 0, spec = 0;
            for (MoveData m : moves.values()) {
                if (!m.damaging()) continue;
                if ("physical".equals(m.category)) phys++;
                else spec++;
            }
            if (phys != spec) return phys > spec;
        }
        return atk >= spa;
    }

    /** Types this Pokemon can hit with: its damaging moves for a party member, else its own types (STAB). */
    public Set<String> attackTypes() {
        Set<String> out = new HashSet<>();
        if (isPartyMember) {
            for (MoveData m : moves.values()) if (m.damaging()) out.add(m.type);
            if (!out.isEmpty()) return out;
        }
        out.addAll(types);
        return out;
    }

    /** Damage multiplier this Pokemon takes from an attacking type, using its known or best ability. */
    public double takes(String atkType) {
        if (isPartyMember) return TypeChart.against(atkType, types, abilities.isEmpty() ? null : abilities.get(0));
        return TypeChart.bestAgainst(atkType, types, abilities);
    }

    // Species labels are not always sent to clients on a dedicated server, so national dex numbers back them up.
    private static final Set<Integer> LEGENDARY_DEX = Set.of(144, 145, 146, 150, 151, 243, 244, 245, 249, 250, 251,
            377, 378, 379, 380, 381, 382, 383, 384, 385, 386, 480, 481, 482, 483, 484, 485, 486, 487, 488, 489, 490, 491,
            492, 493, 494, 638, 639, 640, 641, 642, 643, 644, 645, 646, 647, 648, 649, 716, 717, 718, 719, 720, 721, 772,
            773, 785, 786, 787, 788, 789, 790, 791, 792, 800, 801, 802, 807, 808, 809, 888, 889, 890, 891, 892, 893, 894,
            895, 896, 897, 898, 905, 1001, 1002, 1003, 1004, 1007, 1008, 1014, 1015, 1016, 1017, 1024, 1025);
    private static final Set<Integer> UB_PARADOX_DEX = Set.of(793, 794, 795, 796, 797, 798, 799, 803, 804, 805, 806,
            984, 985, 986, 987, 988, 989, 990, 991, 992, 993, 994, 995, 1005, 1006, 1009, 1010, 1020, 1021, 1022, 1023);

    public boolean isLegendaryOrMythical() {
        return labels.contains("legendary") || labels.contains("mythical") || labels.contains("restricted")
                || LEGENDARY_DEX.contains(species.getNationalPokedexNumber());
    }

    public boolean isUltraBeastOrParadox() {
        return labels.contains("ultra_beast") || labels.contains("ultrabeast") || labels.contains("paradox")
                || UB_PARADOX_DEX.contains(species.getNationalPokedexNumber());
    }

    public Set<Role> roles(boolean doubles) {
        if (roles == null) roles = Role.detect(this, doubles);
        return roles;
    }

    public void resetRoles() {
        roles = null;
    }

    public String key() {
        return species.getResourceIdentifier() + "/" + form.getName();
    }
}
