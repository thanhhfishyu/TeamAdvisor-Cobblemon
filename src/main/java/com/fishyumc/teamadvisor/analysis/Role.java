/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** The seven team roles, detected from moves, abilities and stat distribution. */
public enum Role {
    SWEEPER, WALL, WALLBREAKER, PIVOT, LEAD, REVENGE, SUPPORT;

    public static final Set<String> SETUP = Set.of("swordsdance", "dragondance", "nastyplot", "calmmind", "quiverdance",
            "shellsmash", "bulkup", "shiftgear", "coil", "victorydance", "tidyup", "bellydrum", "rockpolish", "agility",
            "geomancy", "tailglow", "clangoroussoul", "filletaway");
    public static final Set<String> RECOVERY = Set.of("recover", "roost", "slackoff", "softboiled", "moonlight",
            "morningsun", "synthesis", "wish", "shoreup", "milkdrink", "strengthsap", "rest", "healorder", "junglehealing",
            "lifedew", "lunarblessing");
    public static final Set<String> STATUS = Set.of("toxic", "willowisp", "thunderwave", "spore", "sleeppowder",
            "yawn", "glare", "nuzzle", "stunspore", "hypnosis");
    public static final Set<String> PIVOT_MOVES = Set.of("uturn", "voltswitch", "flipturn", "partingshot", "teleport",
            "chillyreception", "shedtail");
    public static final Set<String> HAZARDS = Set.of("stealthrock", "spikes", "toxicspikes", "stickyweb");
    public static final Set<String> SCREENS = Set.of("reflect", "lightscreen", "auroraveil", "taunt");
    public static final Set<String> PRIORITY = Set.of("extremespeed", "suckerpunch", "aquajet", "bulletpunch",
            "iceshard", "machpunch", "shadowsneak", "quickattack", "vacuumwave", "accelerock", "jetpunch",
            "grassyglide", "firstimpression", "thunderclap");
    public static final Set<String> CLERIC = Set.of("wish", "healbell", "aromatherapy", "healingwish", "lunardance");
    public static final Set<String> DOUBLES_SUPPORT = Set.of("tailwind", "trickroom", "followme", "ragepowder",
            "fakeout", "helpinghand", "icywind", "electroweb", "wideguard", "quickguard", "allyswitch");
    public static final Set<String> HAZARD_REMOVAL = Set.of("defog", "rapidspin", "mortalspin", "tidyup", "courtchange");
    public static final Set<String> PIVOT_ABILITIES = Set.of("regenerator");
    public static final Set<String> SUPPORT_ABILITIES = Set.of("intimidate", "friendguard", "healer");

    public String key() {
        return "teamadvisor.role." + name().toLowerCase(Locale.ROOT);
    }

    static Set<Role> detect(MonInfo m, boolean doubles) {
        Set<Role> r = EnumSet.noneOf(Role.class);
        int off = m.offense();
        boolean setup = m.hasAnyMove(SETUP);
        boolean recovery = m.hasAnyMove(RECOVERY);
        boolean status = m.hasAnyMove(STATUS);
        int bulkSide = Math.max(m.def, m.spd);

        if (off >= 100 && m.spe >= 90 && (setup || off >= 115)) r.add(SWEEPER);
        if (m.hp >= 65 && bulkSide >= 95 && (recovery || status || m.hp + m.def + m.spd >= 300)) r.add(WALL);
        if (off >= 120 || (off >= 110 && m.spe < 90)) r.add(WALLBREAKER);
        if (m.hasAnyMove(PIVOT_MOVES) || m.hasAbility(PIVOT_ABILITIES)) r.add(PIVOT);
        if (m.hasAnyMove(HAZARDS) || m.hasAnyMove(SCREENS)) r.add(LEAD);
        if (m.spe >= 110 && off >= 90 || (m.hasAnyMove(PRIORITY) && off >= 95)) r.add(REVENGE);
        if (m.hasAnyMove(CLERIC) || (doubles && m.hasAnyMove(DOUBLES_SUPPORT)) || m.hasAbility(SUPPORT_ABILITIES)) r.add(SUPPORT);
        if (r.isEmpty()) r.add(off < bulkSide ? WALL : (m.spe >= 90 ? SWEEPER : WALLBREAKER));
        return r;
    }

    /** Roles ordered by how characteristic they are, for a short label. */
    public static Set<Role> ordered(Set<Role> roles) {
        Set<Role> out = new LinkedHashSet<>();
        for (Role r : new Role[]{SWEEPER, WALLBREAKER, WALL, PIVOT, LEAD, SUPPORT, REVENGE}) {
            if (roles.contains(r)) out.add(r);
        }
        return out;
    }
}
