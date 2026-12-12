package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.AppraisalContext;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.HeuristicGoalAppraisal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B5 experiment: the closed loop mood → {@link MoodCongruentGoalAppraisal} weights → goal emotions → goal-emotion
 * standing bias (the intensity-weighted centre, {@link GoalEmotionMoodBridge}) → mood.
 *
 * <p>The loop is evaluated at its steady state: with a neutral resting baseline and one standing goal, mood settles
 * on the baseline moved by the bias, so the displacement the decorator reads next cycle is the bias itself
 * ({@code x_{n+1} = centre(x_n)}). This is the upper bound of the per-cycle gain (mood relaxing only part of the
 * way within a cycle gives a smaller one). The gain per cycle is the largest absolute entry-sum of the numerical
 * Jacobian of that map at its fixed point. Deterministic; no model.
 *
 * <p>Under agency's producer the decorator is inert: agency passes CURRENT mood as {@code moodBaseline}, so the
 * displacement it reads is always zero (asserted below).
 */
class MoodCongruentGoalAppraisalLoopTest {

    private static final String TENANT = "t", AGENT = "a";
    private final InMemoryMindMapStore store = new InMemoryMindMapStore();
    private final String goals = store.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC);
    private final HeuristicGoalAppraisal heuristic = new HeuristicGoalAppraisal(clock);
    private final MoodCongruentGoalAppraisal decorator =
            new MoodCongruentGoalAppraisal(heuristic, new MoodOrchestrator(MoodConfig.defaults()), MoodCongruenceConfig.defaults());

    private MindMapNode goal(double urgency, double feasibility) {
        String id = store.addNode(NodeInput.of("g" + urgency + "/" + feasibility, goals).withProperties(Map.of(
                "status", "active", "importance", "0.8", "urgency", String.valueOf(urgency),
                "feasibility", String.valueOf(feasibility))), TENANT);
        return store.nodesIn(goals, TENANT).stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
    }

    /** The goal-emotion bias produced when mood is displaced by {@code x} = (P, A) from a neutral baseline. */
    private double[] centre(MindMapNode goal, int surfacing, double[] x) {
        var mood = new MoodState(AGENT, TENANT, null, x[0], x[1], 0.0, "test", null, java.util.Set.of(), Map.of());
        var weights = decorator.modulateWeights(AppraisalWeights.NEUTRAL, mood, PadProjection.NEUTRAL);
        var ctx = new AppraisalContext(TENANT, AGENT, PadProjection.NEUTRAL, surfacing, null, null, Map.of(), weights);
        double[] c = EmotionCentre.signal(heuristic.appraise(goal, ctx));
        return c == null ? new double[]{0, 0} : new double[]{c[0], c[1]};
    }

    @Test
    void closedLoopIsBoundedAndItsGainPerCycleIsReported() {
        double worstGain = 0;
        for (double u : new double[]{0.3, 0.6, 0.9}) {
            for (double f : new double[]{0.2, 0.5, 0.8}) {
                for (int s : new int[]{0, 3}) {
                    var g = goal(u, f);
                    double[] x = {0, 0};
                    double maxAbs = 0;
                    for (int n = 0; n < 200; n++) {
                        x = centre(g, s, x);
                        maxAbs = Math.max(maxAbs, Math.max(Math.abs(x[0]), Math.abs(x[1])));
                    }
                    double[] next = centre(g, s, x);
                    double h = 1e-4, gain = 0;
                    double[][] j = new double[2][2];
                    for (int k = 0; k < 2; k++) {
                        double[] xp = x.clone();
                        xp[k] += h;
                        double[] cp = centre(g, s, xp);
                        j[0][k] = (cp[0] - next[0]) / h;
                        j[1][k] = (cp[1] - next[1]) / h;
                    }
                    for (int r = 0; r < 2; r++) {gain = Math.max(gain, Math.abs(j[r][0]) + Math.abs(j[r][1]));}
                    double[] open = centre(g, s, new double[]{0, 0});
                    System.out.printf("B5 loop u=%.1f f=%.1f surf=%d: open-loop bias (P %.4f, A %.4f) -> fixed point (P %.4f, A %.4f), "
                                      + "|x|max %.4f, gain/cycle %.4f%n", u, f, s, open[0], open[1], x[0], x[1], maxAbs, gain);
                    assertThat(maxAbs).as("bounded u=%s f=%s s=%s", u, f, s).isLessThanOrEqualTo(1.0);
                    assertThat(Math.abs(next[0] - x[0]) + Math.abs(next[1] - x[1])).as("settled").isLessThan(1e-6);
                    worstGain = Math.max(worstGain, gain);
                }
            }
        }
        System.out.printf("B5 loop: worst gain per cycle %.4f%n", worstGain);
        assertThat(worstGain).as("contraction").isLessThan(1.0);
    }

    @Test
    void underAgencysProducerTheDecoratorReadsNoDisplacement() {
        var mood = new MoodState(AGENT, TENANT, null, -0.6, 0.7, -0.3, "test", null, java.util.Set.of(), Map.of());
        var current = new PadProjection(mood.pleasure(), mood.arousal(), mood.dominance());
        assertThat(decorator.modulateWeights(AppraisalWeights.NEUTRAL, mood, current)).isEqualTo(AppraisalWeights.NEUTRAL);
    }
}
