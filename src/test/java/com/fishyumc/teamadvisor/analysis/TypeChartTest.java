/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TypeChartTest {
    private static final double EPS = 1e-9;

    @Test
    void hasAllEighteenTypes() {
        assertEquals(18, TypeChart.TYPES.size());
        for (String t : TypeChart.TYPES) assertEquals(TypeChart.TYPES.indexOf(t), TypeChart.index(t));
    }

    @Test
    void chartOnlyUsesValidMultipliers() {
        int zeros = 0, halves = 0, doubles = 0;
        for (String a : TypeChart.TYPES) {
            for (String d : TypeChart.TYPES) {
                double v = TypeChart.single(a, d);
                assertTrue(v == 0 || v == 0.5 || v == 1 || v == 2, a + " -> " + d + " = " + v);
                if (v == 0) zeros++;
                else if (v == 0.5) halves++;
                else if (v == 2) doubles++;
            }
        }
        // Generation 6+ chart: 8 immunities, 61 resistances, 51 super-effective pairs.
        assertEquals(8, zeros);
        assertEquals(61, halves);
        assertEquals(51, doubles);
    }

    @Test
    void wellKnownSingleMatchups() {
        assertEquals(2, TypeChart.single("water", "fire"), EPS);
        assertEquals(0.5, TypeChart.single("fire", "water"), EPS);
        assertEquals(0, TypeChart.single("normal", "ghost"), EPS);
        assertEquals(0, TypeChart.single("ghost", "normal"), EPS);
        assertEquals(0, TypeChart.single("electric", "ground"), EPS);
        assertEquals(0, TypeChart.single("dragon", "fairy"), EPS);
        assertEquals(0, TypeChart.single("poison", "steel"), EPS);
        assertEquals(1, TypeChart.single("ghost", "steel"), EPS); // changed in gen 6
        assertEquals(2, TypeChart.single("fairy", "dragon"), EPS);
    }

    @Test
    void unknownTypesAreNeutral() {
        assertEquals(-1, TypeChart.index("stellar"));
        assertEquals(1, TypeChart.single("stellar", "fire"), EPS);
        assertEquals(1, TypeChart.single("fire", "???"), EPS);
    }

    @Test
    void typeNamesIgnoreCase() {
        assertEquals(2, TypeChart.single("Water", "FIRE"), EPS);
    }

    @Test
    void dualTypesMultiply() {
        assertEquals(4, TypeChart.against("ice", List.of("dragon", "flying")), EPS);
        assertEquals(0.25, TypeChart.against("grass", List.of("fire", "flying")), EPS);
        assertEquals(0, TypeChart.against("ground", List.of("electric", "flying")), EPS);
        assertEquals(1, TypeChart.against("fire", List.of()), EPS);
    }

    @Test
    void immunityAbilities() {
        assertEquals(0, TypeChart.against("ground", List.of("ghost"), "levitate"), EPS);
        assertEquals(0, TypeChart.against("water", List.of("grass"), "stormdrain"), EPS);
        assertEquals(0, TypeChart.against("electric", List.of("water"), "voltabsorb"), EPS);
        assertEquals(0, TypeChart.against("fire", List.of("grass"), "flashfire"), EPS);
        assertEquals(0, TypeChart.against("grass", List.of("water"), "sapsipper"), EPS);
        // the ability only blocks its own type
        assertEquals(2, TypeChart.against("rock", List.of("fire"), "flashfire"), EPS);
    }

    @Test
    void damageChangingAbilities() {
        assertEquals(0.5, TypeChart.against("ice", List.of("normal"), "thickfat"), EPS);
        assertEquals(1, TypeChart.against("fire", List.of("ice"), "thickfat"), EPS);
        assertEquals(0.5, TypeChart.against("fire", List.of("normal"), "heatproof"), EPS);
        assertEquals(1, TypeChart.against("ghost", List.of("psychic"), "purifyingsalt"), EPS);
        assertEquals(4, TypeChart.against("fire", List.of("ice"), "fluffy"), EPS);
        assertEquals(1, TypeChart.against("fire", List.of("normal"), null), EPS);
    }

    @Test
    void wonderGuardOnlyLetsSuperEffectiveThrough() {
        List<String> shedinja = List.of("bug", "ghost");
        assertEquals(0, TypeChart.against("normal", shedinja, "wonderguard"), EPS);
        assertEquals(0, TypeChart.against("water", shedinja, "wonderguard"), EPS);
        assertEquals(2, TypeChart.against("fire", shedinja, "wonderguard"), EPS);
        assertEquals(2, TypeChart.against("dark", shedinja, "wonderguard"), EPS);
    }

    @Test
    void abilityAndAttackTypeIgnoreCase() {
        assertEquals(0, TypeChart.against("ground", List.of("ghost"), "Levitate"), EPS);
        assertEquals(0, TypeChart.against("Ground", List.of("ghost"), "levitate"), EPS);
        assertEquals(0.5, TypeChart.against("Fire", List.of("normal"), "thickfat"), EPS);
    }

    @Test
    void bestAgainstPicksTheLowest() {
        List<String> types = List.of("water", "ground");
        assertEquals(4, TypeChart.bestAgainst("grass", types, List.of()), EPS);
        assertEquals(4, TypeChart.bestAgainst("grass", types, List.of("torrent")), EPS);
        assertEquals(0, TypeChart.bestAgainst("grass", types, List.of("torrent", "sapsipper")), EPS);
    }

    @Test
    void abilityGivingImmunity() {
        assertEquals("Levitate", TypeChart.abilityGivingImmunity("ground", List.of("Overgrow", "Levitate")));
        assertEquals("levitate", TypeChart.abilityGivingImmunity("Ground", List.of("levitate")));
        assertNull(TypeChart.abilityGivingImmunity("fire", List.of("levitate")));
        assertNull(TypeChart.abilityGivingImmunity("fire", List.of()));
    }
}
