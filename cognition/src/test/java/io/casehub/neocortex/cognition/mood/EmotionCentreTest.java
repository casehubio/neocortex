package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Regulating one emotion takes back at most what it added to the appraisal's mood signal. */
class EmotionCentreTest {

    static CognitiveEmotion e(EmotionType t, double i) {
        return new CognitiveEmotion(t, i, "s", Instant.EPOCH, EmotionSource.INTRINSIC, AlmaPadTable.project(t, i));
    }

    @Test
    void regulatingTheAngerOfAnInsultLeavesTheSignalNegative() {
        var emotions = List.of(e(EmotionType.ANGER, 0.65), e(EmotionType.REPROACH, 0.6), e(EmotionType.FEAR, 0.4));
        var before = EmotionCentre.of(emotions);
        var shift = EmotionCentre.shiftWhenRegulated(emotions, EmotionType.ANGER, 0.28);
        assertThat(before[0]).isNegative();
        // The net mood signal of appraisal plus regulation keeps the appraisal's sign on every axis.
        for (int axis = 0; axis < 3; axis++) {
            assertThat(Math.signum(before[axis] + shift[axis])).as("axis %d", axis).isIn(Math.signum(before[axis]), 0.0);
        }
    }

    /**
     * SignalTraceTest's betrayal tick: the dominant but milder REPROACH coped to zero beside a harsher FEAR.
     * Taking the change in the mean moved pleasure toward FEAR (further down); the contract is that the
     * shift only takes back REPROACH's own contribution, so on every axis it is opposite in sign to
     * REPROACH's PAD and no larger than its contribution.
     */
    @Test
    void regulatingAMilderDominantEmotionNeverPushesTheSignalFurtherIntoItsOwnDirection() {
        var reproach = e(EmotionType.REPROACH, 0.64);
        var emotions = List.of(reproach, e(EmotionType.FEAR, 0.5), e(EmotionType.DISTRESS, 0.3));
        double total = emotions.stream().mapToDouble(CognitiveEmotion::intensity).sum();
        var shift = EmotionCentre.shiftWhenRegulated(emotions, EmotionType.REPROACH, 0.0);
        double[] pad = {reproach.pad().pleasure(), reproach.pad().arousal(), reproach.pad().dominance()};
        for (int axis = 0; axis < 3; axis++) {
            assertThat(shift[axis] * pad[axis]).as("axis %d moves opposite to the regulated emotion", axis).isLessThanOrEqualTo(0.0);
            assertThat(Math.abs(shift[axis])).as("axis %d at most its contribution", axis)
                    .isLessThanOrEqualTo(reproach.intensity() * Math.abs(pad[axis]) / total + 1e-12);
        }
        assertThat(shift[0]).isPositive();
    }

    @Test
    void regulatingTheOnlyEmotionAwayTakesBackExactlyWhatItAdded() {
        var emotions = List.of(e(EmotionType.ANGER, 0.9));
        var before = EmotionCentre.of(emotions);
        var shift = EmotionCentre.shiftWhenRegulated(emotions, EmotionType.ANGER, 0.0);
        for (int axis = 0; axis < 3; axis++) {assertThat(before[axis] + shift[axis]).isCloseTo(0.0, within(1e-12));}
    }
}
