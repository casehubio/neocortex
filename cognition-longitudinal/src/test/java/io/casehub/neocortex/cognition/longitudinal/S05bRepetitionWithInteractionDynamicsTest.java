package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.function.Consumer;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 5 again, side by side, on the cognition build that adds interaction dynamics (05a4529):
 *
 * <ul>
 *   <li><b>A</b>: the subsystem not wired, appraisal on the wall clock (the {@link S05RepetitionTest} baseline);</li>
 *   <li><b>B</b>: not wired, but the appraisal participant on the simulated clock, so habituation recovers between
 *       repetitions one minute apart (wiring the subsystem does this too, so B separates the two effects);</li>
 *   <li><b>C</b>: wired, {@code new InteractionDynamics(InteractionDynamicsConfig.defaults(), clock)}.</li>
 * </ul>
 */
class S05bRepetitionWithInteractionDynamicsTest {

    static final int N = 50, TOTAL = 160;
    static Recorder a, b, c;

    @BeforeAll
    static void run() {
        a = variant("s05b-A-unwired", false, null);
        b = variant("s05b-B-unwired-simclock", false, p -> p.appraisal().setClock(p.clock));
        c = variant("s05b-C-wired", true, null);
        var sb = new StringBuilder("row,A_peak,B_peak,C_peak,A_effort,B_effort,C_effort,A_P,B_P,C_P,A_A,B_A,C_A,"
                                   + "A_pool,C_pool,A_neg,C_neg,A_fam,C_fam,A_stage,C_stage,A_tom,C_tom\n");
        for (int i : new int[]{0, 1, 4, 9, 19, 29, 39, 49, 59, 99, 159}) {
            sb.append(String.format(Locale.ROOT,
                    "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%s,%s,%.3f,%.3f,%s,%s,%s,%s%n",
                    i, a.d(i, "peak_intensity"), b.d(i, "peak_intensity"), c.d(i, "peak_intensity"),
                    a.d(i, "reg_effort"), b.d(i, "reg_effort"), c.d(i, "reg_effort"),
                    a.d(i, "P"), b.d(i, "P"), c.d(i, "P"), a.d(i, "A"), b.d(i, "A"), c.d(i, "A"),
                    a.d(i, "pool"), c.d(i, "pool"), a.at(i).get("um_neg"), c.at(i).get("um_neg"),
                    a.d(i, "um_familiarity"), c.d(i, "um_familiarity"), a.at(i).get("um_stage"), c.at(i).get("um_stage"),
                    a.at(i).get("tom_valence"), c.at(i).get("tom_valence")));
        }
        Report.println("S05b\n" + sb);
        Report.println("S05b C interaction state\n" + c.csv(0, TOTAL, 1, "tick", "peak_emotion", "peak_intensity", "irritation",
                "patience", "sensitisation", "trajectory", "boredom", "P", "A", "D", "pool"));
    }

