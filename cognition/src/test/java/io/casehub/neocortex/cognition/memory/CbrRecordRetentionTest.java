package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.ScopeDecay;
import io.casehub.neocortex.memory.cbr.TemporalDecay;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.platform.api.path.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * CBR-record hygiene respects the readers of the records, as experience hygiene does
 * ({@code ExperienceRetirementTest.aMemoryInsideAReaderWindowIsKept}): a record a registered reader can
 * still retrieve is neither evicted nor merged away. Each rule is shown next to its premise: without the
 * reader the same record goes.
 */
class CbrRecordRetentionTest {

    private static final String A = "agent-1";
    private static final String T = "tenant-1";
    private static final MemoryDomain DOMAIN = new MemoryDomain("agent");
    private static final String CASE_TYPE = "test-case";
    private static final RetentionConfig RETENTION = new RetentionConfig(0.3, 1.0, 0.0);
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    private CbrRecordStore store;
    private ConfidenceScorer scorer;
    private List<HygieneEvent> events;

    @BeforeEach
    void setUp() {
        store = mock(CbrRecordStore.class);
        scorer = mock(ConfidenceScorer.class);
        events = new ArrayList<>();
    }

    private MemoryHygieneOrchestratorImpl hygiene(CbrRecordStore over, MemoryDomain domain, String caseType,
                                                  CbrRecordReader... readers) {
        ConsolidationSummariser summariser = texts -> String.join("; ", texts);
        var h = readers.length == 0
                ? new MemoryHygieneOrchestratorImpl(over, scorer, new TemporalDecay.HalfLife(Duration.ofDays(30)),
                                                    new ScopeDecay.Step(0.5), summariser, domain, List.of(caseType),
                                                    () -> RETENTION, 100, 0.7, events::add)
                : new MemoryHygieneOrchestratorImpl(over, scorer, new TemporalDecay.HalfLife(Duration.ofDays(30)),
                                                    new ScopeDecay.Step(0.5), summariser, domain, List.of(caseType),
                                                    () -> RETENTION, 100, 0.7, events::add, List.of(readers));
        h.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
        return h;
    }

    private MemoryHygieneOrchestratorImpl hygiene(CbrRecordReader... readers) {
        return hygiene(store, DOMAIN, CASE_TYPE, readers);
    }

    private static CbrMatch<CbrRecord> record(String caseId, Duration age, String problem) {
        var cbrCase = new CbrFeatureRecord(problem, "solution text", null, null,
                                           Map.of("k", FeatureValue.string("v")), null, A);
        return new CbrMatch<>(cbrCase, caseId, CASE_TYPE, 0.5, false, Map.of(), NOW.minus(age), Path.root(), null);
    }

    /** The store returns these records, and the scorer gives each of them {@code confidence}. */
    @SafeVarargs
    private void stored(double confidence, CbrMatch<CbrRecord>... records) {
        when(store.retrieveSimilar(any(), any())).thenReturn(List.of(records));
        when(scorer.score(any(), any())).thenReturn(confidence);
        when(store.store(any(), any(), any(), any(), any(), any(), any())).thenReturn("merged-1");
    }

    // ---- eviction ----

    @Test
    void premiseWithNoReaderRegisteredAnOldLowScoringRecordIsEvicted() {
        stored(0.1, record("case-1", Duration.ofDays(365), "an old thing"));
        hygiene().tick(A, T);
        verify(store).supersede("case-1", null, MemoryHygieneOrchestratorImpl.EVICTION_REASON, T);
    }

    @Test
    void aRecordARegisteredReaderCanStillRetrieveIsNotEvicted() {
        stored(0.1, record("case-1", Duration.ofDays(365), "an old thing"));
        var h = hygiene(CbrRecordReaders.everyRecord("similarity-reader", DOMAIN, CASE_TYPE));
        h.tick(A, T);
        verify(store, never()).supersede(any(), any(), any(), any());
        assertThat(events).as("no eviction event either").isEmpty();
        assertThat(h.knowledgeGaps(A, T).totalScored()).as("the held record is still scored").isEqualTo(1);
    }

    @Test
    void aReaderOfAnotherCaseTypeOrDomainHoldsNothingBack() {
        stored(0.1, record("case-1", Duration.ofDays(365), "an old thing"));
        hygiene(CbrRecordReaders.everyRecord("other-case-type", DOMAIN, "something-else"),
                CbrRecordReaders.everyRecord("other-domain", new MemoryDomain("elsewhere"), null)).tick(A, T);
        verify(store).supersede("case-1", null, MemoryHygieneOrchestratorImpl.EVICTION_REASON, T);
    }

    @Test
    void aReaderOfEveryCaseTypeOfTheDomainHoldsTheRecord() {
        stored(0.1, record("case-1", Duration.ofDays(365), "an old thing"));
        hygiene(CbrRecordReaders.everyRecord("whole-domain", DOMAIN, null)).tick(A, T);
        verify(store, never()).supersede(any(), any(), any(), any());
    }

