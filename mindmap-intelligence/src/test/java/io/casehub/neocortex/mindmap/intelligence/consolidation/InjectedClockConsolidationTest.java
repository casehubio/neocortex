package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.runtime.IdleTracker;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Consolidation reads time only from its injected clock: with the clock held still the
 * time-dependent results repeat, and they change only when the clock moves.
 */
class InjectedClockConsolidationTest {

    private static final String  TENANT = "tenant-1";
    private static final Instant START  = Instant.parse("2020-06-01T00:00:00Z");

    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) {this.now = now;}
        void advance(Duration d) {now = now.plus(d);}
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() {return "test-actor";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return TENANT;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    @Test
    void retrievalStrengthDependsOnlyOnTheGivenNow() {
        Instant accessed = START;
        double atAccess = RetrievalStrength.compute(accessed, 0, 1.0, START);
        assertThat(atAccess).isEqualTo(1.0);
        assertThat(RetrievalStrength.compute(accessed, 0, 1.0, START.plus(Duration.ofDays(1))))
                .isCloseTo(0.5, within(1e-9));
        assertThat(RetrievalStrength.compute(accessed, 0, 1.0, START.plus(Duration.ofDays(2))))
                .isCloseTo(0.25, within(1e-9));
    }

    @Test
    void goalUrgencyRisesOnlyAsTheClockApproachesTheDeadline() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        String goalId = store.addNode(NodeInput.of("Ship", sg)
                .withProperties(Map.of("description", "d", "status", "active",
                                       "target-date", "2020-06-08", "horizon", "medium",
                                       "feasibility", "0.5")), TENANT);
        var clock = new MutableClock(START); // 7 days before the deadline: urgency 0
        var phase = new GoalPrioritizationPhase(store);
        phase.setClock(clock);

        phase.run(TENANT, List.of());
        double first = priority(store.getNode(goalId, TENANT));
        phase.run(TENANT, List.of());
        assertThat(priority(store.getNode(goalId, TENANT))).isEqualTo(first);

        clock.advance(Duration.ofDays(7).dividedBy(2)); // half the medium budget left: urgency 0.5
        phase.run(TENANT, List.of());
        assertThat(priority(store.getNode(goalId, TENANT)) - first).isCloseTo(0.3 * 0.5, within(1e-6));
    }

    @Test
    void accessTimesComeFromTheClockPassedThroughTheAccessPhase() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("g", SubgraphTypes.GENERAL, null), TENANT);
        String id = store.addNode(NodeInput.of("A", sg), TENANT);
        var tracker = new RetrievalAccessTracker();
        var phase = new AccessFrequencyPhase(store, tracker);
        phase.setClock(Clock.fixed(START, ZoneOffset.UTC));

        tracker.recordAccess(id);
        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(store.getNode(id, TENANT).property("lastAccessed")).contains(START.toString());
        assertThat(store.getNode(id, TENANT).property("storageStrength")).contains("1");
    }

    @Test
    void schedulerPassesItsClockToEveryPhaseAndStampsResultsWithIt() {
        CaseMemoryStore memoryStore = new InMemoryMemoryStore(PRINCIPAL);
        memoryStore.store(MemoryInput.of(Subject.of("test", "seed"), new MemoryDomain("general"),
                                         TENANT, "seed entry"));
        List<Clock> received = new ArrayList<>();
        ConsolidationPhase phase = new ConsolidationPhase() {
            @Override public String name() {return "p";}
            @Override public void run(String tenantId, List<String> sp) {}
            @Override public void setClock(Clock clock) {received.add(clock);}
        };
        List<ConsolidationCompleted> completed = new ArrayList<>();
        var scheduler = new ConsolidationScheduler(List.of(phase), new IdleTracker(), memoryStore,
                                                   null, completed::add, 5, null, null);
        var clock = new MutableClock(START);
        scheduler.setClock(clock);
        assertThat(received).containsExactly(clock);

        scheduler.consolidateNow(TENANT);
        clock.advance(Duration.ofHours(1));
        scheduler.consolidateNow(TENANT);

        assertThat(completed).hasSize(2);
        assertThat(completed.get(0).phaseResults().getFirst().startedAt()).isEqualTo(START);
        assertThat(completed.get(0).phaseResults().getFirst().completedAt()).isEqualTo(START);
        assertThat(completed.get(1).phaseResults().getFirst().startedAt())
                .isEqualTo(START.plus(Duration.ofHours(1)));
    }

    private static double priority(MindMapNode node) {
        return Double.parseDouble(node.property("priority").orElseThrow());
    }
}
