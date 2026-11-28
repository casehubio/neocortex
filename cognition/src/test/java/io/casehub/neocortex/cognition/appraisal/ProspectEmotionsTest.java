package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProspectEmotionsTest {

    private static AppraisalResult appraise(double conduciveness) {
        var dims = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, conduciveness,
                          SecDimensions.URGENCY, 0.5, SecDimensions.CONTROLLABILITY, 0.5);
        var emotions = EmotionMapper.mapEmotions(List.of(new SecResult("test", dims)), "subject");
        return new AppraisalResult(emotions, List.of(), null, null, dims);
    }

    private static List<EmotionType> types(AppraisalResult result) {
        return result.emotions().stream().map(CognitiveEmotion::type).toList();
    }

    @Test
    void goodNewsWithNothingFearedIsNotRelief() {
        var resolved = ProspectEmotions.resolve(appraise(0.8), ProspectEmotions.Prior.NONE);
        assertThat(types(resolved)).contains(EmotionType.JOY)
                                   .doesNotContain(EmotionType.RELIEF, EmotionType.SATISFACTION);
    }

    @Test
    void aFearedOutcomeThatDoesNotArriveIsRelief() {
        var resolved = ProspectEmotions.resolve(appraise(0.8), new ProspectEmotions.Prior(0.7, 0.0));
        assertThat(types(resolved)).contains(EmotionType.RELIEF);
        double relief = resolved.emotions().stream().filter(e -> e.type() == EmotionType.RELIEF)
                                .findFirst().orElseThrow().intensity();
        double weaker = ProspectEmotions.resolve(appraise(0.8), new ProspectEmotions.Prior(0.3, 0.0))
                                        .emotions().stream().filter(e -> e.type() == EmotionType.RELIEF)
                                        .findFirst().orElseThrow().intensity();
        assertThat(relief).as("the more it was feared, the greater the relief").isGreaterThan(weaker);
    }

    @Test
    void aFearedOutcomeThatArrivesIsFearsConfirmed() {
        var resolved = ProspectEmotions.resolve(appraise(-0.8), new ProspectEmotions.Prior(0.7, 0.0));
        assertThat(types(resolved)).contains(EmotionType.FEARS_CONFIRMED).doesNotContain(EmotionType.RELIEF);
    }

    @Test
    void aHopedForOutcomeThatArrivesIsSatisfaction() {
        var resolved = ProspectEmotions.resolve(appraise(0.8), new ProspectEmotions.Prior(0.0, 0.6));
        assertThat(types(resolved)).contains(EmotionType.SATISFACTION).doesNotContain(EmotionType.DISAPPOINTMENT);
    }

    @Test
    void aHopedForOutcomeThatFailsIsDisappointment() {
        var resolved = ProspectEmotions.resolve(appraise(-0.8), new ProspectEmotions.Prior(0.0, 0.6));
        assertThat(types(resolved)).contains(EmotionType.DISAPPOINTMENT);
    }

    @Test
    void badNewsWithNothingHopedForIsNotDisappointment() {
        var resolved = ProspectEmotions.resolve(appraise(-0.8), ProspectEmotions.Prior.NONE);
        assertThat(types(resolved)).doesNotContain(EmotionType.DISAPPOINTMENT, EmotionType.FEARS_CONFIRMED);
        assertThat(resolved.emotions()).isNotEmpty();
    }

    @Test
    void thePriorIsReadFromThePreviousAppraisal() {
        var feared = appraise(-0.8);   // produces FEAR or DISTRESS depending on control
        var withFear = new AppraisalResult(
                List.of(EmotionMapper.emotion(EmotionType.FEAR, 0.6, "s", java.time.Instant.now(), 0.0)),
                List.of(), null, null, feared.secDimensions());
        var prior = ProspectEmotions.Prior.from(withFear);
        assertThat(prior.fear()).isEqualTo(0.6);
        assertThat(prior.hope()).isZero();
        assertThat(ProspectEmotions.Prior.from(null)).isEqualTo(ProspectEmotions.Prior.NONE);
    }
}
