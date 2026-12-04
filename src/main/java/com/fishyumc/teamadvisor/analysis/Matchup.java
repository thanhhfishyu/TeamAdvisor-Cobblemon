/* Team Advisor - Copyright (c) 2026 FishyuMC - MIT License */
package com.fishyumc.teamadvisor.analysis;

import java.util.ArrayList;
import java.util.List;

/**
 * Type/speed matchup between your Pokemon and the opponent's. Only types, base stats and abilities are
 * known, so this is a guide, not a battle simulation.
 */
public final class Matchup {
    public enum Verdict { GOOD, EVEN, BAD }

    public record Cell(Verdict verdict, double score, double dealt, String dealtType, double taken, String takenType,
                       int speedCmp) {
    }

    public record Result(List<MonInfo> mine, List<MonInfo> theirs, Cell[][] cells, int dangerous, int lead,
                         int[] keepFor, List<Suggester.Suggestion> counters) {
    }

    private Matchup() {
    }

    public static Cell cell(MonInfo me, MonInfo them) {
        double dealt = 0;
        String dealtType = null;
        for (String t : me.attackTypes()) {
            double x = TypeChart.bestAgainst(t, them.types, List.of());
            // assume the opponent might have an immunity ability (worst case for you)
            for (String ab : them.abilities) x = Math.min(x, TypeChart.against(t, them.types, ab));
            if (x > dealt) {
                dealt = x;
                dealtType = t;
            }
        }
        double taken = 0;
        String takenType = null;
        for (String t : them.types) {
            double x = me.takes(t);
            if (x > taken) {
                taken = x;
                takenType = t;
            }
        }
        int speed = Integer.compare(me.spe, them.spe);
        double score = log2(Math.max(dealt, 0.125)) - log2(Math.max(taken, 0.125)) + speed * 0.5;
        Verdict v = score >= 1 ? Verdict.GOOD : (score <= -1 ? Verdict.BAD : Verdict.EVEN);
        return new Cell(v, score, dealt, dealtType, taken, takenType, speed);
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2);
    }

    public static Result analyse(List<MonInfo> mine, List<MonInfo> theirs, TeamAnalysis analysis,
                                 List<Suggester.Candidate> candidates) {
        Cell[][] cells = new Cell[mine.size()][theirs.size()];
        for (int i = 0; i < mine.size(); i++)
            for (int j = 0; j < theirs.size(); j++) cells[i][j] = cell(mine.get(i), theirs.get(j));

        int dangerous = -1;
        double worst = Double.MAX_VALUE;
        for (int j = 0; j < theirs.size(); j++) {
            double sum = 0;
            for (int i = 0; i < mine.size(); i++) sum += cells[i][j].score();
            if (sum < worst) {
                worst = sum;
                dangerous = j;
            }
        }
        int lead = -1;
        double best = -Double.MAX_VALUE;
        for (int i = 0; i < mine.size(); i++) {
            double sum = 0;
            for (int j = 0; j < theirs.size(); j++) sum += cells[i][j].score();
            if (sum > best) {
                best = sum;
                lead = i;
            }
        }
        int[] keepFor = new int[theirs.size()];
        for (int j = 0; j < theirs.size(); j++) {
            int bi = -1;
            double bs = -Double.MAX_VALUE;
            for (int i = 0; i < mine.size(); i++) {
                if (i == lead && mine.size() > 1) continue;
                if (cells[i][j].score() > bs) {
                    bs = cells[i][j].score();
                    bi = i;
                }
            }
            keepFor[j] = bs >= 1 ? bi : -1;
        }

        // Counters from the Pokedex: best summed matchup against the whole opposing team
        List<Suggester.Suggestion> counters = new ArrayList<>();
        if (!theirs.isEmpty()) {
            List<double[]> scored = new ArrayList<>();
            for (int k = 0; k < candidates.size(); k++) {
                MonInfo c = candidates.get(k).mon();
                double s = 0;
                for (MonInfo o : theirs) s += cell(c, o).score();
                scored.add(new double[]{s, k});
            }
            scored.sort((x, y) -> Double.compare(y[0], x[0]));
            java.util.Set<Object> seenSpecies = new java.util.HashSet<>();
            for (double[] sc : scored) {
                Suggester.Candidate c = candidates.get((int) sc[1]);
                if (!seenSpecies.add(c.mon().species.getResourceIdentifier())) continue;
                List<Suggester.Line> pros = new ArrayList<>();
                int good = 0;
                for (MonInfo o : theirs) if (cell(c.mon(), o).verdict() == Verdict.GOOD) good++;
                pros.add(new Suggester.Line("teamadvisor.counter.good", new Object[]{good, theirs.size()}));
                counters.add(new Suggester.Suggestion(c.mon(), sc[0], pros, List.of(), c.mon().roles(analysis.doubles),
                        c.knowledge(), false));
                if (counters.size() >= 3) break;
            }
        }
        return new Result(mine, theirs, cells, dangerous, lead, keepFor, counters);
    }
}
