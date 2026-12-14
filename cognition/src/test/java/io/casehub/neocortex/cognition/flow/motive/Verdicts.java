package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * Runs one prediction's check for each candidate at each grid point and keeps, per candidate, the grid points at
 * which it did not hold with the reason. A prediction holds for a candidate only when that list is empty (rule R1).
 * The summary is printed as {@code MOTIVE|<prediction>|<candidate>|<held n/n or FAILED n/n>|<first reason>}.
 */
public final class Verdicts {

    public record Miss(Grid grid, String reason) {}

    private final Map<String, List<Miss>> misses = new LinkedHashMap<>();
    private final int points;

    private Verdicts(int points) {this.points = points;}

    /** {@code check} returns null when the prediction holds at that point, else what was seen. */
    public static Verdicts of(String prediction, List<Named> candidates, List<Grid> grid, BiFunction<Named, Grid, String> check) {
        var v = new Verdicts(grid.size());
        for (Named c : candidates) {
            var list = new ArrayList<Miss>();
            for (Grid g : grid) {
                String reason = check.apply(c, g);
                if (reason != null) {list.add(new Miss(g, reason));}
            }
            v.misses.put(c.name(), list);
            System.out.println("MOTIVE|" + prediction + "|" + c.name() + "|"
                               + (list.isEmpty() ? "held " + grid.size() + "/" + grid.size()
                                                 : "FAILED at " + list.size() + "/" + grid.size() + "|" + list.get(0).grid() + ": " + list.get(0).reason()));
            if (!list.isEmpty() && list.size() < grid.size()) {
                System.out.println("MOTIVE-MISSES|" + prediction + "|" + c.name() + "|" + list.stream().map(m -> "[" + m.grid() + "]").toList());
                var reasons = new java.util.TreeSet<String>();
                list.forEach(m -> reasons.add(m.reason().replaceAll("[0-9.]+", "#")));
                System.out.println("MOTIVE-MISS-KINDS|" + prediction + "|" + c.name() + "|" + reasons);
            }
        }
        return v;
    }

    public List<Miss> misses(String candidate) {return misses.get(candidate);}

    public List<Miss> misses(Named candidate) {return misses.get(candidate.name());}

    public boolean held(Named candidate) {return misses.get(candidate.name()).isEmpty();}

    /** The candidates for which the prediction did not hold at every point. */
    public List<String> failed() {
        return misses.entrySet().stream().filter(e -> !e.getValue().isEmpty()).map(Map.Entry::getKey).toList();
    }

    /** True when the candidate missed at exactly the grid points {@code where} selects. */
    public boolean missedExactlyWhere(Named candidate, List<Grid> grid, Predicate<Grid> where) {
        var missed = misses.get(candidate.name()).stream().map(Miss::grid).toList();
        return missed.equals(grid.stream().filter(where).toList());
    }

    public int points() {return points;}
}
