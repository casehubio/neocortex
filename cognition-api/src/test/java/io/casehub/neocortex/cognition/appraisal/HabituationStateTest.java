package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.HabituationConfig;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class HabituationStateTest {

    @Test
    void emptyState() {
        var state = HabituationState.empty();
        assertThat(state.observationCounts()).isEmpty();
        assertThat(state.noveltyScores()).isEmpty();
    }

    @Test
    void withObservationIncrementsCount() {
        var state = HabituationState.empty()
                .withObservation("abc", 0.9)
                .withObservation("abc", 0.7);
        assertThat(state.observationCounts().get("abc")).isEqualTo(2);
        assertThat(state.noveltyScores().get("abc")).isCloseTo(0.7, within(0.001));
    }

    @Test
    void immutability() {
        var s1 = HabituationState.empty();
        var s2 = s1.withObservation("x", 0.5);
        assertThat(s1.observationCounts()).isEmpty();
        assertThat(s2.observationCounts().get("x")).isEqualTo(1);
    }

    @Test
    void multipleDistinctObservations() {
        var state = HabituationState.empty()
                .withObservation("a", 1.0)
                .withObservation("b", 0.8);
        assertThat(state.observationCounts()).hasSize(2);
        assertThat(state.noveltyScores()).hasSize(2);
    }

    @Test
    void habituationConfigDefaults() {
        var config = HabituationConfig.defaults();
        assertThat(config.habituationRate()).isCloseTo(0.2, within(0.001));
        assertThat(config.noveltyThreshold()).isCloseTo(0.3, within(0.001));
        assertThat(config.repetitionTolerance()).isCloseTo(5.0, within(0.001));
        // domainModulation: removed 2026-12-12 (B7), restored 2026-12-13 under the provenance rule. The assertion
        // is the pre-removal one.
        assertThat(config.domainModulation()).isEmpty();
    }

    /** A6: an observation whose appraisal gave no novelty is counted, and writes no novelty score. */
    @Test
    void anObservationWithNoNoveltyIsCountedAndWritesNoScore() {
        var state = HabituationState.empty().withObservation("abc").withObservation("abc");
        assertThat(state.observationCounts()).containsExactly(entry("abc", 2));
        assertThat(state.noveltyScores()).as("absent novelty is not a score").isEmpty();
    }

    /** A6: an earlier novelty score survives a later observation that gave none. */
    @Test
    void anObservationWithNoNoveltyKeepsTheEarlierScore() {
        var state = HabituationState.empty().withObservation("abc", 0.7).withObservation("abc");
        assertThat(state.observationCounts()).containsExactly(entry("abc", 2));
        assertThat(state.noveltyScores()).containsExactly(entry("abc", 0.7));
    }
}
