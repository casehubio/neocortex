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

    @Test
    void regulatingTheOnlyEmotionAwayTakesBackExactlyWhatItAdded() {
        var emotions = List.of(e(EmotionType.ANGER, 0.9));
        var before = EmotionCentre.of(emotions);
        var shift = EmotionCentre.shiftWhenRegulated(emotions, EmotionType.ANGER, 0.0);
        for (int axis = 0; axis < 3; axis++) {assertThat(before[axis] + shift[axis]).isCloseTo(0.0, within(1e-12));}
    }
}
