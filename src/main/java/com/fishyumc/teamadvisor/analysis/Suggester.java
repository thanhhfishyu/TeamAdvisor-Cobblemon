/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress;
import com.cobblemon.mod.common.api.pokedex.SpeciesDexRecord;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.storage.ClientBox;
import com.cobblemon.mod.common.client.storage.ClientPC;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.fishyumc.teamadvisor.config.AdvisorConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Ranks Pokemon from the player's Pokedex by how much they would help a team. */
public final class Suggester {
    public enum Knowledge { SEEN, CAUGHT }

    public record Line(String key, Object[] args) {
    }

    public static final class Suggestion {
        public final MonInfo mon;
        public final double score;
        public final List<Line> pros;
        public final List<Line> cons;
        public final Set<Role> roles;
        public final Knowledge knowledge;
        public final boolean inPc;

        Suggestion(MonInfo mon, double score, List<Line> pros, List<Line> cons, Set<Role> roles, Knowledge k, boolean inPc) {
            this.mon = mon;
            this.score = score;
            this.pros = pros;
            this.cons = cons;
            this.roles = roles;
            this.knowledge = k;
            this.inPc = inPc;
        }
    }

    public record Candidate(MonInfo mon, Knowledge knowledge) {
    }

    /** Species/form profiles are static for a session, so they are built once and reused. */
    private static final Map<String, MonInfo> FORM_CACHE = new HashMap<>();

    private Suggester() {
    }

    // Forms that only exist mid-battle (Cobblemon 1.8 has no public flag for this).
    private static final Set<String> BATTLE_ONLY_NAMES = Set.of("ultra", "zen", "galar-zen", "blade", "school",
            "busted", "hangry", "sunshine", "sunny", "rainy", "snowy", "complete", "hero", "noice", "crowned-shield-battle");

    public static boolean battleOnlyForm(FormData f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        return n.contains("mega") || n.contains("gmax") || n.contains("primal") || n.contains("eternamax")
                || n.contains("totem") || n.contains("terastal") || n.contains("stellar") || BATTLE_ONLY_NAMES.contains(n);
    }

    public static MonInfo profile(Species s, FormData f) {
        String key = s.getResourceIdentifier() + "/" + f.getName();
        return FORM_CACHE.computeIfAbsent(key, k -> MonInfo.ofForm(s, f));
    }

    /** All forms of every species the player has seen or caught, filtered by the current settings. */
    public static List<Candidate> pokedexCandidates(List<MonInfo> team) {
        AdvisorConfig cfg = AdvisorConfig.get();
        Set<ResourceLocation> onTeam = new HashSet<>();
        for (MonInfo m : team) onTeam.add(m.species.getResourceIdentifier());
        List<Candidate> out = new ArrayList<>();
        Map<ResourceLocation, SpeciesDexRecord> records;
        try {
            records = CobblemonClient.INSTANCE.getClientPokedexData().getSpeciesRecords();
        } catch (Exception e) {
            return out;
        }
        for (Map.Entry<ResourceLocation, SpeciesDexRecord> e : records.entrySet()) {
            PokedexEntryProgress p = e.getValue().getKnowledge();
            if (p == PokedexEntryProgress.UNREGISTERED) continue;
            Knowledge k = p == PokedexEntryProgress.OWNED ? Knowledge.CAUGHT : Knowledge.SEEN;
            if (cfg.onlyCaught && k != Knowledge.CAUGHT) continue;
            if (onTeam.contains(e.getKey())) continue;
            Species s = PokemonSpecies.getByIdentifier(e.getKey());
            if (s == null || !s.getImplemented()) continue;
            List<FormData> forms = new ArrayList<>();
            forms.add(s.getStandardForm());
            for (FormData f : s.getForms()) if (f != s.getStandardForm() && !battleOnlyForm(f)) forms.add(f);
            for (FormData f : forms) {
                MonInfo m = profile(s, f);
                if (cfg.hideLegendary && m.isLegendaryOrMythical()) continue;
                if (cfg.hideUltraBeastParadox && m.isUltraBeastOrParadox()) continue;
                out.add(new Candidate(m, k));
            }
        }
        return out;
    }

