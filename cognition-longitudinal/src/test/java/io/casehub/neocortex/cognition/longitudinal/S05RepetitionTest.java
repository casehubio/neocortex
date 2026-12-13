package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 5: the same aversive event from the same partner 50 times (one a minute), then the same neutral
 * event 50 times, then 60 quiet minutes. A baseline before any sensitisation or patience mechanism.
 *
 * <p>Habituation recovers on a 30-minute half-life measured on the pipeline's clock, which each step advances by
 * one minute. So a little is recovered between repetitions: the 50th insult counts as 49 × 0.5^(1/30) = 47.9
 * earlier repetitions, not 49 (see {@link #lawRemainingAt}).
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
            int regulationCalls = p.model.regulationLog.size(), copingCalls = p.model.copingLog.size();
            p.step(AGENT, MINUTE, o, o != null ? "mara" : null);
            var row = p.snapshot(AGENT, "mara");
            // who acted on this tick's emotion: model calls made by ordinary regulation and by a coping episode
            row.put("regulation_calls", p.model.regulationLog.size() - regulationCalls);
            row.put("coping_calls", p.model.copingLog.size() - copingCalls);
            row.putAll(capsSummary(p));
            row.put("reg_effort", regulationEffort(p, depletionBefore));
            rec.add(row);
        }
        rec.write();
        Report.println("S05\n" + rec.csv(0, TOTAL, 7, "tick", "peak_emotion", "peak_intensity", "reg_effort",
                "pool", "P", "A", "um_neg", "um_pos", "um_familiarity", "um_acquaintance", "um_stage", "tom_valence", "tom_positive",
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

    /**
     * What the habituation law leaves of the first insult at the {@code n}-th, one a minute, at the neutral rate:
     * computed from {@code HabituationResponse}, not read off a run.
     */
    static double lawRemainingAt(int n) {
        double repetitions = io.casehub.neocortex.cognition.appraisal.HabituationResponse.effectiveRepetitions(n - 1, MINUTE);
        return io.casehub.neocortex.cognition.appraisal.HabituationResponse.remainingFraction(
                io.casehub.neocortex.cognitive.EmotionType.REPROACH, repetitions,
                io.casehub.neocortex.cognition.appraisal.HabituationResponse.NEUTRAL_RATE);
    }

    /** A mild insult (REPROACH 0.56 at most) is not a situation that engages the stress mode. */
    @Test
    void aMildInsultDoesNotEngageStress() {
        assertThat(rec.max("sit_stress", 0, TOTAL)).isLessThan(0.5);
    }

    @Test
    void theRepeatedResponseHabituates() {
        // 0.48 on the re-based insult (reproach: relevance 0.60 × (1 − external standards 0.20)); was 0.56 on the
        // vector before the re-basing (Situations.registerBeforeRebase). The property is the fall, not the number.
        assertThat(rec.d(0, "peak_intensity")).isCloseTo(0.48, org.assertj.core.data.Offset.offset(0.001));
        // Was "below 0.02 at the 50th" (2026-12-13): that was the replaced law's own output and has no source; the
        // published benchmark shows a fall of a few percent of the scale per repetition (protocol
        // docs/research/2026-12-13-habituation-experiment-protocol.md, sections 13 and 15). Now: the 50th is what
        // the law gives for 49 earlier insults a minute apart.
        assertThat(rec.d(N - 1, "peak_intensity")).isCloseTo(rec.d(0, "peak_intensity") * lawRemainingAt(N),
                                                             org.assertj.core.data.Offset.offset(1e-6));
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

    // Was finding 9 of the audit: familiarity grew with exposure to someone who only insulted the agent,
    // 0.071 (insult 5) -> 0.208 (50) -> 0.339 (after the 50 neutral remarks), because every exchange, an
    // insult included, earned the mere-exposure half of the tone term. Fixed by separating acquaintance (how
    // much the agent has seen of the other, which does grow) from familiarity (how warmly it holds them, which
    // the stage tiers read): an unpleasant exchange earns no exposure credit. Familiarity is at its floor from
    // the first insult, so the old strict "below the value after insult 5" is now "never above it, and zero".
    @Test
    void aRepeatedInsultDoesNotBuildFamiliarity() {
        assertThat(rec.d(N - 1, "um_neg")).isGreaterThanOrEqualTo(N - 1);
        for (int i = 2; i < N; i++) {
            assertThat(rec.d(i, "um_familiarity")).as("familiarity, row %d", i)
                                                   .isLessThanOrEqualTo(rec.d(i - 1, "um_familiarity"));
            assertThat(rec.d(i, "um_acquaintance")).as("acquaintance, row %d", i)
                                                    .isGreaterThan(rec.d(i - 1, "um_acquaintance"));
        }
        assertThat(rec.d(N - 1, "um_familiarity")).isLessThanOrEqualTo(rec.d(5, "um_familiarity")).isZero();
        assertThat(rec.d(N - 1, "um_acquaintance")).isGreaterThan(0.8);
        // The neutral remarks that follow are mere exposure, but they start from the hostile history.
        assertThat(rec.d(2 * N - 1, "um_familiarity")).isLessThan(rec.d(N - 1, "um_acquaintance") / 4);
        assertThat(rec.at(TOTAL - 1).get("um_stage")).isEqualTo("stranger");
    }

    // Was finding 10 of the audit; fixed by no longer counting the agent's own antagonism and dominance as
    // evidence that the other person is approaching (TheoryOfMindBridge.APPROACH_LIKE).
    @Test
    void theInsulterIsNotReadAsPositive() {
        for (int i = 0; i < N; i++) {
            assertThat(rec.at(i).get("tom_valence")).as("row %d", i).isNotEqualTo("POSITIVE");
        }
    }
}