    @Test
    void aRecordInsideAReaderWindowIsKeptAndOneOutsideItIsEvicted() {
        stored(0.1, record("inside", Duration.ofDays(300), "an old thing"),
               record("outside", Duration.ofDays(500), "a much older and quite different matter"));
        hygiene(CbrRecordReaders.window("recent-evidence", DOMAIN, CASE_TYPE, (agent, tenant) -> Duration.ofDays(400)))
                .tick(A, T);
        verify(store).supersede("outside", null, MemoryHygieneOrchestratorImpl.EVICTION_REASON, T);
        verify(store, never()).supersede(eq("inside"), any(), any(), any());
    }

    @Test
    void theWindowIsAskedForTheAgentThatProducedTheRecord() {
        stored(0.1, record("case-1", Duration.ofDays(300), "an old thing"));
        var asked = new ArrayList<String>();
        hygiene(CbrRecordReaders.window("recent-evidence", DOMAIN, CASE_TYPE, (agent, tenant) -> {
            asked.add(agent + "/" + tenant);
            return Duration.ofDays(400);
        })).tick(A, T);
        assertThat(asked).containsOnly(A + "/" + T);
    }

    // ---- consolidation ----

    @Test
    void premiseWithNoReaderRegisteredTwoSimilarRecordsAreMergedAndSuperseded() {
        stored(0.9, record("case-1", Duration.ZERO, "the weather forecast for tomorrow looks great"),
               record("case-2", Duration.ZERO, "the weather forecast for tomorrow looks great today"));
        hygiene().tick(A, T);
        verify(store).supersede("case-1", "merged-1", "hygiene-consolidation", T);
        verify(store).supersede("case-2", "merged-1", "hygiene-consolidation", T);
    }

    @Test
    void recordsAReaderCanStillRetrieveAreNotMergedAway() {
        stored(0.9, record("case-1", Duration.ZERO, "the weather forecast for tomorrow looks great"),
               record("case-2", Duration.ZERO, "the weather forecast for tomorrow looks great today"));
        hygiene(CbrRecordReaders.everyRecord("similarity-reader", DOMAIN, CASE_TYPE)).tick(A, T);
        verify(store, never()).supersede(any(), any(), any(), any());
        verify(store, never()).store(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void aHeldRecordIsLeftOutOfAMergeOfTheRecordsNoReaderHolds() {
        stored(0.9, record("held", Duration.ofDays(1), "the weather forecast for tomorrow looks great"),
               record("free-1", Duration.ofDays(20), "the weather forecast for tomorrow looks great today"),
               record("free-2", Duration.ofDays(20), "the weather forecast for tomorrow looks great again"));
        hygiene(CbrRecordReaders.window("recent-evidence", DOMAIN, CASE_TYPE, (agent, tenant) -> Duration.ofDays(7)))
                .tick(A, T);
        verify(store).supersede("free-1", "merged-1", "hygiene-consolidation", T);
        verify(store).supersede("free-2", "merged-1", "hygiene-consolidation", T);
        verify(store, never()).supersede(eq("held"), any(), any(), any());
        assertThat(events).filteredOn(e -> e instanceof HygieneEvent.MemoryConsolidated)
                          .singleElement()
                          .satisfies(e -> assertThat(((HygieneEvent.MemoryConsolidated) e).sourceCaseIds())
                                  .containsExactly("free-1", "free-2"));
    }

    // ---- the pipeline's own records, in a real store ----

    private static UserProfile profile(String subject) {
        var t0 = NOW.minus(Duration.ofDays(365));
        return new UserProfile(A, subject, T, "acquaintance", 0.3, 3, 3, 0, 0, t0, t0, null, null, null, null, null,
                               Map.of());
    }

    @Test
    void premiseWithNoReaderRegisteredHygieneOverTheProfileRecordsRetiresACurrentProfile() {
        var real = new InMemoryCbrRecordStore();
        var config = UserModelConfig.defaults();
        var profiles = new UserProfileMemory(real, config);
        profiles.store(profile("bob"));
        when(scorer.score(any(), any())).thenReturn(0.0);

        var h = hygiene(real, new MemoryDomain(config.memoryDomain()), config.caseType());
        h.setClock(Clock.fixed(Instant.now().plus(Duration.ofDays(365)), ZoneOffset.UTC));
        h.tick(A, T);

        assertThat(profiles.lookup(A, "bob", T)).as("the profile the user model reads").isEmpty();
    }

    @Test
    void aCurrentProfileSurvivesHygieneWhenThePipelinesReadersAreRegistered() {
        var real = new InMemoryCbrRecordStore();
        var config = UserModelConfig.defaults();
        var profiles = new UserProfileMemory(real, config);
        profiles.store(profile("bob"));
        when(scorer.score(any(), any())).thenReturn(0.0);

        var h = hygiene(real, new MemoryDomain(config.memoryDomain()), config.caseType(),
                        CbrRecordReaders.pipeline(config, null, null, null, null).toArray(CbrRecordReader[]::new));
        h.setClock(Clock.fixed(Instant.now().plus(Duration.ofDays(365)), ZoneOffset.UTC));
        h.tick(A, T);

        assertThat(profiles.lookup(A, "bob", T)).as("the profile the user model reads").isPresent();
    }
}
