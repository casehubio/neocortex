package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelSnapshot;
import io.casehub.neocortex.cognition.narrative.NarrativeConfig;
import io.casehub.neocortex.cognition.narrative.NarrativeMemory;
import io.casehub.neocortex.cognition.narrative.NarrativeScope;
import io.casehub.neocortex.cognition.narrative.NarrativeState;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.strategy.StrategyMemory;
import io.casehub.neocortex.cognition.strategy.StrategyProfile;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.platform.api.path.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * State records (a profile, a model, a strategy profile, a narrative state) are what is currently
 * true about one identity: storing a new one supersedes the previous one, lookups return the
 * current one only, and only a few superseded versions are kept.
 */
class StateRecordsTest {

    private static final String TENANT = "t";
    private static final Instant T0 = Instant.parse("2026-11-28T10:00:00Z");

    private InMemoryCbrRecordStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryCbrRecordStore();
    }

    private static UserProfile profile(String agent, String subject, int interactions) {
        return new UserProfile(agent, subject, TENANT, "acquaintance", 0.1 * interactions, interactions,
                               interactions, 0, 0, T0, T0, null, null, null, null, null, Map.of());
    }

    private int recordCount(MemoryDomain domain, String caseType) {
        return store.retrieveSimilar(CbrQuery.of(TENANT, domain, Path.root(), caseType, Map.of(), 10_000)
                                             .withMinSimilarity(0.0), CbrRecord.class).size();
    }

    @Test
    void userProfileLookupReturnsTheLatestStored() {
        var memory = new UserProfileMemory(store, UserModelConfig.defaults());
        memory.store(profile("alice", "bob", 1));
        memory.store(profile("alice", "bob", 2));
        memory.store(profile("alice", "bob", 3));

        assertThat(memory.lookup("alice", "bob", TENANT)).get()
                         .extracting(UserProfile::totalInteractions).isEqualTo(3);
        assertThat(memory.findByAgent("alice", TENANT)).hasSize(1)
                         .first().extracting(UserProfile::totalInteractions).isEqualTo(3);
    }

    @Test
    void identitiesStaySeparate() {
        var memory = new UserProfileMemory(store, UserModelConfig.defaults());
        memory.store(profile("alice", "bob", 1));
        memory.store(profile("alice", "carol", 5));
        memory.store(profile("dave", "bob", 7));
        memory.store(profile("alice", "bob", 2));

        assertThat(memory.lookup("alice", "bob", TENANT)).get()
                         .extracting(UserProfile::totalInteractions).isEqualTo(2);
        assertThat(memory.lookup("alice", "carol", TENANT)).get()
                         .extracting(UserProfile::totalInteractions).isEqualTo(5);
        assertThat(memory.lookup("dave", "bob", TENANT)).get()
                         .extracting(UserProfile::totalInteractions).isEqualTo(7);
        assertThat(memory.findByAgent("alice", TENANT)).hasSize(2);
    }

    @Test
    void supersededVersionsAreKeptForAuditButBounded() {
        var config = UserModelConfig.defaults();
        var memory = new UserProfileMemory(store, config);
        for (int i = 1; i <= 20; i++) {memory.store(profile("alice", "bob", i));}

        var domain = new MemoryDomain(config.memoryDomain());
        assertThat(recordCount(domain, config.caseType())).as("current records").isEqualTo(1);
        var superseded = store.findSupersededCases(domain, TENANT);
        assertThat(superseded).hasSize(StateRecords.KEEP_SUPERSEDED_VERSIONS);
        assertThat(superseded).allSatisfy(s -> assertThat(s.supersedingCaseId()).isNotNull());
    }

    @Test
    void eraseSubjectRemovesSupersededVersionsToo() {
        var config = UserModelConfig.defaults();
        var memory = new UserProfileMemory(store, config);
        for (int i = 1; i <= 3; i++) {memory.store(profile("alice", "bob", i));}
        memory.store(profile("alice", "carol", 1));

        memory.eraseSubject("bob", TENANT);

        assertThat(memory.lookup("alice", "bob", TENANT)).isEmpty();
        assertThat(memory.lookup("alice", "carol", TENANT)).isPresent();
        assertThat(store.findSupersededCases(new MemoryDomain(config.memoryDomain()), TENANT)).isEmpty();
        // A fresh profile after erasure starts a new current record.
        memory.store(profile("alice", "bob", 9));
        assertThat(memory.lookup("alice", "bob", TENANT)).get()
                         .extracting(UserProfile::totalInteractions).isEqualTo(9);
    }

    @Test
    void mentalModelLookupReturnsTheLatestStored() {
        var memory = new MentalModelMemory(store, MentalModelConfig.defaults());
        for (int i = 1; i <= 3; i++) {
            memory.store(new MentalModelSnapshot("alice", "bob", TENANT, List.of(), List.of(), List.of(),
                                                 T0.plusSeconds(i), null, T0));
        }
        assertThat(memory.lookup("alice", "bob", TENANT)).get()
                         .extracting(MentalModelSnapshot::lastSignal).isEqualTo(T0.plusSeconds(3));
        assertThat(memory.findByAgent("alice", TENANT)).hasSize(1);
    }

    @Test
    void strategyProfileLookupReturnsTheLatestStored() {
        var memory = new StrategyMemory(store, StrategyLearningConfig.defaults());
        for (int i = 1; i <= 3; i++) {
            memory.store(new StrategyProfile("alice", TENANT, Map.of("verbosity", 0.1 * i), List.of(), T0, i));
        }
        assertThat(memory.lookup("alice", TENANT)).get()
                         .extracting(StrategyProfile::evidenceCount).isEqualTo(3);
    }

    @Test
    void narrativeLoadReturnsTheLatestStored() {
        var config = NarrativeConfig.defaults();
        var memory = new NarrativeMemory(store, config);
        for (int i = 1; i <= 3; i++) {
            memory.store(new NarrativeState("alice", TENANT, NarrativeScope.INDIVIDUAL, List.of(), T0.plusSeconds(i), i));
        }
        assertThat(memory.load("alice", TENANT).reflectionCountAtSynthesis()).isEqualTo(3);
        assertThat(recordCount(new MemoryDomain(config.memoryDomain()), config.caseType())).isEqualTo(1);
    }
}
