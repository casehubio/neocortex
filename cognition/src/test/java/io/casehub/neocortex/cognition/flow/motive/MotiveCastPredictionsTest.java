package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generated-cast predictions M13, M14 and M19 of {@code docs/research/2026-12-13-motive-system-protocol.md}, at
 * <b>candidate level</b> (level i): nothing here runs the pipeline, and nothing here is a claim about it. Cast of
 * {@value #CAST}; facets drawn from {@code Random(20261214)}, residuals from {@code Random(20261215)}, each
 * member's event script from {@code Random(20261216)}. Also the numbers section 11.4 asks to be reported, not judged.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. Run one class at a time: mvn -o test -pl cognition -Dmotive.experiment=true -Dtest=MotiveCastPredictionsTest
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveCastPredictionsTest {

    static final int CAST = 200, FACETS = 4;
    static final long FACET_SEED = SEED, RESIDUAL_SEED = SEED + 1, SCRIPT_SEED = SEED + 2;
    static final List<Grid> GRID = Grid.all();

    static double[][] facets() {
        var random = new Random(FACET_SEED);
        var out = new double[CAST][FACETS];
        for (double[] row : out) {
            for (int j = 0; j < FACETS; j++) {row[j] = random.nextDouble();}
        }
        return out;
    }

    /** The cast's profiles: A from facet 0 by the personality form, B with no facet term. */
    static List<MotiveState> cast(double c, boolean residual, long residualSeed) {
        double[][] f = facets();
        double[][] r = residuals(residualSeed, CAST, 2);
        var out = new ArrayList<MotiveState>();
        for (int i = 0; i < CAST; i++) {
            double ra = residual ? r[i][0] : 1.0, rb = residual ? r[i][1] : 1.0;
            out.add(new MotiveState().with(A, strength(BASE, c, f[i][0]) * ra, ra).with(B, BASE * rb, rb));
        }
        return out;
    }

    static double[] strengths(List<MotiveState> cast, String motive) {
        return cast.stream().mapToDouble(s -> s.strength.get(motive)).toArray();
    }

    // ------------------------------------------------------------------ M13

    @Test
    void m13_withTheResidualStrengthIsNotAFunctionOfTheFacets() {
        double[][] f = facets();
        for (double c : new double[]{0.1, 0.5, 1.0}) {
            double off = rSquared(f, strengths(cast(c, false, RESIDUAL_SEED), A));
            double on = rSquared(f, strengths(cast(c, true, RESIDUAL_SEED), A));
            assertThat(off).as("residual off, c=%s", c).isGreaterThan(1 - 1e-9);
            assertThat(on).as("residual on, c=%s", c).isLessThan(1.0);
            // Reported, not judged (11.4): the share of facet-to-strength correlations below .20 in size.
            for (boolean residual : new boolean[]{false, true}) {
                int below = 0, defined = 0;
                var sb = new StringBuilder();
                var castNow = cast(c, residual, RESIDUAL_SEED);
                for (String motive : List.of(A, B)) {
                    for (int j = 0; j < FACETS; j++) {
                        double r = pearson(column(f, j), strengths(castNow, motive));
                        if (Double.isNaN(r)) {continue;}
                        defined++;
                        if (Math.abs(r) < 0.20) {below++;}
                        sb.append(String.format(Locale.ROOT, " %s~f%d %.3f", motive, j, r));
                    }
                }
                System.out.println(String.format(Locale.ROOT, "MOTIVE-REPORT|M13 cast %d|c=%.1f residual %s: R2(A on %d facets) = %.6f; |r| < .20 in %d of %d defined correlations;%s",
                                                 CAST, c, residual ? "on" : "off", FACETS, residual ? on : off, below, defined, sb));
            }
        }
        System.out.println("MOTIVE|M13|C1, C2a, C2b, C3|held at c in {0.1, 0.5, 1.0} (candidate level; rate and form do not enter strength)");
    }

    // ------------------------------------------------------------------ M14

    /** Runs each cast member through {@code boundaries} consolidation periods of three marked steps each. */
    static double[] after(Named candidate, Grid g, int boundaries) {
        var cast = cast(g.c(), g.residual(), RESIDUAL_SEED);
        var random = new Random(SCRIPT_SEED);
        var c = candidate.at(g);
        var out = new double[CAST];
        for (int i = 0; i < CAST; i++) {
            var s = cast.get(i);
            double metChance = random.nextDouble();   // each member's world meets A more or less often
            var own = new Random(SCRIPT_SEED + 1 + i);
            for (int b = 0; b < boundaries; b++) {
                for (int k = 0; k < 3; k++) {c.afterStep(s, own.nextDouble() < metChance ? Marks.met(A) : Marks.cue(A));}
                c.atBoundary(s);
            }
            out[i] = s.strength.get(A);
        }
        return out;
    }

    @Test
    void m14_rankOrderOfStrength() {
        var seen = new ArrayList<String>();
        var c2 = Verdicts.of("M14 (C2: rank order unchanged)", C2, GRID, (c, g) -> {
            double[] start = strengths(cast(g.c(), g.residual(), RESIDUAL_SEED), A);
            return Arrays.equals(ranks(start), ranks(after(c, g, 4))) && Arrays.equals(start, after(c, g, 40)) ? null : "strengths moved";
        });
        var c3 = Verdicts.of("M14 (C3: rank correlation after a long run no higher than after a short one)", C3, GRID, (c, g) -> {
            double[] start = strengths(cast(g.c(), g.residual(), RESIDUAL_SEED), A);
            double shortRun = pearson(ranks(start), ranks(after(c, g, 4))), longRun = pearson(ranks(start), ranks(after(c, g, 40)));
            if (g.rate() == SLOW && g.form() == MotiveCandidate.Form.LINEAR) {
                seen.add(String.format(Locale.ROOT, "%s c=%.1f residual %s: Spearman short %.4f long %.4f", c, g.c(), g.residual() ? "on" : "off", shortRun, longRun));
            }
            return longRun <= shortRun ? null : String.format(Locale.ROOT, "Spearman after 40 boundaries %.4f above after 4 %.4f", longRun, shortRun);
        });
        seen.forEach(s -> System.out.println("MOTIVE-REPORT|M14 cast " + CAST + "|" + s));
        assertThat(c2.failed()).isEmpty();
        assertThat(c3.failed()).isEmpty();
    }

    // ------------------------------------------------------------------ M19

    @Test
    void m19_theResidualIsDrawnOnceBeforeTickZero() {
        for (Grid g : GRID) {
            if (!g.residual()) {continue;}
            var once = cast(g.c(), true, RESIDUAL_SEED);
            var twice = cast(g.c(), true, RESIDUAL_SEED);
            assertThat(strengths(twice, A)).as("same profile, same seed").containsExactly(strengths(once, A));
            assertThat(strengths(twice, B)).containsExactly(strengths(once, B));
            var other = cast(g.c(), true, RESIDUAL_SEED + 100);
            assertThat(Arrays.equals(strengths(other, A), strengths(once, A)) && Arrays.equals(strengths(other, B), strengths(once, B)))
                    .as("a different seed changes at least one strength").isFalse();
            // The residual part is the same at tick 0 and at the last tick, in every candidate.
            for (Named c : LISTED) {
                var member = once.get(0).copy();
                var start = member.residual.toString();
                var candidate = c.at(g);
                for (int k = 0; k < 60; k++) {
                    candidate.afterStep(member, k % 7 == 0 ? Marks.met(A) : Marks.cue(A, B));
                    if (k % 5 == 4) {candidate.atBoundary(member);}
                }
                assertThat(member.residual.toString()).as("%s %s", c, g).isEqualTo(start);
            }
        }
        // No candidate, and nothing the driver holds, has a random source.
        var classes = new ArrayList<Class<?>>(List.of(MotiveDriver.class, MotiveState.class, MotiveCandidate.class, MotiveCandidate.Marks.class));
        var corner = new Grid(0.5, FAST, true, MotiveCandidate.Form.LINEAR);
        for (Named c : concat(List.of(C0), LISTED, List.of(C4))) {classes.add(c.at(corner).getClass());}
        for (Class<?> k : classes) {
            for (Field field : k.getDeclaredFields()) {
                assertThat(Random.class.isAssignableFrom(field.getType()) || java.util.random.RandomGenerator.class.isAssignableFrom(field.getType()))
                        .as("%s.%s is a random source", k.getName(), field.getName()).isFalse();
            }
        }
        System.out.println("MOTIVE|M19|C1, C2a, C2b, C3 (candidate level)|held at the 12 residual-on grid points; restore and fork parts are in M9, M10, M17");
    }

    // ------------------------------------------------------------------ reported, not judged (11.4)

    /** The fall in level per "met" event against strength: candidate state, and the appraisal line in the pipeline. */
    @Test
    void fallInLevelPerMetEvent_reported() {
        var corner = new Grid(0.5, FAST, false, MotiveCandidate.Form.LINEAR);
        for (Named c : List.of(C1, C2A, C2B_02, C2B_05)) {
            var sb = new StringBuilder();
            for (double s : new double[]{0.3, 0.5, 0.7}) {
                var state = new MotiveState().with(A, s, 1.0);
                var candidate = c.at(corner);
                for (int k = 0; k < 8; k++) {candidate.afterStep(state, Marks.cue(A));}
                double before = state.level.get(A);
                candidate.afterStep(state, Marks.met(A));
                sb.append(String.format(Locale.ROOT, " strength %.1f: %.3f -> %.3f (fall %.3f);", s, before, state.level.get(A), before - state.level.get(A)));
            }
            System.out.println("MOTIVE-REPORT|fall per met event, candidate state|" + c + "|" + sb);
            if (c == C1) {continue;}
            var run = LevelRun.of(c, corner, FlowHost.Path.FACTORY);
            System.out.println(String.format(Locale.ROOT, "MOTIVE-REPORT|fall per met event, appraisal line (pipeline)|%s| strength 0.3: %.2f -> %.2f; strength 0.7: %.2f -> %.2f",
                                             c, run.line("P20", 9, A), run.line("P20", 10, A), run.line("P20b", 9, A), run.line("P20b", 10, A)));
        }
        assertThat(LevelRun.of(C2A, corner, FlowHost.Path.FACTORY).line("P20b", 9, A)).isNotNull();
    }

    // ------------------------------------------------------------------ small statistics

    static double[] column(double[][] m, int j) {
        return Arrays.stream(m).mapToDouble(row -> row[j]).toArray();
    }

    static double pearson(double[] x, double[] y) {
        double mx = Arrays.stream(x).average().orElse(0), my = Arrays.stream(y).average().orElse(0), sxy = 0, sxx = 0, syy = 0;
        for (int i = 0; i < x.length; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
            syy += (y[i] - my) * (y[i] - my);
        }
        return sxx < 1e-18 || syy < 1e-18 ? Double.NaN : sxy / Math.sqrt(sxx * syy);
    }

    /** Average ranks (ties share the mean rank). */
    static double[] ranks(double[] v) {
        Integer[] order = new Integer[v.length];
        for (int i = 0; i < v.length; i++) {order[i] = i;}
        Arrays.sort(order, (a, b) -> Double.compare(v[a], v[b]));
        double[] out = new double[v.length];
        for (int i = 0; i < v.length; ) {
            int j = i;
            while (j + 1 < v.length && v[order[j + 1]] == v[order[i]]) {j++;}
            for (int k = i; k <= j; k++) {out[order[k]] = (i + j) / 2.0 + 1;}
            i = j + 1;
        }
        return out;
    }

    /** R² of the least-squares fit of y on the columns of x with an intercept (normal equations). */
    static double rSquared(double[][] x, double[] y) {
        int n = y.length, p = x[0].length + 1;
        double[][] a = new double[p][p + 1];
        for (int i = 0; i < n; i++) {
            double[] row = new double[p];
            row[0] = 1;
            System.arraycopy(x[i], 0, row, 1, p - 1);
            for (int r = 0; r < p; r++) {
                for (int c = 0; c < p; c++) {a[r][c] += row[r] * row[c];}
                a[r][p] += row[r] * y[i];
            }
        }
        for (int col = 0; col < p; col++) {
            int pivot = col;
            for (int r = col + 1; r < p; r++) {
                if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) {pivot = r;}
            }
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            for (int r = 0; r < p; r++) {
                if (r == col) {continue;}
                double factor = a[r][col] / a[col][col];
                for (int c = col; c <= p; c++) {a[r][c] -= factor * a[col][c];}
            }
        }
        double mean = Arrays.stream(y).average().orElse(0), ssRes = 0, ssTot = 0;
        for (int i = 0; i < n; i++) {
            double fit = a[0][p] / a[0][0];
            for (int j = 1; j < p; j++) {fit += a[j][p] / a[j][j] * x[i][j - 1];}
            ssRes += (y[i] - fit) * (y[i] - fit);
            ssTot += (y[i] - mean) * (y[i] - mean);
        }
        return 1 - ssRes / ssTot;
    }
}
