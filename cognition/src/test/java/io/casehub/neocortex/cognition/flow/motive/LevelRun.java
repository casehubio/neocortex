package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;

/**
 * The level script of the observables file (section 4), run once per candidate, grid point and assembly path with
 * default wiring, and what was seen at each step at the three levels. Sixteen steps of ten minutes; a consolidation
 * boundary after steps 4, 8, 12 and 16 (the last added before the first level run, so that C3 has a boundary that
 * follows the B-marked events of steps 13 and 14).
 */
public final class LevelRun {

    public static final int STEPS = 16;
    public static final Set<Integer> BOUNDARY_AFTER = Set.of(4, 8, 12, 16);
    public static final double P20_LOW = 0.3, P20_HIGH = 0.7;

    /** What one agent's step showed. {@code line} is null when the step sent no appraisal prompt. */
    public record Seen(MotiveState before, MotiveState state, Map<String, Double> node, Map<String, Double> line,
                       MotiveState afterBoundary) {}

    /** Agent to its sixteen steps; index 0 is step 1. */
    public final Map<String, List<Seen>> seen = new LinkedHashMap<>();
    public String renderedS;

    private static final Map<String, LevelRun> CACHE = new ConcurrentHashMap<>();

    public static LevelRun of(Named candidate, Grid g, FlowHost.Path path) {
        return CACHE.computeIfAbsent(candidate.name() + "|" + g + "|" + path, k -> new LevelRun(candidate, g, path));
    }

    static Marks base(int step) {
        if (step <= 8) {return Marks.cue(A);}
        if (step == 9) {return Marks.met(A);}
        if (step <= 12) {return Marks.cue(A);}
        if (step <= 14) {return Marks.cue(B);}
        return Marks.NONE;
    }

    static Marks marks(String agent, int step) {
        return switch (agent) {
            case "P3" -> step == 9 ? Marks.cue(A) : base(step);
            case "P5", "Q5" -> step == 13 || step == 14 ? Marks.NONE : base(step);
            default -> base(step);
        };
    }

    private LevelRun(Named candidate, Grid g, FlowHost.Path path) {
        var h = defaultHost(path);
        var d = new MotiveDriver(h, candidate.at(g), PLACEHOLDER);
        var p = profile(0, HIGH, g, BASE);
        var q = profile(1, LOW, g, BASE);
        seat(h, d, "P", HIGH, p);
        seat(h, d, "Q", LOW, q);
        seat(h, d, "P3", HIGH, p);
        seat(h, d, "P5", HIGH, p);
        seat(h, d, "Q5", LOW, q);
        seat(h, d, "P20", HIGH, p.copy().with(A, P20_LOW, 1.0));
        seat(h, d, "P20b", HIGH, p.copy().with(A, P20_HIGH, 1.0));
        seat(h, d, "S", HIGH, new MotiveState().with(A, p.strength.get(A), p.residual.get(A)));
        for (int step = 1; step <= STEPS; step++) {
            var round = new LinkedHashMap<String, Seen>();
            for (String agent : seen.keySet()) {
                var before = d.state(agent).copy();
                d.step(agent, Duration.ofMinutes(10), "note", "a bell rang", "mara", marks(agent, step));
                round.put(agent, new Seen(before, d.state(agent).copy(), d.nodeLevels(agent), d.appraisalDrives(agent), null));
            }
            if (BOUNDARY_AFTER.contains(step)) {d.boundary();}
            for (var e : round.entrySet()) {
                var s = e.getValue();
                seen.get(e.getKey()).add(new Seen(s.before(), s.state(), s.node(), s.line(), d.state(e.getKey()).copy()));
            }
        }
        renderedS = io.casehub.neocortex.cognition.flow.MotiveAccess.render(h, "S", "mara");
    }

    private void seat(FlowHost h, MotiveDriver d, String agent, double facet, MotiveState profile) {
        h.descriptors.put(agent, descriptor(agent, facet));
        d.seat(agent, profile);
        seen.put(agent, new ArrayList<>());
    }

    /** Step numbers are 1-based. */
    public Seen at(String agent, int step) {return seen.get(agent).get(step - 1);}

    public double node(String agent, int step, String motive) {return at(agent, step).node().get(motive);}

    /** The motive's printed number in the appraisal prompt of that step, or null when it was not printed. */
    public Double line(String agent, int step, String motive) {
        var line = at(agent, step).line();
        return line == null ? null : line.get(motive);
    }

    public static double round2(double v) {return Double.parseDouble(String.format(java.util.Locale.ROOT, "%.2f", v));}
}
