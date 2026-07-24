package io.casehub.neocortex.memory.cbr.runtime;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.*;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class ReactiveTrustWeightedCbrCaseMemoryStoreTest {

    private final DefaultTrustWeightingFunction fn = new DefaultTrustWeightingFunction(0.3, 0.5);

    @Test void batchedLookups_distinctAgentIds() {
        var c1 = testCase("p1", 0.8, "agent-A");
        var c2 = testCase("p2", 0.7, "agent-B");
        var callCount = new AtomicInteger();
        ReactiveAgentTrustProvider provider = agentId -> {
            callCount.incrementAndGet();
            return Uni.createFrom().item(OptionalDouble.of(0.9));
        };
        var delegate = stubReactiveDelegate(List.of(
                new ScoredCbrCase<>(c1, "c1", 0.9),
                new ScoredCbrCase<>(c2, "c2", 0.8)));
        var decorator = new ReactiveTrustWeightedCbrCaseMemoryStore(delegate, fn, provider);
        decorator.retrieveSimilar(testQuery(), FeatureVectorCbrCase.class).await().indefinitely();
        assertThat(callCount.get()).isEqualTo(2);
    }

    @Test void noReactiveProvider_authorityOnly() {
        var c = testCase("p", 0.8, "agent-1");
        var delegate = stubReactiveDelegate(List.of(new ScoredCbrCase<>(c, "c1", 0.9)));
        var decorator = new ReactiveTrustWeightedCbrCaseMemoryStore(delegate, fn, (ReactiveAgentTrustProvider) null);
        var results = decorator.retrieveSimilar(testQuery(), FeatureVectorCbrCase.class)
                .await().indefinitely();
        double expected = 0.9 * (1.0 - 0.3 + 0.3 * 0.8);
        assertThat(results.getFirst().score()).isCloseTo(expected, offset(1e-9));
    }

    @Test void mixedNullAndNonNull_reactiveWeighting() {
        var trusted = testCase("trusted", 0.9, "a1");
        var unknown = testCase("unknown", null, null);
        var delegate = stubReactiveDelegate(List.of(
                new ScoredCbrCase<>(trusted, "c1", 0.8),
                new ScoredCbrCase<>(unknown, "c2", 0.8)));
        var decorator = new ReactiveTrustWeightedCbrCaseMemoryStore(delegate, fn, (ReactiveAgentTrustProvider) null);
        var results = decorator.retrieveSimilar(testQuery(), FeatureVectorCbrCase.class)
                .await().indefinitely();
        assertThat(results).hasSize(2);
        assertThat(results.get(0).score()).isCloseTo(0.8, offset(1e-9));
    }

    private FeatureVectorCbrCase testCase(String problem, Double trustScore, String agentId) {
        return new FeatureVectorCbrCase(problem, "sol", null, null, Map.of(), trustScore, agentId);
    }

    private CbrQuery testQuery() {
        return CbrQuery.of("t1", new MemoryDomain("cbr"), io.casehub.platform.api.path.Path.root(), "default", Map.of(), 10);
    }

    @SuppressWarnings("unchecked")
    private ReactiveCbrCaseMemoryStore stubReactiveDelegate(List<ScoredCbrCase<FeatureVectorCbrCase>> results) {
        return new ReactiveCbrCaseMemoryStore() {
            @Override public Uni<Void> registerSchema(CbrFeatureSchema s) { return Uni.createFrom().voidItem(); }
            @Override public Uni<String> store(CbrCase c, String t, String e, MemoryDomain d, String tid, String cid, io.casehub.platform.api.path.Path scope) { return Uni.createFrom().item("id"); }
            @Override public <C extends CbrCase> Uni<List<ScoredCbrCase<C>>> retrieveSimilar(CbrQuery q, Class<C> cl) { return Uni.createFrom().item((List<ScoredCbrCase<C>>) (List<?>) results); }
            @Override public Uni<Integer> erase(EraseRequest r) { return Uni.createFrom().item(0); }
            @Override public Uni<Integer> eraseEntity(String e, String t) { return Uni.createFrom().item(0); }
            @Override public Uni<Integer> eraseByScope(io.casehub.platform.api.path.Path scope, String t) { return Uni.createFrom().item(0); }
            @Override public Uni<Void> recordOutcome(String c, String t, CbrOutcome o) { return Uni.createFrom().voidItem(); }
            @Override public Uni<Integer> purge(CbrRetentionPolicy p) { return Uni.createFrom().item(0); }
            @Override public Uni<Void> supersede(String c, String t, String s, String r) { return Uni.createFrom().voidItem(); }
            @Override public Uni<Void> reinstate(String c, String t) { return Uni.createFrom().voidItem(); }
            @Override public Uni<SupersessionStatus> getSupersessionStatus(String caseId, String tenantId) { return Uni.createFrom().item(SupersessionStatus.NOT_SUPERSEDED); }
            @Override public Uni<List<SupersessionStatus>> findSupersededCases(String tenantId, MemoryDomain domain) { return Uni.createFrom().item(List.of()); }
        };
    }
}
