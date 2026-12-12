package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.core.CognitionCore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A6: a check an appraisal leaves out is absent, the same way in every consumer. Before: the LLM parser
 * recorded an absent novelty as 1.0 (fully new) for habituation while {@link EmotionMapper} read it as 0.0
 * (fully familiar, which fires an interruption tendency), and the mood appraisal read an absent axis as 0.0
 * and could not read ".5" or exponents.
 */
class AbsentDimensionTest {

    @Test
    void anAbsentNoveltyFiresNoNoveltyTendency() {
        var dims = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, -0.6, SecDimensions.CONTROLLABILITY, 0.7);
        var tendencies = EmotionMapper.mapTendencies(List.of(new SecResult("llm", dims)));
        assertThat(tendencies).extracting(ActionTendency::readiness)
                              .doesNotContain(ActionReadiness.INTERRUPTION, ActionReadiness.ATTENDING);
    }

    @Test
    void aGivenLowNoveltyStillInterrupts() {
        var dims = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.1);
        assertThat(EmotionMapper.mapTendencies(List.of(new SecResult("llm", dims))))
                .extracting(ActionTendency::readiness).contains(ActionReadiness.INTERRUPTION);
    }

    @Test
    void anAbsentNoveltyIsCountedButNotScoredForHabituation() {
        var json = """
                {"narrative": "n", "dimensions": {"relevance": 0.8, "conduciveness": -0.6}}""";
        var result = LlmAppraisalStrategyTest.stubStrategy(json)
                .appraise(LlmAppraisalStrategyTest.context("Mara mocked you", List.of()));
        var hab = result.updatedHabituation();
        assertThat(hab.observationCounts()).hasSize(1);
        assertThat(hab.noveltyScores()).as("absent novelty is not recorded as a score").isEmpty();
    }

    @Test
    void moodReplyReadsJsonNumbersAndKeepsAbsentAxesAbsent() {
        var reply = CognitionCore.parseMoodReply("Here: {\"pleasure\": -.25, \"arousal\": 1e-1, \"cause\": \"teasing\"}");
        assertThat(reply).isNotNull();
        assertThat(reply.pleasure()).isEqualTo(-0.25);
        assertThat(reply.arousal()).isEqualTo(0.1);
        assertThat(reply.dominance()).as("absent").isNull();
        assertThat(reply.cause()).isEqualTo("teasing");
        assertThat(CognitionCore.parseMoodReply("{\"cause\": \"x\"}")).as("no axis at all is no signal").isNull();
    }
}
