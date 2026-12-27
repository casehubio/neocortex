package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.GraduationContext;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultGraduationScorerTest {

    private final DefaultGraduationScorer scorer = new DefaultGraduationScorer(3,
            0.5, 0.5, 5, 10);

    private Memory memory(double confidence) {
        return new Memory("m1", Subject.of("person", "alice"),
            new MemoryDomain("experience"), "t1", null,
            "observation text", Map.of(), Instant.now(),
            Confidence.unknown(confidence), null, null, null, null, Set.of());
    }

    @Test
    void belowCorroborationThreshold_returnsZero() {
        assertEquals(0.0, scorer.score(memory(0.9),
            new GraduationContext(2, 0, 5, 3, "t1", null)));
    }

    @Test
    void atCorroborationThreshold_combinesEvidenceWithCorroboration() {
        double evidence = scorer.computeEvidence(5, 3);
        assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.9),
            new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
    }

    @Test
    void aboveCorroborationThreshold_moreCorroborationRaisesTheScore() {
        double evidence = scorer.computeEvidence(5, 3);
        assertEquals(DefaultGraduationScorer.expected(evidence, 5, 1.0), scorer.score(memory(0.8),
            new GraduationContext(5, 0, 5, 3, "t1", null)), 1e-12);
        assertTrue(scorer.score(memory(0.8), new GraduationContext(5, 0, 5, 3, "t1", null))
                   > scorer.score(memory(0.8), new GraduationContext(3, 0, 5, 3, "t1", null)));
    }

    @Test
    void nullConfidence_scoresFromStructuralEvidence() {
        var mem = new Memory("m1", Subject.of("person", "alice"),
            new MemoryDomain("experience"), "t1", null,
            "text", Map.of(), Instant.now(),
            null, null, null, null, null, Set.of());
        double evidence = scorer.computeEvidence(5, 3);
        assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0),
            scorer.score(mem, new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
    }

    @Test
    void zeroCorroboration_returnsZero() {
        assertEquals(0.0, scorer.score(memory(0.9),
            new GraduationContext(0, 0, 5, 3, "t1", null)));
    }

    @Test
    void textSimilarityAboveThreshold_countsAsCorroboration() {
        double evidence = scorer.computeEvidence(5, 3);
        assertEquals(DefaultGraduationScorer.expected(evidence, 4, 1.0), scorer.score(memory(0.9),
                                       new GraduationContext(1, 4, 5, 3, "t1", null)), 1e-12);
    }

    @Test
    void textSimilarityBelowThreshold_returnsZero() {
        assertEquals(0.0, scorer.score(memory(0.9),
                                       new GraduationContext(1, 2, 5, 3, "t1", null)));
    }

    @Test
    void bothBelowThreshold_returnsZero() {
        assertEquals(0.0, scorer.score(memory(0.9),
                                       new GraduationContext(2, 2, 5, 3, "t1", null)));
    }

    @Test
    void eitherAboveThreshold_passes() {
        double evidence = scorer.computeEvidence(5, 3);
        assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.7),
                                       new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
        assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.7),
                                       new GraduationContext(0, 3, 5, 3, "t1", null)), 1e-12);
    }

    @Test
    void mentionCountRaisesEvidence() {
        var ctx = new GraduationContext(3, 0, 5, 0, "t1", null);
        double score = scorer.score(memory(0.9), ctx);
        assertEquals(DefaultGraduationScorer.expected(0.25, 3, 1.0), score, 1e-12);
    }

    @Test
    void relationshipCountRaisesEvidence() {
        var ctx = new GraduationContext(3, 0, 0, 3, "t1", null);
        double score = scorer.score(memory(0.9), ctx);
        assertEquals(DefaultGraduationScorer.expected(0.3, 3, 1.0), score, 1e-12);
    }

    @Test
    void combinedMentionAndRelationshipEvidence() {
        var ctx = new GraduationContext(3, 0, 5, 3, "t1", null);
        double score = scorer.score(memory(0.9), ctx);
        assertEquals(DefaultGraduationScorer.expected(0.55, 3, 1.0), score, 1e-12);
    }

    @Test
    void zeroStructuralEvidenceWithCorroboration() {
        var ctx = new GraduationContext(3, 0, 0, 0, "t1", null);
        double score = scorer.score(memory(0.9), ctx);
        assertEquals(DefaultGraduationScorer.expected(0.0, 3, 1.0), score, 1e-12);
    }

    @Test
    void noEntityToCount_fallsBackToTheMemorysOwnConfidence() {
        var ctx = new GraduationContext(Integer.MAX_VALUE, 0, 0, 0, "t1", null);
        assertEquals(0.9, scorer.score(memory(0.9), ctx), 1e-12);
        assertEquals(0.2, scorer.score(memory(0.2), ctx), 1e-12);
    }

    @Test
    void noEntityButSomethingCounted_usesTheCount() {
        var ctx = new GraduationContext(Integer.MAX_VALUE, 0, 5, 0, "t1", null);
        assertEquals(scorer.computeEvidence(5, 0), scorer.score(memory(0.9), ctx), 1e-12);
    }

    @Test
    void saturationCapsEvidence() {
        var ctx = new GraduationContext(3, 0, 20, 10, "t1", null);
        double score = scorer.score(memory(0.9), ctx);
        assertEquals(DefaultGraduationScorer.expected(1.0, 3, 1.0), score, 1e-12);
    }

    @Test
    void confidenceValueIgnored() {
        var ctx = new GraduationContext(3, 0, 5, 3, "t1", null);
        double scoreHigh = scorer.score(memory(0.9), ctx);
        double scoreLow = scorer.score(memory(0.1), ctx);
        assertEquals(scoreHigh, scoreLow, 1e-12);
    }

    private Memory formativeMemory(Double confidence, double salience) {
        var attrs = Map.of(
                "event-type", "formative",
                "salience-multiplier", String.valueOf(salience),
                "catalogue-entry-id", "test",
                "situation-types", "formation");
        return new Memory("m1", Subject.of("agent", "alice"),
                          new MemoryDomain("experience"), "t1", null,
                          "childhood experience", attrs, Instant.now(),
                          confidence != null ? Confidence.unknown(confidence) : null,
                          null, null, null, null, Set.of());
    }

    @Test
    void formative_bypassesCorroboration() {
        double score = scorer.score(
                formativeMemory(0.9, 1.5),
                new GraduationContext(0, "t1"));
        assertEquals(1.0, score, 0.01, "min(1.0, 0.9 * 1.5) = 1.0");
    }

    @Test
    void formative_scoreClampedToOne() {
        double score = scorer.score(
                formativeMemory(0.8, 1.5),
                new GraduationContext(0, "t1"));
        assertEquals(1.0, score, 0.01, "min(1.0, 0.8 * 1.5) clamped to 1.0");
    }

    @Test
    void formative_lowConfidence_scalesWithSalience() {
        double score = scorer.score(
                formativeMemory(0.3, 1.5),
                new GraduationContext(0, "t1"));
        assertEquals(0.45, score, 0.01, "0.3 * 1.5 = 0.45");
    }

    @Test
    void formative_nullConfidence_usesDefault08() {
        double score = scorer.score(
                formativeMemory(null, 1.5),
                new GraduationContext(0, "t1"));
        assertEquals(1.0, score, 0.01, "default 0.8 * 1.5 = 1.2 clamped to 1.0");
    }

    @Test
    void formative_unitSalience_returnsConfidence() {
        double score = scorer.score(
                formativeMemory(0.7, 1.0),
                new GraduationContext(0, "t1"));
        assertEquals(0.7, score, 0.01, "0.7 * 1.0 = 0.7");
    }


}
