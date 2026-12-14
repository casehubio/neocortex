package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.flow.motive.LevelRun.round2;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Predictions M1 to M5, M20 and M21 of {@code docs/research/2026-12-13-motive-system-protocol.md} in the scripted
 * pipeline with default wiring: the candidate writes {@code drive-intensity} nodes typed {@code A} and {@code B};
 * level (iii) is the {@code Drives:} block of the agent's next appraisal prompt (two decimals). Each check runs at
 * all 24 grid points on the factory path, and at one corner on the builder path.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. Run one class at a time: mvn -o test -pl cognition -Dmotive.experiment=true -Dtest=MotiveLevelPredictionsTest
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveLevelPredictionsTest {

    static final List<Grid> GRID = Grid.all();
    static final Grid CORNER = new Grid(0.5, FAST, false, MotiveCandidate.Form.LINEAR);

    private static Verdicts factory(String prediction, List<Named> candidates, BiFunction<LevelRun, Grid, String> check) {
        return Verdicts.of(prediction, candidates, GRID, (c, g) -> check.apply(LevelRun.of(c, g, FlowHost.Path.FACTORY), g));
    }

    private static Verdicts builder(String prediction, List<Named> candidates, BiFunction<LevelRun, Grid, String> check) {
        return Verdicts.of(prediction + " (builder corner)", candidates, List.of(CORNER),
                           (c, g) -> check.apply(LevelRun.of(c, g, FlowHost.Path.BUILDER), g));
    }

    // ------------------------------------------------------------------ the checks (null = holds)

    /** M1: steps 1 to 8 are cue-A with no met. Node: never falls, strictly rises below the cap. Line: follows the node. */
    static String m1(LevelRun r, Grid g) {
        for (String agent : List.of("P", "Q")) {
            for (int k = 2; k <= 8; k++) {
                double prev = r.node(agent, k - 1, A), now = r.node(agent, k, A);
                if (now < prev) {return agent + " node A fell at step " + k + ": " + prev + " -> " + now;}
                if (g.form().internal(g.rate(), k - 1) < 1.0 && prev < 1.0 && !(now > prev)) {
                    return agent + " node A did not rise at step " + k + ": " + prev + " -> " + now;
                }
            }
            for (int k = 2; k <= 9; k++) {
                Double line = r.line(agent, k, A);
                if (line == null) {return agent + " no appraisal line for A at step " + k;}
                if (line != round2(r.node(agent, k - 1, A))) {return agent + " line " + line + " is not node " + r.node(agent, k - 1, A) + " at step " + k;}
                if (k > 2 && line < r.line(agent, k - 1, A)) {return agent + " line A fell at step " + k;}
            }
            if (!(r.line(agent, 9, A) > r.line(agent, 2, A))) {return agent + " line A did not end above its start";}
        }
        return null;
    }

    /** M2: step 9 is met-A. Level lower after it; strength equal across it; level higher again after step 10. */
    static String m2(LevelRun r, Grid g) {
        for (String agent : List.of("P", "Q")) {
            if (!(r.node(agent, 9, A) < r.node(agent, 8, A))) {return agent + " node A not lower after met: " + r.node(agent, 8, A) + " -> " + r.node(agent, 9, A);}
            if (!r.at(agent, 9).before().strength.equals(r.at(agent, 9).state().strength)) {return agent + " strength changed on the met step";}
            if (!(r.node(agent, 10, A) > r.node(agent, 9, A))) {return agent + " node A did not rise again";}
            if (!(r.line(agent, 10, A) < r.line(agent, 9, A))) {return agent + " line A not lower on the tick after met: " + r.line(agent, 9, A) + " -> " + r.line(agent, 10, A);}
            if (!(r.line(agent, 11, A) > r.line(agent, 10, A))) {return agent + " line A did not rise again: " + r.line(agent, 10, A) + " -> " + r.line(agent, 11, A);}
        }
        return null;
    }

    /** Node and line of {@code motive} equal for the two agents at every step. */
    static String same(LevelRun r, String one, String other, String motive) {
        for (int k = 1; k <= LevelRun.STEPS; k++) {
            if (!Objects.equals(r.at(one, k).node().get(motive), r.at(other, k).node().get(motive))) {
                return "node " + motive + " differs at step " + k + ": " + one + "=" + r.at(one, k).node().get(motive) + " " + other + "=" + r.at(other, k).node().get(motive);
            }
            if (!Objects.equals(r.line(one, k, motive), r.line(other, k, motive))) {
                return "line " + motive + " differs at step " + k + ": " + one + "=" + r.line(one, k, motive) + " " + other + "=" + r.line(other, k, motive);
            }
        }
        return null;
    }

    /** M3: P3 has no met-A at step 9; B must be the same as P's at every step. And the twins do differ in A. */
    static String m3(LevelRun r, Grid g) {
        if (Objects.equals(r.at("P", 9).node().get(A), r.at("P3", 9).node().get(A))) {return "the met event changed nothing about A";}
        return same(r, "P", "P3", B);
    }

    /** M5: P5 and Q5 have unmarked steps where P and Q have cue-B; A must be the same at every step. */
    static String m5(LevelRun r, Grid g) {
        if (Objects.equals(r.at("P", 13).node().get(B), r.at("P5", 13).node().get(B))) {return "the B cue changed nothing about B";}
        String p = same(r, "P", "P5", A);
        return p != null ? "P: " + p : same(r, "Q", "Q5", A) == null ? null : "Q: " + same(r, "Q", "Q5", A);
    }

    /** M20: P20 and P20b differ only in the strength of A. Strength, node and line of B equal at every step. */
    static String m20(LevelRun r, Grid g) {
        for (int k = 1; k <= LevelRun.STEPS; k++) {
            if (!r.at("P20", k).state().strength.get(B).equals(r.at("P20b", k).state().strength.get(B))) {return "strength B differs at step " + k;}
            if (!r.at("P20", k).afterBoundary().strength.get(B).equals(r.at("P20b", k).afterBoundary().strength.get(B))) {return "strength B differs after the boundary of step " + k;}
        }
        if (r.at("P20", 16).node().get(A).equals(r.at("P20b", 16).node().get(A)) && r.at("P20", 8).node().get(A).equals(r.at("P20b", 8).node().get(A))) {
            return "the strength of A changed nothing about A";
        }
        return same(r, "P20", "P20b", B);
    }

    /** M20, C3 part: the strength of B moves only at a boundary that follows a B-marked event (the one after step 16). */
    static String m20c3(LevelRun r, Grid g) {
        for (String agent : List.of("P", "Q", "P20", "P20b")) {
            double start = r.at(agent, 1).before().strength.get(B);
            for (int k = 1; k <= LevelRun.STEPS; k++) {
                if (r.at(agent, k).state().strength.get(B) != start) {return agent + " strength B moved by step " + k;}
                if (k < 16 && r.at(agent, k).afterBoundary().strength.get(B) != start) {return agent + " strength B moved at the boundary of step " + k + " with no B event";}
            }
            if (r.at(agent, 16).afterBoundary().strength.get(B) == start) {return agent + " strength B did not move at the boundary after its marked events";}
        }
        return null;
    }

    /** M21: S has a strength for A only: no node for B, no line for B, at any step. */
    static String m21(LevelRun r, Grid g) {
        for (int k = 1; k <= LevelRun.STEPS; k++) {
            if (r.at("S", k).node().containsKey(B)) {return "S has a node for B at step " + k;}
            if (r.at("S", k).line() != null && r.at("S", k).line().containsKey(B)) {return "S's appraisal prompt has a line for B at step " + k;}
            if (k > 1 && (r.at("S", k).line() == null || !r.at("S", k).line().containsKey(A))) {return "S's appraisal prompt has no line for A at step " + k;}
        }
        return null;
    }

    // ------------------------------------------------------------------ the tests

    @Test
    void m1_levelRisesUnderCueWithNoMet() {
        var v = factory("M1", LEVELLED, MotiveLevelPredictionsTest::m1);
        var b = builder("M1", LEVELLED, MotiveLevelPredictionsTest::m1);
        // PREDICTION M1 FAILED for C3[C2a,-]: predicted that with a cue and no met the level of A never falls /
        // seen: at the 12 fast-rate grid points the node (and the next appraisal line) fell on step 5, the step
        // after the consolidation boundary. Hop: the candidate's own strength step. With internal already at its
        // cap, level = strength x 1 x 1, so a boundary that lowers strength lowers the level. C3 over C2b with
        // the same sign held: there the level sits at its clamp of 1.
        Named failing = C3.get(1);
        assertThat(failing.name()).isEqualTo("C3[C2a,-]");
        assertThat(v.failed()).containsExactly(failing.name());
        assertThat(v.missedExactlyWhere(failing, GRID, g -> g.rate() == FAST)).isTrue();
        assertThat(b.failed()).containsExactly(failing.name());
        for (Grid g : GRID) {
            if (g.rate() != FAST) {continue;}
            var r = LevelRun.of(failing, g, FlowHost.Path.FACTORY);
            assertThat(r.node("P", 5, A)).as("node, %s", g).isLessThan(r.node("P", 4, A));
            assertThat(r.line("P", 6, A)).as("appraisal line, %s", g).isLessThan(r.line("P", 5, A));
        }
    }

    @Test
    void m2_metLowersTheLevelNotTheStrength() {
        var v = factory("M2", LEVELLED, MotiveLevelPredictionsTest::m2);
        var b = builder("M2", LEVELLED, MotiveLevelPredictionsTest::m2);
        assertThat(v.failed()).isEmpty();
        assertThat(b.failed()).isEmpty();
    }

    @Test
    void m3_metForALeavesBUnchanged() {
        assertThat(factory("M3", LEVELLED, MotiveLevelPredictionsTest::m3).failed()).isEmpty();
        assertThat(builder("M3", LEVELLED, MotiveLevelPredictionsTest::m3).failed()).isEmpty();
    }

    /** M4: unmarked steps 15 and 16 after A has been unmet since step 9. C2a: no wanting. C2b: wanting. */
    @Test
    void m4_zeroCue_theTwoFormsDiffer() {
        for (var path : FlowHost.Path.values()) {
            for (Grid g : path == FlowHost.Path.FACTORY ? GRID : List.of(CORNER)) {
                var a = LevelRun.of(C2A, g, path);
                assertThat(a.node("P", 15, A)).as("C2a node %s", g).isZero();
                assertThat(a.line("P", 16, A)).as("C2a line %s", g).isZero();
                for (Named c2b : List.of(C2B_02, C2B_05)) {
                    var b = LevelRun.of(c2b, g, path);
                    assertThat(b.node("P", 15, A)).as("%s node %s", c2b, g).isPositive();
                    assertThat(b.line("P", 16, A)).as("%s line %s", c2b, g).isPositive();
                    assertThat(b.line("Q", 16, A)).as("%s line Q %s", c2b, g).isPositive();
                }
            }
        }
        System.out.println("MOTIVE|M4|C2a vs C2b|held 24/24 (factory), 1/1 (builder corner)");
    }

    @Test
    void m5_cueForBLeavesAUnchanged() {
        assertThat(factory("M5", LEVELLED, MotiveLevelPredictionsTest::m5).failed()).isEmpty();
        assertThat(builder("M5", LEVELLED, MotiveLevelPredictionsTest::m5).failed()).isEmpty();
    }

    @Test
    void m20_strengthOfADoesNotSpreadToB() {
        assertThat(factory("M20", LISTED, MotiveLevelPredictionsTest::m20).failed()).isEmpty();
        assertThat(builder("M20", LISTED, MotiveLevelPredictionsTest::m20).failed()).isEmpty();
        assertThat(factory("M20 (C3: only a B event moves B)", C3, MotiveLevelPredictionsTest::m20c3).failed()).isEmpty();
    }

    @Test
    void m21_noStrengthEntryMeansNoNodeAndNoLine() {
        assertThat(factory("M21", LISTED, MotiveLevelPredictionsTest::m21).failed()).isEmpty();
        assertThat(builder("M21", LISTED, MotiveLevelPredictionsTest::m21).failed()).isEmpty();
        // The character prompt carries nothing from a motive node at all under CognitionConfig.all() (the
        // character-drives section is off when appraisal is on), so "no prompt text for B" is vacuous there.
        assertThat(LevelRun.of(C2A, CORNER, FlowHost.Path.FACTORY).renderedS).doesNotContainPattern("(?m)^- [AB][ :(]");
    }
}
