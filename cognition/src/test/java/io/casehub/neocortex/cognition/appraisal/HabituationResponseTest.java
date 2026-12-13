package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The habituation law: a fixed share of the emotion per repetition, one constant per valence, scaled by the agent's
 * rate relative to the neutral rate. Until 2026-12-13 this class tested the law it replaced,
 * {@code (1 − rate × (1 − intensity))^repetitions}; its two properties of that law (a weak response falls faster
 * than a strong one; a response at full intensity does not fall) are replaced below by the corresponding
 * properties of the new one. Cause: {@code docs/research/2026-12-13-habituation-experiment-protocol.md}.
 */
class HabituationResponseTest {

    private static final double NEGATIVE = HabituationResponse.NEGATIVE_SHARE_PER_REPETITION;
    private static final double POSITIVE = HabituationResponse.POSITIVE_SHARE_PER_REPETITION;
    private static final double NEUTRAL = HabituationResponse.NEUTRAL_RATE;

    private static AppraisalResult appraisal(EmotionType type, double intensity) {
        var emotion = new CognitiveEmotion(type, intensity, "s", Instant.now(),
                                           EmotionSource.INTRINSIC, new PadProjection(-0.4, 0.2, 0.1));
        return new AppraisalResult(List.of(emotion), List.of(), HabituationState.empty(), null);
    }

    private static AppraisalResult appraisal(double intensity) {
        return appraisal(EmotionType.REPROACH, intensity);
    }

    @Test
    void theConstantsAreTheProtocolsNumbers() {
        // docs/research/2026-12-13-habituation-experiment-protocol.md, section 13, R5.
        assertThat(NEGATIVE).isEqualTo(0.017);
        assertThat(POSITIVE).isEqualTo(0.04);
    }

    @Test
    void zeroRepetitionsChangesNothing() {
        var in = appraisal(0.5);
        assertThat(HabituationResponse.apply(in, 0, 0.2)).isSameAs(in);
        for (var type : EmotionType.values()) {
            assertThat(HabituationResponse.remainingFraction(type, 0, 0.3)).as(type.name()).isEqualTo(1.0);
        }
    }

    @Test
    void theResponseFallsWithEachRepetition() {
        double previous = 0.5;
        for (int n = 1; n <= 10; n++) {
            double now = HabituationResponse.apply(appraisal(0.5), n, 0.2).emotions().getFirst().intensity();
            assertThat(now).isLessThan(previous);
            previous = now;
        }
        // Re-pinned 2026-12-13. Old: below 0.2 after ten repetitions (the replaced law gave 0.5 x 0.9^10 = 0.174).
        // New: 0.5 x (1 - 0.017)^10 = 0.4212. Cause: docs/research/2026-12-13-habituation-experiment-protocol.md.
        assertThat(previous).isCloseTo(0.5 * Math.pow(1 - 0.017, 10), within(1e-12));
        assertThat(previous).isCloseTo(0.4212, within(0.0001));
    }

    /** Replaces {@code weakResponsesHabituateFasterThanStrongOnes}: the share no longer depends on intensity. */
    @Test
    void theSameShareIsLostAtAnyIntensity() {
        for (var type : List.of(EmotionType.REPROACH, EmotionType.JOY)) {
            double fraction = HabituationResponse.remainingFraction(type, 5, 0.2);
            for (double intensity : new double[]{0.05, 0.2, 0.5, 0.9, 1.0}) {
                double out = HabituationResponse.apply(appraisal(type, intensity), 5, 0.2).emotions().getFirst().intensity();
                assertThat(out / intensity).as(type + " at " + intensity).isCloseTo(fraction, within(1e-12));
            }
        }
        assertThat(HabituationResponse.apply(appraisal(1.0), 50, 0.2).emotions().getFirst().intensity())
                .as("an emotion at full intensity fades like any other").isCloseTo(Math.pow(1 - NEGATIVE, 50), within(1e-12));
    }

