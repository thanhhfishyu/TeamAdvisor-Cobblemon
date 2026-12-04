/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One snapshot analysis of a team. Built once per team change; the screen only reads it. */
public final class TeamAnalysis {
    public record Weakness(String type, List<Component> weak, List<Component> quad, List<Component> resist,
                           List<Component> immune) {
        public int count() {
            return weak.size() + quad.size();
        }
    }

    public record Rule(String key, boolean ok, Object[] args) {
    }

    public record Advice(String key, Object[] args) {
    }

    public final List<MonInfo> team;
    public final boolean doubles;
    public final List<Weakness> weaknesses = new ArrayList<>();
    public final List<String> uncovered = new ArrayList<>();
    public final Map<Role, Integer> roleCounts = new EnumMap<>(Role.class);
    public final Archetype detected;
    public final Archetype target;
    public final Map<Role, Integer> missingRoles = new LinkedHashMap<>();
    public final List<Rule> rules = new ArrayList<>();
    public final List<Advice> advice = new ArrayList<>();
    public final int physical, special;

    public static final String[][] CORES = {{"fire", "water", "grass"}, {"dragon", "steel", "fairy"}};

    public TeamAnalysis(List<MonInfo> team, boolean doubles, Archetype chosen) {
        this.team = team;
        this.doubles = doubles;
        for (Role r : Role.values()) roleCounts.put(r, 0);
        for (MonInfo m : team) {
            m.resetRoles();
            for (Role r : m.roles(doubles)) roleCounts.merge(r, 1, Integer::sum);
        }
        this.detected = Archetype.detect(team, doubles);
        this.target = chosen != null ? chosen : detected;

        // Shared weaknesses
        for (String atk : TypeChart.TYPES) {
            List<Component> weak = new ArrayList<>(), quad = new ArrayList<>(), res = new ArrayList<>(), imm = new ArrayList<>();
            for (MonInfo m : team) {
                double x = m.takes(atk);
                if (x == 0) imm.add(m.name);
                else if (x >= 4) quad.add(m.name);
                else if (x > 1) weak.add(m.name);
                else if (x < 1) res.add(m.name);
            }
            if (weak.size() + quad.size() >= 2) weaknesses.add(new Weakness(atk, weak, quad, res, imm));
        }
        weaknesses.sort((a, b) -> {
            int c = Integer.compare(b.count() - b.resist.size() - b.immune.size(), a.count() - a.resist.size() - a.immune.size());
            if (c != 0) return c;
            return Integer.compare(b.quad.size(), a.quad.size());
        });

        // Offensive coverage against each single type
        for (String def : TypeChart.TYPES) {
            boolean hit = false;
            for (MonInfo m : team) {
                for (String at : m.attackTypes()) {
                    if (TypeChart.single(at, def) > 1) {
                        hit = true;
                        break;
                    }
                }
                if (hit) break;
            }
            if (!hit) uncovered.add(def);
        }

        // Missing roles for the target archetype
        for (Map.Entry<Role, Integer> need : target.needs().entrySet()) {
            int have = roleCounts.getOrDefault(need.getKey(), 0);
            if (have < need.getValue()) missingRoles.put(need.getKey(), need.getValue() - have);
        }

        // Golden rule 1: type core
        String[] bestCore = null;
        int bestHave = -1;
        for (String[] core : CORES) {
            int have = 0;
            for (String t : core) if (teamHasType(t)) have++;
            if (have > bestHave) {
                bestHave = have;
                bestCore = core;
            }
        }
        if (bestHave == 3) {
            rules.add(new Rule("teamadvisor.rule.core.ok", true, new Object[]{typeList(bestCore)}));
        } else {
            List<String> miss = new ArrayList<>();
            for (String t : bestCore) if (!teamHasType(t)) miss.add(t);
            rules.add(new Rule("teamadvisor.rule.core.missing", false, new Object[]{typeList(bestCore), typeList(miss.toArray(new String[0]))}));
        }

        // Golden rule 2: physical / special balance
        int phys = 0, spec = 0;
        for (MonInfo m : team) {
            if (m.physicalLeaning()) phys++;
            else spec++;
        }
        physical = phys;
        special = spec;
        boolean balanced = team.size() < 3 || (phys >= 1 && spec >= 1 && Math.max(phys, spec) <= team.size() - 1);
        rules.add(new Rule(balanced ? "teamadvisor.rule.split.ok" : "teamadvisor.rule.split.bad", balanced,
                new Object[]{phys, spec}));

        // Golden rule 3: hazard control (singles)
        if (!doubles) {
            MonInfo remover = null;
            for (MonInfo m : team) if (m.hasAnyMove(Role.HAZARD_REMOVAL)) remover = m;
            if (remover != null) {
                rules.add(new Rule("teamadvisor.rule.hazard.ok", true, new Object[]{remover.name,
                        MoveNames.of(remover.firstMove(Role.HAZARD_REMOVAL))}));
            } else {
                rules.add(new Rule("teamadvisor.rule.hazard.none", false, new Object[0]));
            }
        } else {
            rules.add(new Rule("teamadvisor.rule.hazard.doubles", true, new Object[0]));
        }

        // Advice
        if (!weaknesses.isEmpty()) {
            Weakness w = weaknesses.get(0);
            advice.add(new Advice("teamadvisor.advice.resist", new Object[]{TypeNames.of(w.type()), w.count()}));
        }
        for (Map.Entry<Role, Integer> e : missingRoles.entrySet()) {
            advice.add(new Advice("teamadvisor.advice.role", new Object[]{e.getValue(), RoleNames.of(e.getKey())}));
            if (advice.size() >= 3) break;
        }
        if (!uncovered.isEmpty() && advice.size() < 4) {
            List<String> few = uncovered.subList(0, Math.min(3, uncovered.size()));
            advice.add(new Advice("teamadvisor.advice.coverage", new Object[]{typeList(few.toArray(new String[0]))}));
        }
        if (team.size() < 6 && advice.size() < 4) {
            advice.add(new Advice("teamadvisor.advice.size", new Object[]{team.size()}));
        }
    }

    public boolean teamHasType(String t) {
        for (MonInfo m : team) if (m.types.contains(t)) return true;
        return false;
    }

    public static String typeList(String[] types) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < types.length; i++) {
            if (i > 0) sb.append(" – ");
            sb.append(TypeNames.of(types[i]));
        }
        return sb.toString();
    }

    /** Shared weak types (2+ members) that a candidate should ideally cover. */
    public Set<String> sharedWeakTypes() {
        java.util.HashSet<String> s = new java.util.HashSet<>();
        for (Weakness w : weaknesses) s.add(w.type());
        return s;
    }
}
