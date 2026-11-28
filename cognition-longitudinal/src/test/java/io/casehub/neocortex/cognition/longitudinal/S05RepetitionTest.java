package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 5: the same aversive event from the same partner 50 times (one a minute), then the same neutral
 * event 50 times, then 60 quiet minutes. A baseline before any sensitisation or patience mechanism.
 *
 * <p>Habituation recovers on a 30-minute half-life measured with {@code Instant.now()}, which the harness
 * cannot advance; in this run the repetitions are milliseconds apart in wall time, so habituation is at its
 * strongest possible (no spontaneous recovery between repetitions).
 */
class S05RepetitionTest {

    static final int N = 50, TOTAL = 160;
    static Recorder rec;
    static LongRunPipeline p;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        rec = new Recorder("s05-repetition");
        var stream = repetition(N);
        for (int i = 0; i < TOTAL; i++) {
            double depletionBefore = p.pool.currentDepletion(AGENT, LongRunPipeline.TENANT);
            String o = stream.apply(i);
            p.step(AGENT, MINUTE, o, o != null ? "mara" : null);
            var row = p.snapshot(AGENT, "mara");
            row.putAll(capsSummary(p));
            row.put("reg_effort", regulationEffort(p, depletionBefore));
            rec.add(row);
        }
        rec.write();
        Report.println("S05\n" + rec.csv(0, TOTAL, 7, "tick", "peak_emotion", "peak_intensity", "reg_effort",
                "pool", "P", "A", "um_neg", "um_pos", "um_familiarity", "um_stage", "tom_valence", "tom_positive",
                "drive_affiliation", "drive_competence", "hab_max_count", "caps_max_w"));
    }

    /** EmotionRegulationTickParticipant's effort, recomputed from the fresh appraisal (0 if there was none). */
    static double regulationEffort(LongRunPipeline p, double depletion) {
        var fresh = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT);
        if (fresh.isEmpty()) {return 0.0;}
        // The participant's own formula (was a copy of the old |intensity - 0.3| form).
        double peak = fresh.get().emotions().stream()
                .filter(e -> e.pad().pleasure() <= 0 || e.intensity() > 0.75)
                .mapToDouble(e -> e.intensity()).max().orElse(0.0);
        return io.casehub.neocortex.cognition.regulation.EmotionRegulationTickParticipant.effort(peak, depletion);
    }

    @Test
    void theRepeatedResponseHabituates() {
        assertThat(rec.d(0, "peak_intensity")).isCloseTo(0.56, org.assertj.core.data.Offset.offset(0.001));
        assertThat(rec.d(N - 1, "peak_intensity")).isLessThan(0.02);
        // monotone fall
        for (int i = 1; i < N; i++) {
            assertThat(rec.d(i, "peak_intensity")).isLessThanOrEqualTo(rec.d(i - 1, "peak_intensity") + 1e-9);
        }
    }

    @Test
    void theNeutralEventRaisesNothing() {
        for (int i = N; i < 2 * N; i++) {
            assertThat(rec.d(i, "n_emotions")).isZero();
            assertThat(rec.d(i, "reg_effort")).isZero();
        }
        // Was hasSize(N): every habituated insult was regulated. Now only the insults still
        // felt above regulation's target intensity are, so fewer than N; none of the neutral ones.
        int regulated = 0;
        for (int i = 0; i < N; i++) {if (rec.d(i, "reg_effort") >= 0.01) {regulated++;}}
        assertThat(regulated).isLessThan(N);
        assertThat(p.model.regulationLog).hasSize(regulated);
    }

    // Was finding 8 of the audit; fixed by counting only the excess above regulation's target intensity.
    @Test
    void regulationEffortFollowsTheEmotion() {
        assertThat(rec.d(N - 1, "reg_effort")).isLessThan(rec.d(0, "reg_effort") / 4);
    }

    @Disabled("FINDING 9: an insult repeated 50 times makes the insulter more familiar. Once habituation brings the "
            + "felt valence inside the +/-0.05 band, CognitionCore.deriveQualitySignal records each further insult as "
            + "NEUTRAL; UserModelOrchestrator.computeFamiliarity rises with neutral exchanges. Negative signals stop at 14; "
            + "familiarity goes 0.103 (insult 8) -> 0.356 (insult 50) -> 0.422 and the stage goes stranger -> acquaintance -> familiar during the insults "
            + "and the following neutral events.")
    @Test
    void aRepeatedInsultDoesNotBuildFamiliarity() {
        assertThat(rec.d(N - 1, "um_neg")).isGreaterThanOrEqualTo(N - 1);
        assertThat(rec.d(N - 1, "um_familiarity")).isLessThan(rec.d(5, "um_familiarity"));
    }

    @Disabled("FINDING 10: the theory-of-mind impression reads the insulter as POSITIVE (dominant, positive 0.452) "
            + " for all 50 insults. TheoryOfMindBridge.behaviorDistribution counts the agent's own ANTAGONISM "
            + "and DOMINANCE tendencies as APPROACH_LIKE evidence about the other person, and approach maps to the other "
            + "being in a positive state.")
    @Test
    void theInsulterIsNotReadAsPositive() {
        for (int i = 0; i < N; i++) {
            assertThat(rec.at(i).get("tom_valence")).as("row %d", i).isNotEqualTo("POSITIVE");
        }
    }
}
