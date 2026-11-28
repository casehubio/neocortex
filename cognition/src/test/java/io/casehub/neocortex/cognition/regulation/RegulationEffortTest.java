package io.casehub.neocortex.cognition.regulation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Regulation effort is proportional to how far the felt emotion is above the target, and zero below it. */
class RegulationEffortTest {

    @Test
    void anEmotionAtOrBelowTheTargetNeedsNoEffort() {
        for (int k = 0; k <= 30; k++) {
            double i = k / 100.0;
            assertThat(EmotionRegulationTickParticipant.effort(i, 0.0)).as("intensity %.2f", i).isZero();
        }
    }

    @Test
    void effortRisesMonotonicallyWithTheExcess() {
        double previous = 0.0;
        for (double i = 0.31; i <= 1.0; i += 0.01) {
            double e = EmotionRegulationTickParticipant.effort(i, 0.2);
            assertThat(e).as("intensity %.2f", i).isGreaterThan(previous);
            previous = e;
        }
        assertThat(EmotionRegulationTickParticipant.effort(1.0, 0.0)).isCloseTo(0.5, org.assertj.core.data.Offset.offset(1e-12));
    }

    @Test
    void aFadingEmotionDrawsLessEffortNotMore() {
        // The audit's habituating reproach: 0.56, 0.294, 0.006.
        double a = EmotionRegulationTickParticipant.effort(0.56, 0.0);
        double b = EmotionRegulationTickParticipant.effort(0.294, 0.0);
        double c = EmotionRegulationTickParticipant.effort(0.006, 0.0);
        assertThat(a).isGreaterThan(b);
        assertThat(b).isZero();
        assertThat(c).isZero();
    }
}
