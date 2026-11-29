package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ReactivityGainTest {

    static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    static CognitiveEmotion e(EmotionType t, double i) {
        return new CognitiveEmotion(t, i, "s", NOW, EmotionSource.INTRINSIC, AlmaPadTable.project(t, i));
    }

    static AppraisalResult result(CognitiveEmotion... es) {
        return new AppraisalResult(List.of(es), List.of(), HabituationState.empty(), "n", java.util.Map.of("relevance", 0.5));
    }

    static AppraisalWeights w(double neg, double pos) {
        return new AppraisalWeights(1, 1, 1, 1, 1, neg, pos);
    }

    @Test
    void neutralGainLeavesTheResultUntouched() {
        var r = result(e(EmotionType.ANGER, 0.56), e(EmotionType.JOY, 0.3));
        assertThat(ReactivityGain.apply(r, AppraisalWeights.NEUTRAL)).isSameAs(r);
        assertThat(ReactivityGain.apply(r, null)).isSameAs(r);
        assertThat(ReactivityGain.apply(r, new AppraisalWeights(1.3, 1, 0.7, 1, 1))).as("other weights do not act here").isSameAs(r);
    }

    @Test
    void negativeGainScalesNegativeEmotionsByTheirHeadroomAndLeavesPositiveOnes() {
        var r = ReactivityGain.apply(result(e(EmotionType.ANGER, 0.56), e(EmotionType.JOY, 0.3)), w(1.3, 1.0));
        assertThat(r.emotions().get(0).intensity()).isCloseTo(1 - Math.pow(0.44, 1.3), within(1e-12));
        assertThat(r.emotions().get(1).intensity()).isEqualTo(0.3);
        var lower = ReactivityGain.apply(result(e(EmotionType.FEAR, 0.56)), w(0.6, 1.0));
        assertThat(lower.emotions().get(0).intensity()).isCloseTo(1 - Math.pow(0.44, 0.6), within(1e-12)).isLessThan(0.56);
    }

    @Test
    void positiveGainMirrors() {
        var r = ReactivityGain.apply(result(e(EmotionType.ANGER, 0.56), e(EmotionType.JOY, 0.3)), w(1.0, 1.4));
        assertThat(r.emotions().get(0).intensity()).isEqualTo(0.56);
        assertThat(r.emotions().get(1).intensity()).isCloseTo(1 - Math.pow(0.7, 1.4), within(1e-12));
    }

    @Test
    void padIsScaledWithIntensity() {
        var before = e(EmotionType.FEAR, 0.4);
        var after = ReactivityGain.apply(result(before), w(1.5, 1.0)).emotions().getFirst();
        double f = after.intensity() / before.intensity();
        assertThat(after.pad().pleasure()).isCloseTo(before.pad().pleasure() * f, within(1e-12));
        assertThat(after.pad().arousal()).isCloseTo(before.pad().arousal() * f, within(1e-12));
        assertThat(after.pad().dominance()).isCloseTo(before.pad().dominance() * f, within(1e-12));
    }

    @Test
    void monotonicInTheGainAndNeverPinned() {
        double prev = 0.0;
        for (double g = 0.5; g <= 1.5001; g += 0.1) {
            double i = ReactivityGain.apply(result(e(EmotionType.DISTRESS, 0.5)), w(g, 1)).emotions().getFirst().intensity();
            assertThat(i).isGreaterThan(prev).isLessThan(1.0);
            prev = i;
        }
        // Applied to its own output again and again, a strong response approaches but never reaches 1.
        var r = result(e(EmotionType.FEAR, 0.9));
        for (int k = 0; k < 5; k++) {r = ReactivityGain.apply(r, w(1.5, 1));}
        assertThat(r.emotions().getFirst().intensity()).isLessThan(1.0);
    }

    @Test
    void prospectOutcomesAreLeftAloneBecauseTheirPriorAlreadyCarriesTheGain() {
        var r = ReactivityGain.apply(result(e(EmotionType.FEARS_CONFIRMED, 0.5), e(EmotionType.RELIEF, 0.4),
                                            e(EmotionType.DISAPPOINTMENT, 0.3), e(EmotionType.SATISFACTION, 0.2)), w(1.5, 1.5));
        assertThat(r.emotions()).extracting(CognitiveEmotion::intensity).containsExactly(0.5, 0.4, 0.3, 0.2);
    }

    @Test
    void theRestOfTheResultIsKept() {
        var r = result(e(EmotionType.ANGER, 0.5));
        var out = ReactivityGain.apply(r, w(1.2, 1));
        assertThat(out.secDimensions()).isEqualTo(r.secDimensions());
        assertThat(out.narrative()).isEqualTo(r.narrative());
        assertThat(out.updatedHabituation()).isEqualTo(r.updatedHabituation());
        assertThat(out.actionTendencies()).isEqualTo(r.actionTendencies());
    }
}
