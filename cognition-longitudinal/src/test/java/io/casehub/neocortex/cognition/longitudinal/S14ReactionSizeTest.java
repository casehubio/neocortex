package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.eidos.api.AmpdFacet;
import io.casehub.eidos.api.AgentDescriptor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Scenario 14: personality scales the size of a reaction (audit finding 11). Same scripted appraisal for every
 * agent; agents differ only in PID-5 facets, with the neutral profile's axes. The derived
 * {@code negativeReactivity} / {@code positiveReactivity} gains (cognitive-index) are applied mechanically to
 * felt emotion intensity ({@code ReactivityGain}), and reach mood and regulation through it. Scripted models
 * only.
 */
class S14ReactionSizeTest {

    static AgentDescriptor agent(AmpdFacet... facets) {
        return Profiles.withFacets(AGENT, LongRunPipeline.TENANT, List.of(facets));
    }

    static Recorder run(AgentDescriptor d, String name, int ticks, java.util.function.IntFunction<String> stream,
                        String partner, boolean dynamics, java.util.function.Consumer<ScriptedModel> setup) {
        return Scenarios.run(pipeline(d, setup, dynamics), name, ticks, MINUTE, stream, partner);
    }

    static double negativeGain(AgentDescriptor d) {
        var p = pipeline(d, null, false);
        return p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT).appraisalWeights().negativeReactivity();
    }

    @Test
    void midpointFacetsReactExactlyAsNoFacets() {
        var none = run(agent(), "s14-none", 60, repetition(20), "mara", false, null);
        var mid = run(agent(new AmpdFacet("Anxiousness", 50), new AmpdFacet("Emotional Lability", 50),
                            new AmpdFacet("Hostility", 50), new AmpdFacet("Depressivity", 50),
                            new AmpdFacet("Anhedonia", 50), new AmpdFacet("Withdrawal", 50)),
                      "s14-mid", 60, repetition(20), "mara", false, null);
        for (int i = 0; i < 60; i++) {
            for (var c : List.of("P", "A", "D", "peak_intensity")) {
                assertThat(mid.d(i, c)).as(c + " at " + i).isEqualTo(none.d(i, c));
            }
        }
    }

    @Test
    void negativeReactionGrowsMonotonicallyWithEmotionalLability() {
        var first = new ArrayList<Double>();
        var arousal = new ArrayList<Double>();
        var sb = new StringBuilder("S14 lability: score, first insult intensity, highest A over 20 insults\n");
        for (int score : new int[]{10, 30, 50, 70, 90}) {
            var r = run(agent(new AmpdFacet("Emotional Lability", score)), "s14-el-" + score, 20, repetition(20), "mara", false, null);
            first.add(r.d(0, "peak_intensity"));
            arousal.add(r.max("A", 0, 20));
            sb.append(String.format(Locale.ROOT, "%d, %.4f, %.4f%n", score, r.d(0, "peak_intensity"), r.max("A", 0, 20)));
        }
        Report.println(sb.toString());
        assertThat(first).isSortedAccordingTo(Double::compare).doesNotHaveDuplicates();
        assertThat(arousal).isSortedAccordingTo(Double::compare).doesNotHaveDuplicates();
    }

    @Test
    void positiveReactionFallsMonotonicallyWithAnhedonia() {
        var first = new ArrayList<Double>();
        var pleasure = new ArrayList<Double>();
        var sb = new StringBuilder("S14 anhedonia: score, first praise intensity, highest P over 20 praises\n");
        for (int score : new int[]{10, 30, 50, 70, 90}) {
            var r = run(agent(new AmpdFacet("Anhedonia", score)), "s14-an-" + score, 20, steady(MILD_POS, T_MILD_POS, 20), "sam", false, null);
            first.add(-r.d(0, "peak_intensity"));
            pleasure.add(-r.max("P", 0, 20));
            sb.append(String.format(Locale.ROOT, "%d, %.4f, %.4f%n", score, r.d(0, "peak_intensity"), r.max("P", 0, 20)));
        }
        Report.println(sb.toString());
        assertThat(first).isSortedAccordingTo(Double::compare).doesNotHaveDuplicates();
        assertThat(pleasure).isSortedAccordingTo(Double::compare).doesNotHaveDuplicates();
    }

    @Test
    void theMostReactiveProfileIsBoundedAndNotPinnedOverALongRun() {
        var extreme = agent(new AmpdFacet("Anxiousness", 100), new AmpdFacet("Emotional Lability", 100),
                            new AmpdFacet("Hostility", 100), new AmpdFacet("Depressivity", 100));
        assertThat(negativeGain(extreme)).isEqualTo(1.5);
        var rep = run(extreme, "s14-extreme-rep", 300, repetition(150), "mara", false, null);
        var neg = run(extreme, "s14-extreme-neg", 300, steady(MILD_NEG, T_MILD_NEG, 300), "sam", false, null);
        var shock = run(extreme, "s14-extreme-shock", 60, shock(10), "sam", false, null);
        for (var r : List.of(rep, neg, shock)) {
            assertThat(r.max("peak_intensity", 0, r.rows().size())).isLessThan(1.0);
            assertThat(r.max("A", 0, r.rows().size())).isLessThan(1.0);
            assertThat(r.min("P", 0, r.rows().size())).isGreaterThan(-1.0);
            assertThat(r.min("D", 0, r.rows().size())).isGreaterThan(-1.0);
        }
        Report.println(String.format(Locale.ROOT, "S14 extreme: peak intensity rep %.4f neg %.4f shock %.4f; lowest P %.4f / %.4f / %.4f; highest A %.4f / %.4f / %.4f",
                rep.max("peak_intensity", 0, rep.rows().size()), neg.max("peak_intensity", 0, neg.rows().size()), shock.max("peak_intensity", 0, shock.rows().size()),
                rep.min("P", 0, rep.rows().size()), neg.min("P", 0, neg.rows().size()), shock.min("P", 0, shock.rows().size()),
                rep.max("A", 0, rep.rows().size()), neg.max("A", 0, neg.rows().size()), shock.max("A", 0, shock.rows().size())));
    }

    /** The weakest of a graded series of slights (relevance 0.55, conduciveness -0.40 ... -0.80) that is regulated. */
    static double regulationOnset(AgentDescriptor d) {
        for (int step = 0; step <= 8; step++) {
            final int k = step;
            final double c = -0.40 - 0.05 * k;
            final String key = "graded" + k;
            var r = run(d, "s14-onset", 1, i -> same(key, "Sam brushed you off " + k), "sam", false,
                        m -> m.situation(key, new ScriptedModel.Dims(0.55, c, 0.60, 0.20, 0.10, 1.00, 1.00, 0.30, 0.60)));
            var strategy = r.rows().getFirst().get("reg_strategy");
            if (strategy != null && !strategy.toString().isEmpty()) {return c;}
        }
        return Double.NaN;
    }

    @Test
    void aReactiveAgentIsRegulatedOnASmallerEvent() {
        double neutral = regulationOnset(agent());
        double reactive = regulationOnset(agent(new AmpdFacet("Emotional Lability", 90), new AmpdFacet("Hostility", 90)));
        Report.println(String.format(Locale.ROOT, "S14 regulation onset (conduciveness of the weakest regulated slight): neutral %.2f, reactive %.2f", neutral, reactive));
        assertThat(reactive).isGreaterThan(neutral);
    }

    @Test
    void reactiveRunsReplayExactly() {
        var d = agent(new AmpdFacet("Emotional Lability", 85), new AmpdFacet("Anhedonia", 20));
        var a = run(d, "s14-det-a", 120, alternating(100), "sam", false, null);
        var b = run(d, "s14-det-b", 120, alternating(100), "sam", false, null);
        for (int i = 0; i < 120; i++) {
            for (var c : List.of("P", "A", "D", "peak_intensity", "pool")) {
                assertThat(a.d(i, c)).as(c + " at " + i).isEqualTo(b.d(i, c));
            }
        }
    }

    @Test
    void theComposedGainIsTheSingleDerivedGain() {
        // Emotional Lability reaches nothing else that multiplies the first response: not the habituation
        // rate, and under interaction dynamics only the irritation increment, which is zero before the first
        // insult. So the first insult's intensity is exactly 1 - (1 - i0)^g, with or without dynamics.
        var lab = agent(new AmpdFacet("Emotional Lability", 90));
        double g = negativeGain(lab);
        assertThat(g).isGreaterThan(1.0);
        for (boolean dynamics : new boolean[]{false, true}) {
            double i0 = run(agent(), "s14-g0", 1, repetition(1), "mara", dynamics, null).d(0, "peak_intensity");
            double i1 = run(lab, "s14-g1", 1, repetition(1), "mara", dynamics, null).d(0, "peak_intensity");
            assertThat(i1).as("dynamics " + dynamics).isCloseTo(1.0 - Math.pow(1.0 - i0, g), within(1e-12));
        }
    }
}
