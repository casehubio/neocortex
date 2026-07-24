package io.casehub.neocortex.memory.cbr.runtime;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrCase;
import io.casehub.neocortex.memory.cbr.CbrFeatureSchema;
import io.casehub.neocortex.memory.cbr.CbrOutcome;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRetentionPolicy;
import io.casehub.neocortex.memory.cbr.ReactiveAgentTrustProvider;
import io.casehub.neocortex.memory.cbr.ReactiveCbrCaseMemoryStore;
import io.casehub.neocortex.memory.cbr.ScoredCbrCase;
import io.casehub.neocortex.memory.cbr.SupersessionStatus;
import io.casehub.neocortex.memory.cbr.TrustWeightingFunction;
import io.quarkus.arc.properties.IfBuildProperty;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.Priority;
import jakarta.decorator.Decorator;
import jakarta.decorator.Delegate;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

@Decorator
@Priority(60)
@IfBuildProperty(name = "casehub.cbr.trust-weighting.enabled", stringValue = "true")
public class ReactiveTrustWeightedCbrCaseMemoryStore implements ReactiveCbrCaseMemoryStore {

    private final ReactiveCbrCaseMemoryStore delegate;
    private final TrustWeightingFunction weightingFunction;
    private final ReactiveAgentTrustProvider trustProvider;

    @Inject
    ReactiveTrustWeightedCbrCaseMemoryStore(
            @Delegate @Any ReactiveCbrCaseMemoryStore delegate,
            TrustWeightingFunction weightingFunction,
            Instance<ReactiveAgentTrustProvider> trustProviderInstance) {
        this.delegate = delegate;
        this.weightingFunction = weightingFunction;
        this.trustProvider = trustProviderInstance.isResolvable()
                ? trustProviderInstance.get() : null;
    }

    ReactiveTrustWeightedCbrCaseMemoryStore(ReactiveCbrCaseMemoryStore delegate,
                                            TrustWeightingFunction weightingFunction,
                                            ReactiveAgentTrustProvider trustProvider) {
        this.delegate          = delegate;
        this.weightingFunction = weightingFunction;
        this.trustProvider     = trustProvider;
    }


    @Override
    public <C extends CbrCase> Uni<List<ScoredCbrCase<C>>> retrieveSimilar(
            CbrQuery query, Class<C> caseClass) {
        return delegate.retrieveSimilar(query, caseClass)
                .chain(results -> {
                    if (results.isEmpty()) return Uni.createFrom().item(results);

                    Set<String> agentIds = results.stream()
                            .map(s -> s.cbrCase().producerAgentId())
                            .filter(Objects::nonNull)
                            .collect(Collectors.toSet());

                    if (agentIds.isEmpty() || trustProvider == null) {
                        return Uni.createFrom().item(applyWeighting(results, Map.of()));
                    }

                    List<Uni<Map.Entry<String, OptionalDouble>>> lookups = agentIds.stream()
                            .map(id -> trustProvider.currentTrustScore(id)
                                    .map(score -> Map.entry(id, score)))
                            .toList();

                    return Uni.join().all(lookups).andFailFast()
                            .map(entries -> {
                                Map<String, OptionalDouble> cache = entries.stream()
                                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
                                return applyWeighting(results, cache);
                            });
                });
    }

    private <C extends CbrCase> List<ScoredCbrCase<C>> applyWeighting(
            List<ScoredCbrCase<C>> results, Map<String, OptionalDouble> trustCache) {
        List<ScoredCbrCase<C>> weighted = new ArrayList<>(results.size());
        for (ScoredCbrCase<C> scored : results) {
            Double trust = scored.cbrCase().trustScore();
            if (trust == null) {
                weighted.add(scored);
                continue;
            }
            OptionalDouble trajectory = computeTrajectory(scored.cbrCase(), trustCache);
            double newScore = weightingFunction.apply(scored.score(), trust, trajectory);
            Double delta = trajectory.isPresent() ? trajectory.getAsDouble() : null;
            weighted.add(scored.withScore(newScore).withTrustTrajectory(delta));
        }
        weighted.sort((a, b) -> Double.compare(b.score(), a.score()));
        return Collections.unmodifiableList(weighted);
    }

    private OptionalDouble computeTrajectory(CbrCase cbrCase,
                                              Map<String, OptionalDouble> cache) {
        if (cbrCase.producerAgentId() == null || cbrCase.trustScore() == null) {
            return OptionalDouble.empty();
        }
        OptionalDouble current = cache.getOrDefault(cbrCase.producerAgentId(), OptionalDouble.empty());
        if (current.isEmpty()) return OptionalDouble.empty();
        return OptionalDouble.of(current.getAsDouble() - cbrCase.trustScore());
    }

    @Override public Uni<Void> registerSchema(CbrFeatureSchema schema) { return delegate.registerSchema(schema); }
    @Override public Uni<String> store(CbrCase c, String t, String e, MemoryDomain d, String tid, String cid, io.casehub.platform.api.path.Path scope) { return delegate.store(c, t, e, d, tid, cid, scope); }
    @Override public Uni<Integer> erase(EraseRequest r) { return delegate.erase(r); }
    @Override public Uni<Integer> eraseEntity(String e, String t) { return delegate.eraseEntity(e, t); }
    @Override public Uni<Integer> eraseByScope(io.casehub.platform.api.path.Path scope, String t) { return delegate.eraseByScope(scope, t); }
    @Override public Uni<Void> recordOutcome(String c, String t, CbrOutcome o) { return delegate.recordOutcome(c, t, o); }
    @Override public Uni<Integer> purge(CbrRetentionPolicy p) { return delegate.purge(p); }
    @Override public Uni<Void> supersede(String c, String t, String s, String r) { return delegate.supersede(c, t, s, r); }
    @Override public Uni<Void> reinstate(String c, String t) { return delegate.reinstate(c, t); }
    @Override public Uni<SupersessionStatus> getSupersessionStatus(String caseId, String tenantId) { return delegate.getSupersessionStatus(caseId, tenantId); }
    @Override public Uni<List<SupersessionStatus>> findSupersededCases(String tenantId, MemoryDomain domain) { return delegate.findSupersededCases(tenantId, domain); }
}
