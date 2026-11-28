package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.RecurringThoughtConfig;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.ContinuumPosition;
import io.casehub.neocortex.mindmap.CuriosityConfig;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Intelligence components read time only from their injected clock. */
class InjectedClockIntelligenceTest {

    private static final String TENANT = "test-tenant";

    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) {this.now = now;}
        void advance(Duration d) {now = now.plus(d);}
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() {return "actor";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return TENANT;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    @Test
    void recurrenceWindowEndsAtTheClocksInstant() {
        var mindMap = new InMemoryMindMapStore();
        var memory  = new InMemoryMemoryStore(principal);
        String sg = mindMap.createSubgraph(new SubgraphInput("c", SubgraphTypes.CONCEPT, null), TENANT);
        Instant created = Instant.now(); // the in-memory store stamps memories with the system clock
        String nodeId = mindMap.addNode(NodeInput.of("topic", sg)
                .withConfidence(Confidence.stated(0.3, created)).withPleasure(-0.7).withArousal(0.8), TENANT);
        for (int i = 0; i < 8; i++) {
            memory.store(MemoryInput.of(Subject.of("agent", "agent-1"), ExperienceEvents.DOMAIN, TENANT,
                                        "Observation about topic " + i)
                                    .withAttributes(Map.of("event-type", "observation", "subject", "topic")));
        }
        var clock  = new MutableClock(created.plus(Duration.ofMinutes(1)));
        var scorer = new RecurringThoughtScorer(mindMap, memory, clock);
        var config = RecurringThoughtConfig.defaults();

        var inside = scorer.score(nodeId, TENANT, config, null, null);
        assertThat(inside.position()).isNotEqualTo(ContinuumPosition.HEALTHY);
        assertThat(scorer.score(nodeId, TENANT, config, null, null)).isEqualTo(inside);

        clock.advance(config.recurrenceWindow().plusDays(1)); // every memory now outside the window
        var outside = scorer.score(nodeId, TENANT, config, null, null);
        assertThat(outside.position()).isEqualTo(ContinuumPosition.HEALTHY);
        assertThat(outside.thoughtRecurrence()).isZero();
    }

    @Test
    void curiosityProximityFollowsTheClock() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), TENANT);
        Instant eventAt = Instant.parse("2020-06-10T00:00:00Z");
        store.addNode(NodeInput.of("Launch", sg).withValidFrom(eventAt), TENANT);
        var clock = new MutableClock(eventAt.minus(Duration.ofDays(10)));
        var gen = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), null, null, clock);

        double far  = proximity(gen.computeSignals(TENANT, Set.of()));
        assertThat(proximity(gen.computeSignals(TENANT, Set.of()))).isEqualTo(far);
        clock.advance(Duration.ofDays(9));
        double near = proximity(gen.computeSignals(TENANT, Set.of()));
        assertThat(near).isGreaterThan(far);
        clock.advance(Duration.ofDays(2)); // event now in the past: no longer approaching
        assertThat(proximity(gen.computeSignals(TENANT, Set.of()))).isZero();
    }

    @Test
    void heuristicAppraisalStampsEmotionsFromItsClock() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        String id = store.addNode(NodeInput.of("G", sg)
                .withProperties(Map.of("status", "completed", "importance", "0.9")), TENANT);
        Instant at = Instant.parse("2020-01-01T00:00:00Z");
        var appraisal = new HeuristicGoalAppraisal(Clock.fixed(at, ZoneOffset.UTC));
        var emotions = appraisal.appraise(store.getNode(id, TENANT),
                                          new io.casehub.neocortex.mindmap.AppraisalContext(TENANT, "agent-1",
                                                  io.casehub.neocortex.cognitive.PadProjection.NEUTRAL, 0, null, null,
                                                  Map.of(), io.casehub.neocortex.mindmap.AppraisalWeights.NEUTRAL));
        assertThat(emotions).isNotEmpty();
        assertThat(emotions).allSatisfy(e -> assertThat(e.onset()).isEqualTo(at));
    }

    private static double proximity(List<CuriositySignal> signals) {
        return signals.stream().filter(s -> s.category() == SignalCategory.PROXIMITY)
                      .mapToDouble(CuriositySignal::score).max().orElse(0.0);
    }
}
