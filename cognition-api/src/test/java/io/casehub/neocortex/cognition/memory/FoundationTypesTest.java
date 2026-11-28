package io.casehub.neocortex.cognition.memory;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FoundationTypesTest {


    @Test
    void oldUnaccessedMemoryScoresBelowEvictionThreshold() {
        double score = RetentionScore.compute(
                "c1", "e1",
                1.0,    // confidence (high)
                0.0,    // recencyFactor (very old)
                0.0,    // frequencyFactor (never accessed)
                1.0,    // trustFactor (default)
                RetentionConfig.DEFAULT
                                             ).composite();
        assertThat(score).isLessThan(RetentionConfig.DEFAULT.retentionThreshold());
    }

    @Test
    void retentionScoreComputation() {
        var config = new RetentionConfig(0.1, 1.0, 1.0);
        var score = RetentionScore.compute("c1", "e1", 0.8, 0.6, 0.5, 0.9, config);
        assertThat(score.composite()).isBetween(0.0, 1.0);
        assertThat(score.caseId()).isEqualTo("c1");
        assertThat(score.entityId()).isEqualTo("e1");
        assertThat(score.confidence()).isEqualTo(0.8);
        assertThat(score.recencyFactor()).isEqualTo(0.6);
    }

    @Test
    void retentionScoreWeightedMean() {
        var config = new RetentionConfig(0.1, 2.0, 1.0);
        var score = RetentionScore.compute("c1", "e1", 0.0, 0.3, 0.5, 0.5, config);
        // base = (2.0*0.3 + 1.0*0.5) / 3.0 = 0.367; no importance, so composite = 0.367 * trust 0.5
        assertThat(score.composite()).isCloseTo(0.183, org.assertj.core.data.Offset.offset(0.005));
    }

    @Test
    void aFreshUnremarkableMemoryIsKept() {
        // Importance of neutral text is about 0.15. It was stored a moment ago.
        var score = RetentionScore.compute("c1", "e1", 0.15, 1.0, 0.0, 1.0, RetentionConfig.DEFAULT);
        assertThat(score.composite()).isGreaterThan(0.9);
    }

    @Test
    void anUnremarkableMemorySurvivesSeveralHalfLives() {
        // One, two and three half-lives old: still above the 0.1 eviction threshold.
        for (double recency : new double[]{0.5, 0.25, 0.125}) {
            var score = RetentionScore.compute("c1", "e1", 0.15, recency, 0.0, 1.0, RetentionConfig.DEFAULT);
            assertThat(score.composite()).isGreaterThan(RetentionConfig.DEFAULT.retentionThreshold());
        }
        // Five half-lives: gone.
        var old = RetentionScore.compute("c1", "e1", 0.15, Math.pow(0.5, 5), 0.0, 1.0, RetentionConfig.DEFAULT);
        assertThat(old.composite()).isLessThan(RetentionConfig.DEFAULT.retentionThreshold());
    }

    @Test
    void importanceSlowsForgettingInsteadOfGatingIt() {
        double recency = Math.pow(0.5, 6);   // six half-lives
        var neutral   = RetentionScore.compute("c1", "e1", 0.15, recency, 0.0, 1.0, RetentionConfig.DEFAULT);
        var important = RetentionScore.compute("c2", "e1", 0.9, recency, 0.0, 1.0, RetentionConfig.DEFAULT);
        assertThat(neutral.composite()).isLessThan(RetentionConfig.DEFAULT.retentionThreshold());
        assertThat(important.composite()).isGreaterThan(0.4);
    }

    @Test
    void retentionFallsMonotonicallyWithAge() {
        double previous = 1.1;
        for (int halfLives = 0; halfLives <= 12; halfLives++) {
            double c = RetentionScore.compute("c", "e", 0.3, Math.pow(0.5, halfLives), 0.0, 1.0,
                                              RetentionConfig.DEFAULT).composite();
            assertThat(c).isLessThan(previous);
            previous = c;
        }
    }

    @Test
    void retentionConfigValidatesAllWeightsZero() {
        assertThatThrownBy(() -> new RetentionConfig(0.1, 0.0, 0.0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void retentionConfigRejectsNegativeThreshold() {
        assertThatThrownBy(() -> new RetentionConfig(-0.1, 1.0, 1.0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void retentionConfigRejectsThresholdAboveOne() {
        assertThatThrownBy(() -> new RetentionConfig(1.1, 1.0, 1.0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void retentionConfigDefaultHasExpectedValues() {
        assertThat(RetentionConfig.DEFAULT.retentionThreshold()).isEqualTo(0.1);
        assertThat(RetentionConfig.DEFAULT.recencyWeight()).isEqualTo(1.0);
    }

    @Test
    void hygieneTickSealedVariants() {
        HygieneTick idle = new HygieneTick.Idle("no memories");
        HygieneTick completed = new HygieneTick.Completed(2, 3, 10, List.of());
        HygieneTick failed = new HygieneTick.Failed("store error");
        assertThat(idle).isInstanceOf(HygieneTick.Idle.class);
        assertThat(completed).isInstanceOf(HygieneTick.Completed.class);
        assertThat(failed).isInstanceOf(HygieneTick.Failed.class);
        assertThat(((HygieneTick.Completed) completed).consolidated()).isEqualTo(2);
        assertThat(((HygieneTick.Completed) completed).evicted()).isEqualTo(3);
        assertThat(((HygieneTick.Completed) completed).totalScored()).isEqualTo(10);
    }

    @Test
    void maintenanceTickSealedVariants() {
        var hygiene = new HygieneTick.Completed(0, 0, 5, List.of());
        var completed = new MaintenanceTick.Completed(hygiene, 3, 1, List.of());
        var failed = new MaintenanceTick.Failed("reflection", "timeout");
        assertThat(completed.hygiene()).isEqualTo(hygiene);
        assertThat(completed.reflectionsGenerated()).isEqualTo(3);
        assertThat(completed).isInstanceOf(MaintenanceTick.class);
        assertThat(failed.stage()).isEqualTo("reflection");
        assertThat(failed.reason()).isEqualTo("timeout");
    }

    @Test
    void hygieneEventSealedVariants() {
        var score = RetentionScore.compute("c1", "e1", 0.1, 0.1, 0.1, 0.1,
                new RetentionConfig(0.5, 1.0, 1.0));
        HygieneEvent evicted = new HygieneEvent.MemoryEvicted("c1", score);
        HygieneEvent consolidated = new HygieneEvent.MemoryConsolidated("m1", List.of("s1", "s2"));
        HygieneEvent reflected = new HygieneEvent.ReflectionGenerated("a1", "insight");
        var violation = new IntegrityViolation("c1", ViolationType.ORPHANED_SUPERSESSION, "detail", false);
        HygieneEvent detected = new HygieneEvent.IntegrityViolationDetected(violation);
        assertThat(evicted).isInstanceOf(HygieneEvent.MemoryEvicted.class);
        assertThat(consolidated).isInstanceOf(HygieneEvent.MemoryConsolidated.class);
        assertThat(reflected).isInstanceOf(HygieneEvent.ReflectionGenerated.class);
        assertThat(detected).isInstanceOf(HygieneEvent.IntegrityViolationDetected.class);
    }

    @Test
    void violationTypeCoversAllExpected() {
        assertThat(ViolationType.values()).containsExactlyInAnyOrder(
                ViolationType.ORPHANED_SUPERSESSION,
                ViolationType.DUPLICATE_CASE,
                ViolationType.MISSING_FEATURES,
                ViolationType.UNPROCESSED_STALE,
                ViolationType.SEMANTIC_CONFLICT);
    }

    @Test
    void integrityViolationRejectsNulls() {
        assertThatThrownBy(() -> new IntegrityViolation(null, ViolationType.DUPLICATE_CASE, "d", false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IntegrityViolation("c1", null, "d", false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IntegrityViolation("c1", ViolationType.DUPLICATE_CASE, null, false))
                .isInstanceOf(NullPointerException.class);
    }
}
