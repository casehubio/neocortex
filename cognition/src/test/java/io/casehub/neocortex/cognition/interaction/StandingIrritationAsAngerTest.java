package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Standing irritation toward a partner is expressed as anger whenever a provoking act meets it, whatever
 * else the appraisal holds (finding 23 of the longitudinal audit). Before, it was expressed only when the
 * appraisal produced no anger-family emotion at all, so a weak, habituated reproach suppressed it: an agent
 * that also felt a little reproach felt less anger than one that felt none. Dual-process theory (Groves &amp;
 * Thompson 1970, secondary descriptions) has the state process contribute to the response alongside the
 * habituating pathway; the state's own expression is therefore a floor on the anger it produces.
 */
class StandingIrritationAsAngerTest {

    static final Instant NOW = Instant.parse("2026-01-05T08:00:00Z");

    static InteractionDynamics.Assessment assessment(double irritation, double sensitisation) {
        return new InteractionDynamics.Assessment("a", "t", "b", NOW, "x", ExchangeAct.STATEMENT, true,
                0.0, 0, 0, false, 0.6, false, 0, 1.0, false, 1,
                irritation, 0.0, irritation, 0.4, sensitisation, 0.0, 1.0, 1.0, 0.0);
    }

    static InteractionDynamics.Provocation provocation(double p) {
        return new InteractionDynamics.Provocation(p, 1.0, p, p);
    }

    static CognitiveEmotion e(EmotionType t, double i) {
        return new CognitiveEmotion(t, i, "b", NOW, EmotionSource.INTRINSIC, AlmaPadTable.project(t, i));
    }

    static AppraisalResult appraisal(CognitiveEmotion... emotions) {
        return new AppraisalResult(List.of(emotions), List.of(), HabituationState.empty(), null, Map.of());
    }

    static double anger(AppraisalResult r) {
        return r.emotions().stream().filter(x -> x.type() == EmotionType.ANGER)
                .mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    static double angerFamilyPeak(AppraisalResult r) {
        return r.emotions().stream().filter(x -> InteractionDynamics.ANGER_FAMILY.contains(x.type()))
                .mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    static AppraisalResult amplify(AppraisalResult r, double irritation, double sensitisation, double p) {
        return InteractionModulation.amplify(r, assessment(irritation, sensitisation), provocation(p),
                InteractionDynamicsConfig.defaults(), "b", NOW);
    }

    @Test
    void aWeakReproachDoesNotLowerTheAngerStandingIrritationProduces() {
        var none = amplify(appraisal(e(EmotionType.DISTRESS, 0.05)), 0.84, 5.2, 0.61);
        var weakReproach = amplify(appraisal(e(EmotionType.DISTRESS, 0.05), e(EmotionType.REPROACH, 0.2)), 0.84, 5.2, 0.61);
        System.out.printf("[standing] anger with no anger-family emotion %.3f, with a 0.2 reproach %.3f%n",
                          anger(none), anger(weakReproach));
        assertThat(anger(none)).isGreaterThan(0.3);
        assertThat(angerFamilyPeak(weakReproach)).isGreaterThanOrEqualTo(angerFamilyPeak(none) - 1e-12);
        assertThat(anger(weakReproach)).isCloseTo(anger(none), org.assertj.core.data.Offset.offset(1e-12));
    }

    @Test
    void aStrongerAppraisedAngerIsLeftAsAmplified() {
        // The floor never lowers an emotion: an appraised anger above the state's expression keeps its amplified value.
        var r = amplify(appraisal(e(EmotionType.ANGER, 0.8)), 0.3, 1.0, 0.5);
        var expected = InteractionModulation.raise(0.8, InteractionModulation.angerGain(assessment(0.3, 1.0), provocation(0.5),
                                                                                        InteractionDynamicsConfig.defaults()));
        assertThat(anger(r)).isEqualTo(expected);
    }

    @Test
    void theFloorIsMonotonicInIrritationAndProvocationAndBoundedByTheProvocation() {
        double prev = -1;
        for (int k = 0; k <= 20; k++) {
            double irr = k / 20.0;
            double a = anger(amplify(appraisal(e(EmotionType.REPROACH, 0.1)), irr, 3.0, 0.6));
            assertThat(a).as("irr %.2f", irr).isGreaterThanOrEqualTo(prev - 1e-12).isLessThanOrEqualTo(0.6);
            prev = a;
        }
        prev = -1;
        for (int k = 0; k <= 20; k++) {
            double p = k / 20.0;
            double a = anger(amplify(appraisal(e(EmotionType.REPROACH, 0.1)), 0.8, 3.0, p));
            assertThat(a).as("p %.2f", p).isGreaterThanOrEqualTo(prev - 1e-12).isLessThanOrEqualTo(p + 1e-12);
            prev = a;
        }
    }

    @Test
    void withoutAnyAngerFamilyEmotionTheResultIsAsBefore() {
        // The branch that already voiced irritation as anger when the appraisal gave no anger-family emotion.
        var r = amplify(appraisal(e(EmotionType.DISTRESS, 0.05)), 0.5, 2.0, 0.4);
        double sens = 1.0 + InteractionModulation.sharedExtra(InteractionDynamicsConfig.defaults().sensitisationCeiling()
                                                              * (1.0 - Math.exp(-InteractionModulation.SENSITISATION_RATE * 2.0)));
        assertThat(anger(r)).isEqualTo(0.4 * InteractionModulation.raise(0.5, sens));
        var list = new ArrayList<>(r.emotions());
        assertThat(list).hasSize(2);
    }

    @Test
    void belowTheGatesNothingIsAdded() {
        var r = amplify(appraisal(e(EmotionType.REPROACH, 0.3)), 0.1, 2.0, 0.6);
        assertThat(anger(r)).isZero();
        r = amplify(appraisal(e(EmotionType.REPROACH, 0.3)), 0.8, 2.0, 0.05);
        assertThat(anger(r)).isZero();
    }
}
