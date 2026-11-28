package io.casehub.neocortex.memory.cbr.runtime;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.*;
import io.casehub.platform.api.path.Path;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TemporalDecayCbrRecordStoreTest {

    @Test void nullTemporalDecay_passThrough() {
        var c = testCase("p1");
        Instant oneHourAgo = Instant.now().minus(Duration.ofHours(1));
        var delegate = stubDelegate(List.of(new CbrMatch<>(c, "c1", "test-type", 0.9, false, Map.of(), oneHourAgo, Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var results = decorator.retrieveSimilar(testQuery(), CbrFeatureRecord.class);
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().score()).isEqualTo(0.9);
    }

    @Test void halfLife_appliesExponentialFactor() {
        var c = testCase("p1");
        Instant oneHourAgo = Instant.now().minus(Duration.ofHours(1));
        var delegate = stubDelegate(List.of(new CbrMatch<>(c, "c1", "test-type", 0.8, false, Map.of(), oneHourAgo, Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = testQuery().withTemporalDecay(new TemporalDecay.HalfLife(Duration.ofHours(1)));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().score()).isCloseTo(0.4, within(0.05));
    }

    @Test void linear_rampToZero() {
        var c = testCase("p1");
        Instant thirtyDaysAgo = Instant.now().minus(Duration.ofDays(30));
        var delegate = stubDelegate(List.of(new CbrMatch<>(c, "c1", "test-type", 0.8, false, Map.of(), thirtyDaysAgo, Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = testQuery().withMinSimilarity(0.01).withTemporalDecay(new TemporalDecay.Linear(Duration.ofDays(30)));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results).isEmpty();
    }

    @Test void step_thresholdBehavior() {
        var c1 = testCase("recent");
        var c2 = testCase("old");
        Instant now = Instant.now();
        var delegate = stubDelegate(List.of(
                new CbrMatch<>(c1, "c1", "test-type", 0.8, false, Map.of(), now.minus(Duration.ofDays(3)), Path.root(), null),
                new CbrMatch<>(c2, "c2", "test-type", 0.8, false, Map.of(), now.minus(Duration.ofDays(10)), Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = testQuery().withTemporalDecay(new TemporalDecay.Step(Duration.ofDays(7), 0.3));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results).hasSize(2);
        assertThat(results.get(0).score()).isEqualTo(0.8);
        assertThat(results.get(1).score()).isCloseTo(0.24, within(0.01));
    }

    @Test void refiltersMinSimilarity() {
        var c1 = testCase("recent");
        var c2 = testCase("old");
        Instant now = Instant.now();
        var delegate = stubDelegate(List.of(
                new CbrMatch<>(c1, "c1", "test-type", 0.6, false, Map.of(), now.minus(Duration.ofMinutes(5)), Path.root(), null),
                new CbrMatch<>(c2, "c2", "test-type", 0.6, false, Map.of(), now.minus(Duration.ofDays(60)), Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = CbrQuery.of("t1", new MemoryDomain("cbr"), Path.root(), "default", Map.of(), 10)
                .withMinSimilarity(0.5).withTemporalDecay(new TemporalDecay.HalfLife(Duration.ofDays(7)));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().cbrRecord().problem()).isEqualTo("recent");
    }

    @Test void resorts() {
        var recent = testCase("recent");
        var old = testCase("old");
        Instant now = Instant.now();
        var delegate = stubDelegate(List.of(
                new CbrMatch<>(old, "c1", "test-type", 0.9, false, Map.of(), now.minus(Duration.ofDays(60)), Path.root(), null),
                new CbrMatch<>(recent, "c2", "test-type", 0.7, false, Map.of(), now.minus(Duration.ofMinutes(5)), Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = testQuery().withTemporalDecay(new TemporalDecay.HalfLife(Duration.ofDays(7)));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results.getFirst().cbrRecord().problem()).isEqualTo("recent");
    }

    @Test void nullStoredAt_factorIsOne() {
        var c = testCase("p1");
        var delegate = stubDelegate(List.of(new CbrMatch<>(c, "c1", "test-type", 0.8, false, Map.of(), null, Path.root(), null)));
        var decorator = new TemporalDecayCbrRecordStore(delegate);
        var query = testQuery().withTemporalDecay(new TemporalDecay.HalfLife(Duration.ofHours(1)));
        var results = decorator.retrieveSimilar(query, CbrFeatureRecord.class);
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().score()).isEqualTo(0.8);
    }

    @Test void injectedClock_decayMovesOnlyWithClock() {
        var c = testCase("p1");
        Instant storedAt = Instant.parse("2026-01-01T00:00:00Z");
        var delegate = stubDelegate(List.of(new CbrMatch<>(c, "c1", "test-type", 0.8, false, Map.of(), storedAt, Path.root(), null)));
        var clock = new MutableClock(storedAt.plus(Duration.ofHours(1)));
        var decorator = new TemporalDecayCbrRecordStore(delegate, clock);
        var query = testQuery().withMinSimilarity(0.0).withTemporalDecay(new TemporalDecay.HalfLife(Duration.ofHours(1)));

        double first  = decorator.retrieveSimilar(query, CbrFeatureRecord.class).getFirst().score();
        double second = decorator.retrieveSimilar(query, CbrFeatureRecord.class).getFirst().score();
        assertThat(first).isCloseTo(0.4, within(1e-9));
        assertThat(second).isEqualTo(first);

        clock.advance(Duration.ofHours(1));
        assertThat(decorator.retrieveSimilar(query, CbrFeatureRecord.class).getFirst().score())
                .isCloseTo(0.2, within(1e-9));
    }

    private static final class MutableClock extends java.time.Clock {
        private Instant now;
        MutableClock(Instant now) { this.now = now; }
        void advance(Duration d) { now = now.plus(d); }
        @Override public java.time.ZoneId getZone() { return java.time.ZoneOffset.UTC; }
        @Override public java.time.Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private CbrFeatureRecord testCase(String problem) {
        return new CbrFeatureRecord(problem, "sol", null, null, Map.of(), null, null);
    }
    private CbrQuery testQuery() {
        return CbrQuery.of("t1", new MemoryDomain("cbr"), Path.root(), "default", Map.of(), 10);
    }
    @SuppressWarnings("unchecked")
    private CbrRecordStore stubDelegate(List<CbrMatch<CbrFeatureRecord>> results) {
        return new CbrRecordStore() {
            @Override public void registerSchema(CbrRecordSchema schema)                                                       {}
            @Override public String store(CbrRecord c, String t, String e, MemoryDomain d, String tid, String cid, Path scope) { return "id"; }
            @Override public <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilar(CbrQuery q, Class<C> cl)                  { return (List<CbrMatch<C>>) (List<?>) results; }
            @Override public int erase(EraseRequest r)                                                                     { return 0; }
            @Override public int eraseEntity(String e, String t)                                                           { return 0; }
            @Override public int eraseByScope(Path scope, String t)               { return 0; }
            @Override public void recordOutcome(String c, CbrOutcome o, String t) {}
            @Override public int purge(CbrRetentionPolicy p)                      { return 0; }
            @Override public boolean supersede(String c, String s, String r, String t) { return false; }
            @Override public boolean reinstate(String c, String t)                     { return false; }
            @Override public SupersessionStatus getSupersessionStatus(String caseId, String tenantId)                          { return SupersessionStatus.NOT_SUPERSEDED; }
            @Override public List<SupersessionStatus> findSupersededCases(MemoryDomain domain, String tenantId)             { return List.of(); }
            @Override public List<String> findCaseIds(MemoryDomain d, String ct, Map<String, CbrFilter> f, String t)        { return List.of(); }
            @Override public int supersedeMatching(MemoryDomain d, String ct, Map<String, CbrFilter> f, String r, String t) { return 0; }
            @Override public int supersedeAll(Collection<String> ids, String r, String t)                                   { return 0; }
            @Override public int reinstateMatching(MemoryDomain d, String ct, Map<String, CbrFilter> filters, String t)     { return 0; }
            @Override public int reinstateAll(java.util.Collection<String> ids, String t)                               { return 0; }
        };
    }
}
