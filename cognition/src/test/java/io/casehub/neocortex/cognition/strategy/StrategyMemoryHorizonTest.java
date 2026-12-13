package io.casehub.neocortex.cognition.strategy;

import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class StrategyMemoryHorizonTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

    private static EngagementEvidence evidence(String agent, String summary, Duration age) {
        return new EngagementEvidence(agent, "bob", "tenant", null, summary, 4, 0.5, 80, 0.1, Map.of(), NOW.minus(age));
    }

    @Test
    void evidenceIsTheAgentsOwnNewestFirstAndWithinTheHorizon() {
        var memory = new StrategyMemory(new InMemoryCbrRecordStore(), StrategyLearningConfig.defaults());
        memory.storeEvidence(evidence("alice", "last week", Duration.ofDays(7)));
        memory.storeEvidence(evidence("alice", "yesterday", Duration.ofDays(1)));
        memory.storeEvidence(evidence("alice", "two years ago", Duration.ofDays(730)));
        for (int i = 0; i < 30; i++) {
            memory.storeEvidence(evidence("carol", "carol " + i, Duration.ofHours(i)));
        }

        var recent = memory.recentEvidence("alice", "tenant", 5, Duration.ofDays(270), NOW);

        // Carol's thirty records do not crowd Alice's out, and the two-year-old one is dropped.
        assertThat(recent).extracting(EngagementEvidence::conversationSummary)
                          .containsExactly("yesterday", "last week");
        assertThat(memory.recentEvidence("alice", "tenant", 5, null, NOW)).hasSize(3);
    }

    @Test
    void evidencePastTheHorizonIsRetiredWhenNewEvidenceIsStored() {
        var memory = new StrategyMemory(new InMemoryCbrRecordStore(), StrategyLearningConfig.defaults());
        memory.storeEvidence(evidence("alice", "two years ago", Duration.ofDays(730)));
        memory.storeEvidence(evidence("alice", "last year", Duration.ofDays(300)));
        memory.storeEvidence(evidence("carol", "carol old", Duration.ofDays(730)));
        memory.storeEvidence(evidence("alice", "last week", Duration.ofDays(7)), Duration.ofDays(270), NOW);

        assertThat(memory.recentEvidence("alice", "tenant", 10, null, NOW))
                .extracting(EngagementEvidence::conversationSummary).containsExactly("last week");
        // Retirement is per agent: Carol's evidence is hers to retire.
        assertThat(memory.recentEvidence("carol", "tenant", 10, null, NOW)).hasSize(1);
        assertThat(memory.evidenceCount("alice", "tenant")).isEqualTo(1);
    }

    @Test
    void oneRecordPerOccurrenceAndNoHorizonKeepsEverything() {
        var memory = new StrategyMemory(new InMemoryCbrRecordStore(), StrategyLearningConfig.defaults());
        for (int i = 0; i < 5; i++) {
            memory.storeEvidence(evidence("alice", "c" + i, Duration.ofDays(400 + i)), null, NOW);
        }
        assertThat(memory.evidenceCount("alice", "tenant")).isEqualTo(5);
    }

    /** Another agent's volume of evidence does not use up the limit of this agent's reads. */
    @Test
    void anotherAgentsVolumeOfEvidence_doesNotHideThisAgentsOwn() {
        var memory = new StrategyMemory(new InMemoryCbrRecordStore(), StrategyLearningConfig.defaults());
        memory.storeEvidence(evidence("alice", "one", Duration.ofDays(3)));
        memory.storeEvidence(evidence("alice", "two", Duration.ofDays(2)));
        for (int i = 0; i < 1500; i++) {
            memory.storeEvidence(evidence("carol", "carol " + i, Duration.ofMinutes(i)));
        }
        memory.storeEvidence(evidence("alice", "three", Duration.ofDays(1)));

        assertThat(memory.evidenceCount("alice", "tenant")).isEqualTo(3);
        assertThat(memory.recentEvidence("alice", "tenant", 5, null, NOW))
                .extracting(EngagementEvidence::conversationSummary).containsExactly("three", "two", "one");
        assertThat(memory.recentEvidence("alice", "tenant", 5))
                .extracting(EngagementEvidence::conversationSummary).containsExactlyInAnyOrder("three", "two", "one");
        assertThat(memory.subjectInsights("alice", "bob", "tenant")).hasSize(3);
    }
}
