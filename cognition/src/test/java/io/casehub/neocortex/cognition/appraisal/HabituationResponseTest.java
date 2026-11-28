package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HabituationResponseTest {

    private static AppraisalResult appraisal(double intensity) {
        var emotion = new CognitiveEmotion(EmotionType.REPROACH, intensity, "s", Instant.now(),
                                           EmotionSource.INTRINSIC, new PadProjection(-0.4, 0.2, 0.1));
        return new AppraisalResult(List.of(emotion), List.of(), HabituationState.empty(), null);
    }

    @Test
    void theFirstPresentationIsNotReduced() {
        assertThat(HabituationResponse.apply(appraisal(0.5), 0, 0.2).emotions().getFirst().intensity()).isEqualTo(0.5);
    }

    @Test
    void theResponseFallsWithEachRepetition() {
        double previous = 0.5;
        for (int n = 1; n <= 10; n++) {
            double now = HabituationResponse.apply(appraisal(0.5), n, 0.2).emotions().getFirst().intensity();
            assertThat(now).isLessThan(previous);
            previous = now;
        }
        assertThat(previous).isLessThan(0.2);
    }

    @Test
    void weakResponsesHabituateFasterThanStrongOnes() {
        double weak   = HabituationResponse.remainingFraction(0.2, 5, 0.2);
        double strong = HabituationResponse.remainingFraction(0.9, 5, 0.2);
        assertThat(weak).isLessThan(strong);
        assertThat(HabituationResponse.remainingFraction(1.0, 50, 0.2))
                .as("a maximal response does not habituate").isEqualTo(1.0);
    }

    @Test
    void aFasterHabituatorLosesTheResponseSooner() {
        assertThat(HabituationResponse.remainingFraction(0.5, 5, 0.3))
                .isLessThan(HabituationResponse.remainingFraction(0.5, 5, 0.1));
    }

    @Test
    void theResponseRecoversWhenTheStimulusIsWithheld() {
        assertThat(HabituationResponse.effectiveRepetitions(8, Duration.ZERO)).isEqualTo(8.0);
        assertThat(HabituationResponse.effectiveRepetitions(8, HabituationResponse.RECOVERY_HALF_LIFE))
                .isCloseTo(4.0, within(1e-9));
        assertThat(HabituationResponse.effectiveRepetitions(8, Duration.ofDays(1))).isLessThan(0.001);
    }

    @Test
    void moodProjectionIsReducedWithTheEmotion() {
        var reduced = HabituationResponse.apply(appraisal(0.5), 4, 0.2).emotions().getFirst();
        double f = reduced.intensity() / 0.5;
        assertThat(reduced.pad().pleasure()).isCloseTo(-0.4 * f, within(1e-9));
    }
}
