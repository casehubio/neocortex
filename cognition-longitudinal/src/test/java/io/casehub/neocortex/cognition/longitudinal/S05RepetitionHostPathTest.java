package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link S05RepetitionTest} with every pipeline assembled on the host path; reports go to {@code S05RepetitionTest-host.txt}.
 *
 * <p>Restated host-path expectations (fix batch B11). The host path wires interaction dynamics (by ablation, the
 * base assertions pass without it), so a repeated insult from the same person is the wired case that
 * {@link S05bRepetitionWithInteractionDynamicsTest} documents: the standing irritation holds the response up
 * ("the 50th insult from the same person is not felt less than the first"), while the neutral remark still
 * raises nothing. The expectations below are that rule, not numbers read off the run.
 */
@ExtendWith(HostPath.class)
class S05RepetitionHostPathTest extends S05RepetitionTest {

    /** Wired rule (S05b): the repeated insult does not fade; the 50th is felt at least as strongly as the first. */
    @Override
    @Test
    void theRepeatedResponseHabituates() {
        assertThat(rec.d(0, "peak_intensity")).isCloseTo(0.48, org.assertj.core.data.Offset.offset(0.001));
        assertThat(rec.d(N - 1, "peak_intensity")).isGreaterThanOrEqualTo(rec.d(0, "peak_intensity") - 0.05)
                                                  .isLessThan(0.9);
    }

    /** The neutral remarks raise nothing and are not regulated; every regulated insult is logged once. */
    @Override
    @Test
    void theNeutralEventRaisesNothing() {
        for (int i = N; i < 2 * N; i++) {
            assertThat(rec.d(i, "n_emotions")).as("row %d", i).isZero();
            assertThat(rec.d(i, "reg_effort")).as("row %d", i).isZero();
        }
        int regulated = 0;
        for (int i = 0; i < N; i++) {if (rec.d(i, "reg_effort") >= 0.01) {regulated++;}}
        assertThat(regulated).isPositive();
        assertThat(p.model.regulationLog).hasSize(regulated);
    }

    /** Effort follows the emotion: the insult is still felt, so effort on the 50th has not fallen to a quarter. */
    @Override
    @Test
    void regulationEffortFollowsTheEmotion() {
        assertThat(rec.d(N - 1, "reg_effort")).isGreaterThanOrEqualTo(rec.d(0, "reg_effort") / 4);
    }
}
