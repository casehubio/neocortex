package io.casehub.neocortex.cognition.habit;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HabitReliabilityComputerTest {

    private static final HabitConfig CONFIG = HabitConfig.defaults();

    @Test
    void parseFingerprint_roundTrip() {
        var result = HabitReliabilityComputer.parseFingerprint("physical_threat:0.80|powerlessness:0.55");
        assertEquals(2, result.size());
        assertEquals(0.80, result.get("physical_threat"), 0.001);
        assertEquals(0.55, result.get("powerlessness"), 0.001);
    }

    @Test
    void parseFingerprint_null_returnsEmpty() {
        assertTrue(HabitReliabilityComputer.parseFingerprint(null).isEmpty());
    }

    @Test
    void parseFingerprint_empty_returnsEmpty() {
        assertTrue(HabitReliabilityComputer.parseFingerprint("").isEmpty());
    }

    @Test
    void cosineSimilarity_identicalVectors() {
        var v = Map.of("a", 0.8, "b", 0.6);
        assertEquals(1.0, HabitReliabilityComputer.cosineSimilarity(v, v), 0.001);
    }

    @Test
    void cosineSimilarity_orthogonalVectors() {
        var a = Map.of("x", 1.0);
        var b = Map.of("y", 1.0);
        assertEquals(0.0, HabitReliabilityComputer.cosineSimilarity(a, b), 0.001);
    }

    @Test
    void cosineSimilarity_proportionalVectors() {
        var a = Map.of("a", 0.8, "b", 0.6);
        var b = Map.of("a", 0.4, "b", 0.3);
        assertEquals(1.0, HabitReliabilityComputer.cosineSimilarity(a, b), 0.001);
    }

    @Test
    void cosineSimilarity_emptyVector_returnsZero() {
        assertEquals(0.0, HabitReliabilityComputer.cosineSimilarity(Map.of(), Map.of("a", 1.0)), 0.001);
    }

    @Test
    void cosineSimilarity_partialOverlap() {
        var a = Map.of("x", 0.8, "y", 0.6);
        var b = Map.of("x", 0.8, "z", 0.6);
        double expected = (0.8 * 0.8) / (Math.sqrt(0.64 + 0.36) * Math.sqrt(0.64 + 0.36));
        assertEquals(expected, HabitReliabilityComputer.cosineSimilarity(a, b), 0.001);
    }

    @Test
    void compute_noExperience_zeroReliability() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 0, 0.5, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void compute_fullHabit_highReliability() {
        var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55", 15, 0.85, arousal, CONFIG);
        assertTrue(result > 0.7, "Expected automatic band, got " + result);
    }

    @Test
    void compute_highArousal_suppressesHabit() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.9, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.85, arousal, CONFIG);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_baselineRelativeArousal_anxiousCharacter() {
        var current = Map.of("physical_threat", 0.8);
        var calmArousal = new ArousalContext(0.5, 0.1);
        var anxiousArousal = new ArousalContext(0.5, 0.5);
        double calmResult = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.85, calmArousal, CONFIG);
        double anxiousResult = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.85, anxiousArousal, CONFIG);
        assertTrue(anxiousResult > calmResult,
                "Anxious character (baseline 0.5) at arousal 0.5 should have higher habit reliability "
                        + "than calm character (baseline 0.1) at arousal 0.5: anxious=" + anxiousResult + " calm=" + calmResult);
    }

    @Test
    void compute_nullFingerprint_zeroReliability() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, null, 15, 0.85, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void compute_zeroStrength_zeroReliability() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.0, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void compute_poorContextMatch_lowReliability() {
        var current = Map.of("rejection", 0.8, "social_isolation", 0.6);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55", 15, 0.85, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void smoothstep_belowRange_zero() {
        assertEquals(0.0, HabitReliabilityComputer.smoothstep(-0.5), 0.001);
    }

    @Test
    void smoothstep_aboveRange_one() {
        assertEquals(1.0, HabitReliabilityComputer.smoothstep(1.5), 0.001);
    }

    @Test
    void smoothstep_midpoint() {
        assertEquals(0.5, HabitReliabilityComputer.smoothstep(0.5), 0.001);
    }

    @Test
    void smoothstep_monotonic() {
        double prev = 0;
        for (int i = 1; i <= 10; i++) {
            double x = i / 10.0;
            double val = HabitReliabilityComputer.smoothstep(x);
            assertTrue(val >= prev, "smoothstep should be monotonic: f(" + x + ")=" + val + " < f(" + (x - 0.1) + ")=" + prev);
            prev = val;
        }
    }

    @Test
    void withOverrides_nullDefaults_returnsSame() {
        var config = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);
        assertSame(config, config.withOverrides(null));
    }

    @Test
    void withOverrides_partialOverride_merges() {
        var config    = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);
        var overrides = new io.casehub.neocortex.cognitive.index.HabitDefaults(5, null, 0.4, null);
        var resolved  = config.withOverrides(overrides);
        assertEquals(5, resolved.habitThreshold());
        assertEquals(0.3, resolved.arousalOnset());
        assertEquals(0.4, resolved.arousalWidth());
        assertTrue(resolved.enabled());
        assertEquals(0.7, resolved.automaticBand());
        assertEquals(0.3, resolved.pullBand());
        assertEquals(0.15, resolved.maxOnsetReduction());
    }

    @Test
    void withOverrides_fullOverride() {
        var config    = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);
        var overrides = new io.casehub.neocortex.cognitive.index.HabitDefaults(5, 0.5, 0.4, 0.25);
        var resolved  = config.withOverrides(overrides);
        assertEquals(5, resolved.habitThreshold());
        assertEquals(0.5, resolved.arousalOnset());
        assertEquals(0.4, resolved.arousalWidth());
        assertEquals(0.25, resolved.maxOnsetReduction());
    }

    @Test
    void compute_badOutcomeEma_lowersReliabilityUnderArousal() {
        var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
        var arousal = new ArousalContext(0.2, 0);
        var config  = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

        double goodResult = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55",
                15, 0.85, arousal, config, 1.0);
        double badResult = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55",
                15, 0.85, arousal, config, 0.0);

        assertTrue(goodResult > badResult,
                   "Bad outcome EMA should lower reliability: good=" + goodResult + " bad=" + badResult);
    }

    @Test
    void compute_goodOutcomeEma_matchesExistingBehaviour() {
        var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
        var arousal = new ArousalContext(0.2, 0);
        var config  = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

        double withEma = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55",
                15, 0.85, arousal, config, 1.0);
        double without = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80|powerlessness:0.55",
                15, 0.85, arousal, config);

        assertEquals(withEma, without, 1e-9,
                     "contextOutcomeEma=1.0 should match the no-arg overload");
    }

    @Test
    void compute_zeroArousal_outcomeEmaHasNoEffect() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0, 0);
        var config  = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

        double good = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.85, arousal, config, 1.0);
        double bad = HabitReliabilityComputer.compute(
                current, "physical_threat:0.80", 15, 0.85, arousal, config, 0.0);

        assertEquals(good, bad, 1e-9,
                     "At zero arousal, outcome EMA should have no effect on reliability");
    }

}
