package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.mindmap.ConsolidationArtifact;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationCompleted;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class ConsolidationMediator {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    @jakarta.inject.Inject
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private final ConcurrentHashMap<String, Snapshot> snapshots = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> agentLastSeen = new ConcurrentHashMap<>();

    void onConsolidation(@Observes ConsolidationCompleted event) {
        if (event.artifacts() == null || event.artifacts().isEmpty()) return;
        snapshots.put(event.tenantId(), new Snapshot(event.artifacts(), clock.instant()));
    }

    public List<ConsolidationArtifact> drainForAgent(String agentId, String tenantId) {
        var snapshot = snapshots.get(tenantId);
        if (snapshot == null) return List.of();
        var seenKey = tenantId + ":" + agentId;
        var lastSeen = agentLastSeen.get(seenKey);
        if (lastSeen != null && !snapshot.timestamp.isAfter(lastSeen)) return List.of();
        agentLastSeen.put(seenKey, snapshot.timestamp);
        return snapshot.artifacts.stream()
            .filter(a -> isRelevant(a, agentId))
            .toList();
    }

    public Instant lastConsolidationTimestamp(String tenantId) {
        var snapshot = snapshots.get(tenantId);
        return snapshot != null ? snapshot.timestamp() : null;
    }

    /**
     * Whether the artifact is this agent's. An artifact that names an agent goes to that agent only.
     * The four kinds that name nodes but no agent (merge performed, merge flagged, curiosity question,
     * community summary) are nobody's and go to no agent: delivered to all they told every agent about
     * nodes it may not see. No pipeline code produces them today; a producer that wants them delivered
     * must first give the artifact an agent.
     * Provenance: engineering choice — access control (fail safe), not a claim about minds.
     */
    private static boolean isRelevant(ConsolidationArtifact a, String agentId) {
        return switch (a) {
            case ConsolidationArtifact.GraduatedExperience e -> e.agentId().equals(agentId);
            case ConsolidationArtifact.MergePerformed m -> false;
            case ConsolidationArtifact.MergeFlagged m -> false;
            case ConsolidationArtifact.CuriosityQuestion q -> false;
            case ConsolidationArtifact.CommunitySummaryCreated c -> false;
            case ConsolidationArtifact.RecurringThoughtDetected r -> r.agentId().equals(agentId);
            case ConsolidationArtifact.GoalOutcomeDetected g -> g.agentId().equals(agentId);
            case ConsolidationArtifact.InspectionCompleted i -> true;
            case ConsolidationArtifact.RemediationCompleted r -> true;
            case ConsolidationArtifact.ConcernRaised c -> true;
            case ConsolidationArtifact.ConcernApplied c -> true;
        };
    }

    record Snapshot(List<ConsolidationArtifact> artifacts, Instant timestamp) {}
}
