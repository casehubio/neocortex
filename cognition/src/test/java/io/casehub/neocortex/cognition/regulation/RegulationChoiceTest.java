package io.casehub.neocortex.cognition.regulation;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RegulationChoiceTest {

    @Test
    void probabilitiesFollowTheSoftmaxOfStrength() {
        var p = RegulationChoice.probabilities(Map.of("a", 0.5, "b", 0.4), 0.05);
        assertThat(p.get("a") / p.get("b")).isCloseTo(Math.exp(2.0), within(1e-9));
        assertThat(p.values().stream().mapToDouble(Double::doubleValue).sum()).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void aClearLeaderIsChosenNearlyAlwaysAndAFallenStrategyLessAndLess() {
        int leader = 0;
        for (long c = 0; c < 1000; c++) {
            if ("a".equals(RegulationChoice.choose(Map.of("a", 0.56, "b", 0.30, "c", 0.20), 0.05,
                                                   RegulationChoice.draw("x", "t", c)))) {leader++;}
        }
        assertThat(leader).isGreaterThan(980);
        int fallen = 0;
        for (long c = 0; c < 1000; c++) {
            if ("a".equals(RegulationChoice.choose(Map.of("a", 0.15, "b", 0.33, "c", 0.22), 0.05,
                                                   RegulationChoice.draw("x", "t", c)))) {fallen++;}
        }
        assertThat(fallen).isLessThan(40);   // expected about 21 in 1000
    }

    @Test
    void theDrawIsDeterministicAndDependsOnAgentAndCounter() {
        assertThat(RegulationChoice.draw("x", "t", 7)).isEqualTo(RegulationChoice.draw("x", "t", 7));
        assertThat(RegulationChoice.draw("x", "t", 7)).isNotEqualTo(RegulationChoice.draw("x", "t", 8));
        assertThat(RegulationChoice.draw("x", "t", 7)).isNotEqualTo(RegulationChoice.draw("y", "t", 7));
        var draws = new ArrayList<Double>();
        for (long c = 0; c < 10_000; c++) {draws.add(RegulationChoice.draw("x", "t", c));}
        assertThat(draws).allMatch(u -> u >= 0.0 && u < 1.0);
        assertThat(draws.stream().mapToDouble(Double::doubleValue).average().orElseThrow()).isCloseTo(0.5, within(0.02));
    }

    @Test
    void nothingToChooseFromGivesNull() {
        assertThat(RegulationChoice.choose(Map.of(), 0.05, 0.3)).isNull();
    }

    private static RegulationOutcome outcome(EmotionRegulationStrategy s, double effectiveness, int minute) {
        return new RegulationOutcome(s, effectiveness, Instant.parse("2026-01-01T00:00:00Z").plusSeconds(60L * minute));
    }

    @Test
    void thePriorYieldsOnlyAfterItsPickFailedOnEachOfItsLastThreeUses() {
        var ad = EmotionRegulationStrategy.ATTENTIONAL_DEPLOYMENT;
        var cc = EmotionRegulationStrategy.COGNITIVE_CHANGE;
        // most recent first
        assertThat(RegulationCapacityModulator.yieldsToFeedback(
                List.of(outcome(ad, 0.2, 5), outcome(cc, 0.9, 4), outcome(ad, 0.2, 3), outcome(ad, 0.1, 2)), ad)).isTrue();
        assertThat(RegulationCapacityModulator.yieldsToFeedback(
                List.of(outcome(ad, 0.2, 5), outcome(ad, 0.7, 4), outcome(ad, 0.2, 3)), ad)).isFalse();
        assertThat(RegulationCapacityModulator.yieldsToFeedback(
                List.of(outcome(ad, 0.2, 5), outcome(ad, 0.2, 4)), ad)).isFalse();
        assertThat(RegulationCapacityModulator.yieldsToFeedback(List.of(), ad)).isFalse();
    }
}
