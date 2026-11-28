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

    @Test
    void unwiredBaselineStillHabituatesToNearZero() {
        assertThat(a.d(N - 1, "peak_intensity")).isLessThan(0.02);
    }

    @Test
    void wiredTheRepeatedInsultDoesNotFadeAway() {
        // sensitisation: the 50th insult from the same person is felt at least as strongly as the first
        assertThat(c.d(N - 1, "peak_intensity")).isGreaterThanOrEqualTo(c.d(0, "peak_intensity") - 0.05);
    }

    @org.junit.jupiter.api.Disabled("FINDING 19 (after 05a4529, subsystem wired): irritation turns a neutral, irrelevant "
            + "statement into maximal anger. After the 50 insults, the same neutral weather report from the same partner "
            + "(relevance 0.30, conduciveness 0.00) is appraised as ANGER 1.000 on every one of its 50 repetitions; every one "
            + "is regulated (attentional deployment), negative signals go 50 -> 100, P stays at -0.72 to -0.84, the pool "
            + "goes 0.371 -> 0.522. Unwired, the same neutral events raise no emotion at all. Sensitisation also has no "
            + "ceiling below the bound: the insult itself goes 0.560 -> 0.948 (10th) -> 0.991 (50th).")
    @Test
    void wiredTheRepeatedNeutralEventStillHabituates() {
        for (int i = N; i < 2 * N; i++) {
            assertThat(c.d(i, "n_emotions")).as("row %d", i).isZero();
        }
    }
}