    static Recorder variant(String name, boolean wired, Consumer<LongRunPipeline> setup) {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model, CognitionConfig.all(), wired);
        p.addAgent(AGENT, Profiles.NEUTRAL);
        p.initialiseCaps(AGENT);
        if (setup != null) {setup.accept(p);}
        var rec = new Recorder(name);
        var stream = repetition(N);
        for (int i = 0; i < TOTAL; i++) {
            double depletionBefore = p.pool.currentDepletion(AGENT, LongRunPipeline.TENANT);
            String o = stream.apply(i);
            p.step(AGENT, MINUTE, o, o != null ? "mara" : null);
            var row = p.snapshot(AGENT, "mara");
            row.put("reg_effort", S05RepetitionTest.regulationEffort(p, depletionBefore));
            if (LongRunPipeline.tryField(p.core, "interactionDynamics")
                    instanceof io.casehub.neocortex.cognition.interaction.InteractionDynamics dyn) {
                var pat = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara");
                row.put("irritation", pat.map(x -> x.effectiveIrritation()).orElse(Double.NaN));
                row.put("patience", pat.map(x -> x.patience()).orElse(Double.NaN));
                row.put("sensitisation", pat.map(x -> x.sensitisation()).orElse(Double.NaN));
                row.put("trajectory", pat.map(x -> x.trajectory().name()).orElse(""));
                row.put("boredom", dyn.boredom(AGENT, LongRunPipeline.TENANT));
            }
            rec.add(row);
        }
        rec.write();
        return rec;
    }

    // Was unwiredBaselineStillHabituatesToNearZero, "below 0.02 at the 50th" (2026-12-13): that was the replaced
    // law's own output and has no source (protocol docs/research/2026-12-13-habituation-experiment-protocol.md,
    // sections 13 and 15). Now: the unwired response falls at every repetition and the 50th is what the law gives.
    @Test
    void unwiredBaselineFallsWithEveryRepetitionAsTheLawGives() {
        for (int i = 1; i < N; i++) {
            assertThat(a.d(i, "peak_intensity")).as("row %d", i).isLessThan(a.d(i - 1, "peak_intensity"));
        }
        assertThat(a.d(N - 1, "peak_intensity")).isCloseTo(a.d(0, "peak_intensity") * S05RepetitionTest.lawRemainingAt(N),
                                                           org.assertj.core.data.Offset.offset(1e-6));
    }

    // Was FINDING 23 (scripted vectors re-based on recorded real-model replies): the 50th insult was felt at 0.35
    // against 0.48 for the first. Trace (Findings2223TraceTest): irritation built (0.15 -> 0.84) and patience wore
    // (1.0 -> 0.26), but the felt response is the anger family, and standing irritation reached it only as a gain on
    // the habituating reproach (and as anger when the appraisal held no anger-family emotion at all), so a reproach
    // habituated to 0.35 took the standing anger down with it; the agent would have felt 0.59 anger with no reproach
    // at all. Fixed: irritation voiced as anger is a floor on the anger the act produces (InteractionModulation.amplify).
    // The property, as dual-process theory and the triggered-displaced-aggression findings support it: the specific
    // evaluation may habituate, but under continued provocation the standing state holds the response up, so the
    // 50th insult from the same person is not felt less than the first; it is felt as the anger of the standing state.
    @Test
    void wiredTheRepeatedInsultDoesNotFadeAway() {
        // sensitisation: the 50th insult from the same person is felt at least as strongly as the first
        assertThat(c.d(N - 1, "peak_intensity")).isGreaterThanOrEqualTo(c.d(0, "peak_intensity") - 0.05);
    }

    // Was finding 19 of the audit; fixed by reading provocation from the act as appraised and bounding the
    // anger amplification. The assertion was "no emotion at all on any repetition"; the property is that
    // the repeated neutral remark habituates: just after the insults an impatient agent may be mildly put
    // out by it (distress near 0.06), never angry, and the response fades to nothing with repetition.
    @Test
    void wiredTheRepeatedNeutralEventStillHabituates() {
        for (int i = N; i < 2 * N; i++) {
            assertThat(c.d(i, "peak_intensity")).as("row %d", i).isLessThan(0.1);
            assertThat(c.at(i).get("peak_emotion")).as("row %d", i).isNotIn("REPROACH", "HATE", "RESENTMENT");
            // Since the ramps (fix 5): the scripted neutral remark's controllability 0.50 is exactly the anger
            // threshold, so a remark the impatient agent finds mildly bad is half anger, half distress (0.058
            // each at row 50, against distress 0.074 before). Never more than that.
            if ("ANGER".equals(c.at(i).get("peak_emotion"))) {
                assertThat(c.d(i, "peak_intensity")).as("row %d", i).isLessThan(0.06);
            }
            if (i > N) {assertThat(c.d(i, "peak_intensity")).as("row %d", i).isLessThanOrEqualTo(c.d(i - 1, "peak_intensity") + 1e-9);}
        }
        for (int i = N + 20; i < 2 * N; i++) {
            assertThat(c.d(i, "n_emotions")).as("row %d", i).isZero();
        }
    }

    // Repeated provocation still builds irritation and wears patience, with room left at the end.
    @Test
    void wiredIrritationKeepsRisingWithoutReachingTheCeiling() {
        assertThat(c.d(N - 1, "irritation")).isGreaterThan(c.d(4, "irritation") + 0.1).isLessThan(0.9);
        assertThat(c.d(N - 1, "patience")).isLessThan(c.d(4, "patience")).isGreaterThan(0.05);
        assertThat(c.d(N - 1, "peak_intensity")).isLessThan(0.9);
    }

    // The slow state, not only the spike: after a run of insults a mild provocation from the same person is felt
    // more than the same mild provocation met with no history. Provocation lowers the threshold for the next one:
    // a mild trigger after a provocation produces more aggression than the same trigger alone (triggered displaced
    // aggression, Miller, Pedersen, Earleywine & Pollock 2003; rumination about the provocation strengthens it,
    // Bushman, Bonacci, Pedersen, Vasquez & Miller 2005, where the trigger had no effect on unprovoked participants).
    @Test
    void wiredAMildProvocationAfterTheInsultsIsFeltMoreThanWithoutThem() {
        double fresh = mildAfter(0);
        double after = mildAfter(20);
        Report.println(String.format(Locale.ROOT, "S05b mild provocation: fresh %.3f, after 20 insults %.3f", fresh, after));
        assertThat(after).isGreaterThan(fresh + 0.05);
    }

    static double mildAfter(int insults) {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model, CognitionConfig.all(), true);
        p.addAgent(AGENT, Profiles.NEUTRAL);
        p.initialiseCaps(AGENT);
        for (int i = 0; i < insults; i++) {
            p.step(AGENT, MINUTE, Situations.same(Situations.AVERSIVE, Situations.T_AVERSIVE), "mara");
        }
        p.step(AGENT, MINUTE, Situations.same(Situations.MILD_NEG, Situations.T_MILD_NEG), "mara");
        return ((Number) p.snapshot(AGENT, "mara").get("peak_intensity")).doubleValue();
    }
}