    @Test
    void aPositiveEmotionLosesMoreThanANegativeOne() {
        assertThat(POSITIVE).isGreaterThan(NEGATIVE);
        for (var type : EmotionType.values()) {
            boolean positive = AlmaPadTable.project(type, 1.0).pleasure() > 0;
            assertThat(HabituationResponse.sharePerRepetition(type, NEUTRAL)).as(type.name())
                    .isEqualTo(positive ? POSITIVE : NEGATIVE);
        }
        assertThat(HabituationResponse.remainingFraction(EmotionType.JOY, 5, 0.2))
                .isLessThan(HabituationResponse.remainingFraction(EmotionType.DISTRESS, 5, 0.2));
        // The outcomes of a prospect are classed by the sign of their pleasure like every other emotion.
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.RELIEF, NEUTRAL)).isEqualTo(POSITIVE);
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.SATISFACTION, NEUTRAL)).isEqualTo(POSITIVE);
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.FEARS_CONFIRMED, NEUTRAL)).isEqualTo(NEGATIVE);
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.DISAPPOINTMENT, NEUTRAL)).isEqualTo(NEGATIVE);
    }

    /** The zero-pleasure branch of the law has no emotion to act on; this fails when one is added. */
    @Test
    void everyEmotionTypeHasNonZeroPleasure() {
        for (var type : EmotionType.values()) {
            assertThat(AlmaPadTable.project(type, 1.0).pleasure()).as(type.name()).isNotEqualTo(0.0);
        }
    }

    @Test
    void theShareScalesWithTheRate() {
        for (var type : List.of(EmotionType.DISTRESS, EmotionType.JOY)) {
            double neutral = HabituationResponse.sharePerRepetition(type, 0.2);
            assertThat(HabituationResponse.sharePerRepetition(type, 0.1)).isCloseTo(neutral / 2, within(1e-15));
            assertThat(HabituationResponse.sharePerRepetition(type, 0.3)).isCloseTo(neutral * 1.5, within(1e-15));
            assertThat(HabituationResponse.sharePerRepetition(type, 0.3) / HabituationResponse.sharePerRepetition(type, 0.1))
                    .as("bold against conservative").isCloseTo(3.0, within(1e-12));
            assertThat(HabituationResponse.sharePerRepetition(type, 0.0)).isEqualTo(0.0);
            assertThat(HabituationResponse.remainingFraction(type, 5, 0.0)).isEqualTo(1.0);
            assertThat(HabituationResponse.sharePerRepetition(type, 1000.0)).as("kept in [0, 1]").isEqualTo(1.0);
            assertThat(HabituationResponse.sharePerRepetition(type, -1.0)).as("kept in [0, 1]").isEqualTo(0.0);
        }
    }

    @Test
    void aFasterHabituatorLosesTheResponseSooner() {
        assertThat(HabituationResponse.remainingFraction(EmotionType.REPROACH, 5, 0.3))
                .isLessThan(HabituationResponse.remainingFraction(EmotionType.REPROACH, 5, 0.1));
    }

    @Test
    void theNeutralRateGivesExactlyTheConstants() {
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.DISTRESS, NEUTRAL)).isEqualTo(NEGATIVE);
        assertThat(HabituationResponse.sharePerRepetition(EmotionType.JOY, NEUTRAL)).isEqualTo(POSITIVE);
        assertThat(HabituationResponse.remainingFraction(EmotionType.DISTRESS, 1, NEUTRAL)).isEqualTo(1 - NEGATIVE);
        assertThat(HabituationResponse.remainingFraction(EmotionType.JOY, 1, NEUTRAL)).isEqualTo(1 - POSITIVE);
    }

    @Test
    void theNeutralRateIsTheDefaultRateAndTheRateDerivedForANeutralProfile() {
        assertThat(NEUTRAL).isEqualTo(HabituationConfig.defaults().habituationRate());
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising");
        var derived = CognitiveDerivationEngine.derive(DescriptorView.of("neutral", axes, List.of(), List.of()));
        assertThat(derived.cognitiveResourceDefaults().habituationConfig().habituationRate()).isEqualTo(NEUTRAL);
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
        assertThat(f).isCloseTo(Math.pow(1 - NEGATIVE, 4), within(1e-12));
        assertThat(reduced.pad().pleasure()).isCloseTo(-0.4 * f, within(1e-9));
        assertThat(reduced.pad().arousal()).isCloseTo(0.2 * f, within(1e-9));
        assertThat(reduced.pad().dominance()).isCloseTo(0.1 * f, within(1e-9));
    }

    @Test
    void eachEmotionOfAnAppraisalIsReducedByItsOwnShare() {
        var joy = new CognitiveEmotion(EmotionType.JOY, 0.6, "s", Instant.now(), EmotionSource.INTRINSIC,
                                       AlmaPadTable.project(EmotionType.JOY, 0.6));
        var distress = new CognitiveEmotion(EmotionType.DISTRESS, 0.6, "s", Instant.now(), EmotionSource.INTRINSIC,
                                            AlmaPadTable.project(EmotionType.DISTRESS, 0.6));
        var out = HabituationResponse.apply(
                new AppraisalResult(List.of(joy, distress), List.of(), HabituationState.empty(), null), 3, 0.2).emotions();
        assertThat(out.get(0).intensity()).isCloseTo(0.6 * Math.pow(1 - POSITIVE, 3), within(1e-12));
        assertThat(out.get(1).intensity()).isCloseTo(0.6 * Math.pow(1 - NEGATIVE, 3), within(1e-12));
    }
}
