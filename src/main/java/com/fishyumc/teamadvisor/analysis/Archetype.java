/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Team archetypes and the roles each one expects. */
public enum Archetype {
    HYPER_OFFENSE(Map.of(Role.LEAD, 1, Role.SWEEPER, 2, Role.WALLBREAKER, 2)),
    BULKY_OFFENSE(Map.of(Role.SWEEPER, 1, Role.WALLBREAKER, 2, Role.WALL, 1, Role.PIVOT, 1)),
    BALANCE(Map.of(Role.WALLBREAKER, 1, Role.SWEEPER, 1, Role.PIVOT, 1, Role.WALL, 2)),
    STALL(Map.of(Role.WALL, 4, Role.SUPPORT, 1, Role.LEAD, 1)),
    WEATHER(Map.of(Role.SWEEPER, 2, Role.PIVOT, 1)),
    TRICK_ROOM(Map.of(Role.WALLBREAKER, 3, Role.SUPPORT, 1));

    public static final Set<String> WEATHER_SETTERS = Set.of("drizzle", "drought", "sandstream", "snowwarning",
            "orichalcumpulse", "electricsurge", "psychicsurge", "grassysurge", "mistysurge", "hadronengine",
            "primordialsea", "desolateland");
    public static final Set<String> WEATHER_ABUSERS = Set.of("swiftswim", "chlorophyll", "sandrush", "slushrush",
            "surgesurfer", "solarpower", "sandforce", "protosynthesis", "quarkdrive", "raindish", "icebody", "sandveil",
            "snowcloak", "flowergift", "leafguard", "hydration");
    public static final Set<String> WEATHER_MOVES = Set.of("raindance", "sunnyday", "sandstorm", "snowscape", "hail",
            "electricterrain", "psychicterrain", "grassyterrain", "mistyterrain");

    private final Map<Role, Integer> needs;

    Archetype(Map<Role, Integer> needs) {
        this.needs = new EnumMap<>(needs);
    }

    public Map<Role, Integer> needs() {
        return needs;
    }

    public String key() {
        return "teamadvisor.archetype." + name().toLowerCase(Locale.ROOT);
    }

    public static boolean isWeatherSetter(MonInfo m) {
        return m.hasAbility(WEATHER_SETTERS) || (m.isPartyMember && m.hasAnyMove(WEATHER_MOVES));
    }

    public static boolean isWeatherAbuser(MonInfo m) {
        return m.hasAbility(WEATHER_ABUSERS);
    }

    public static boolean isTrickRoomSetter(MonInfo m) {
        return m.hasMove("trickroom");
    }

    /** Best guess of the archetype a team is built as. */
    public static Archetype detect(List<MonInfo> team, boolean doubles) {
        if (team.isEmpty()) return BALANCE;
        int walls = 0, offensive = 0, setters = 0, abusers = 0, slowHitters = 0, tr = 0;
        for (MonInfo m : team) {
            Set<Role> r = m.roles(doubles);
            if (r.contains(Role.WALL) && !r.contains(Role.SWEEPER)) walls++;
            if (r.contains(Role.SWEEPER) || r.contains(Role.WALLBREAKER)) offensive++;
            if (isWeatherSetter(m)) setters++;
            if (isWeatherAbuser(m)) abusers++;
            if (isTrickRoomSetter(m)) tr++;
            if (m.spe <= 60 && m.offense() >= 100) slowHitters++;
        }
        if (setters >= 1 && abusers >= 2) return WEATHER;
        if (tr >= 1 && slowHitters >= 2) return TRICK_ROOM;
        if (walls >= 4) return STALL;
        if (walls <= 1 && offensive >= 4) return HYPER_OFFENSE;
        if (walls >= 2 && offensive <= 3) return BALANCE;
        return BULKY_OFFENSE;
    }
}