    /** Species the player owns in a PC box (only known once the PC has been opened this session). */
    public static Set<ResourceLocation> speciesInPc() {
        Set<ResourceLocation> out = new HashSet<>();
        try {
            for (ClientPC pc : CobblemonClient.INSTANCE.getStorage().getPcStores().values()) {
                for (ClientBox box : pc.getBoxes()) {
                    for (Pokemon p : box) if (p != null) out.add(p.getSpecies().getResourceIdentifier());
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<Suggestion> suggest(TeamAnalysis a, List<Candidate> candidates, int limit) {
        Set<ResourceLocation> pc = speciesInPc();
        List<Suggestion> out = new ArrayList<>();
        Set<String> shared = a.sharedWeakTypes();
        Map<String, Integer> weakCount = new HashMap<>();
        for (TeamAnalysis.Weakness w : a.weaknesses) weakCount.put(w.type(), w.count());

        for (Candidate c : candidates) {
            MonInfo m = c.mon();
            double score = 0;
            List<Line> pros = new ArrayList<>();
            List<Line> cons = new ArrayList<>();

            // 1. Patches shared weaknesses
            List<String> resisted = new ArrayList<>();
            for (String t : shared) {
                double x = m.takes(t);
                int n = weakCount.getOrDefault(t, 2);
                if (x == 0) {
                    score += 2.0 + n;
                    String ab = TypeChart.against(t, m.types) == 0 ? null : TypeChart.abilityGivingImmunity(t, m.abilities);
                    if (ab != null) pros.add(new Line("teamadvisor.pro.immune_ability", new Object[]{TypeNames.of(t), AbilityNames.of(ab), n}));
                    else pros.add(new Line("teamadvisor.pro.immune", new Object[]{TypeNames.of(t), n}));
                } else if (x < 1) {
                    score += 1.0 + n * 0.75;
                    resisted.add(t);
                }
            }
            if (!resisted.isEmpty()) {
                pros.add(new Line("teamadvisor.pro.resist", new Object[]{joinTypes(resisted)}));
            }

            // 2. Risk: weaknesses that overlap the team's (kept, but shown and weighed)
            for (String t : TypeChart.TYPES) {
                double x = m.takes(t);
                if (x <= 1) continue;
                int n = weakCount.getOrDefault(t, 0);
                if (n > 0) {
                    score -= (x >= 4 ? 2.5 : 1.5) + n * 0.5;
                    cons.add(new Line(x >= 4 ? "teamadvisor.con.overlap4" : "teamadvisor.con.overlap",
                            new Object[]{TypeNames.of(t), n}));
                } else if (x >= 4) {
                    score -= 0.75;
                    cons.add(new Line("teamadvisor.con.quad", new Object[]{TypeNames.of(t)}));
                }
            }

            // 3. Offensive coverage the team is missing (own types = reliable STAB)
            List<String> covers = new ArrayList<>();
            for (String def : a.uncovered) {
                for (String at : m.types) {
                    if (TypeChart.single(at, def) > 1) {
                        covers.add(def);
                        break;
                    }
                }
            }
            if (!covers.isEmpty()) {
                score += 1.2 * covers.size();
                pros.add(new Line("teamadvisor.pro.coverage", new Object[]{joinTypes(covers)}));
            }

            // 4. Fills roles the target archetype is missing
            Set<Role> roles = m.roles(a.doubles);
            for (Map.Entry<Role, Integer> need : a.missingRoles.entrySet()) {
                if (roles.contains(need.getKey())) {
                    score += 2.5;
                    String detail = roleDetail(m, need.getKey());
                    pros.add(new Line(detail != null ? "teamadvisor.pro.role_move" : "teamadvisor.pro.role",
                            new Object[]{RoleNames.of(need.getKey()), detail != null ? detail : ""}));
                }
            }

            // 5. Completes a type core
            for (String[] core : TeamAnalysis.CORES) {
                int have = 0;
                String missing = null;
                for (String t : core) {
                    if (a.teamHasType(t)) have++;
                    else missing = t;
                }
                if (have == 2 && missing != null && m.types.contains(missing)) {
                    score += 2;
                    pros.add(new Line("teamadvisor.pro.core", new Object[]{TeamAnalysis.typeList(core)}));
                }
            }

            // Archetype-specific abilities
            if (a.target == Archetype.WEATHER && (Archetype.isWeatherSetter(m) || Archetype.isWeatherAbuser(m))) {
                score += 2;
                pros.add(new Line("teamadvisor.pro.weather", new Object[]{AbilityNames.of(firstAbility(m, Archetype.WEATHER_SETTERS, Archetype.WEATHER_ABUSERS))}));
            }
            if (a.target == Archetype.TRICK_ROOM && m.spe <= 60 && m.offense() >= 100) {
                score += 2;
                pros.add(new Line("teamadvisor.pro.trickroom", new Object[0]));
            }
            if (a.doubles && m.hasAbility(Set.of("intimidate"))) {
                score += 1;
                pros.add(new Line("teamadvisor.pro.intimidate", new Object[0]));
            }

            // Not fully evolved: usually much weaker than its final form
            try {
                if (!m.form.getEvolutions().isEmpty()) {
                    score -= 3;
                    cons.add(0, new Line("teamadvisor.con.nfe", new Object[0]));
                }
            } catch (Exception ignored) {
            }

            if (pros.isEmpty()) continue;
            boolean inPc = pc.contains(m.species.getResourceIdentifier());
            if (inPc) score += 0.5;
            else if (c.knowledge() == Knowledge.CAUGHT) score += 0.25;
            out.add(new Suggestion(m, score, pros, cons, roles, c.knowledge(), inPc));
        }
        out.sort((x, y) -> Double.compare(y.score, x.score));
        // Keep one entry per species (its best form)
        List<Suggestion> unique = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (Suggestion s : out) {
            if (seen.add(s.mon.species.getResourceIdentifier())) unique.add(s);
            if (unique.size() >= limit) break;
        }
        return unique;
    }

    private static String firstAbility(MonInfo m, Set<String> a, Set<String> b) {
        for (String ab : m.abilities) if (a.contains(ab) || b.contains(ab)) return ab;
        return m.abilities.isEmpty() ? "" : m.abilities.get(0);
    }

    /** A move that shows why a Pokemon fits a role, e.g. Stealth Rock for a lead. */
    public static String roleDetail(MonInfo m, Role r) {
        String id = switch (r) {
            case LEAD -> first(m, Role.HAZARDS, Role.SCREENS);
            case PIVOT -> first(m, Role.PIVOT_MOVES);
            case WALL -> first(m, Role.RECOVERY, Role.STATUS);
            case SWEEPER -> first(m, Role.SETUP);
            case REVENGE -> first(m, Role.PRIORITY);
            case SUPPORT -> first(m, Role.CLERIC, Role.DOUBLES_SUPPORT);
            default -> null;
        };
        if (id != null) return MoveNames.of(id);
        if (r == Role.PIVOT && m.hasAbility(Role.PIVOT_ABILITIES)) return AbilityNames.of("regenerator");
        return null;
    }

    @SafeVarargs
    private static String first(MonInfo m, Set<String>... sets) {
        for (Set<String> s : sets) {
            String id = m.firstMove(s);
            if (id != null) return id;
        }
        return null;
    }

    public static String joinTypes(List<String> types) {
        return TeamAnalysis.typeList(types.toArray(new String[0])).replace(" – ", ", ");
    }
}
