package io.casehub.neocortex.cognitive.index.prospect;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class StandingProspectsTest {

    private static final Instant START = Instant.parse("2026-11-01T09:00:00Z");
    private static final Instant EXAM = Instant.parse("2026-11-15T09:00:00Z");
    private static final String TENANT = "tenant";

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() {return "test";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return TENANT;}
        @Override public boolean isCrossTenantAdmin() {return false;}
    };

    private final AtomicReference<Instant> now = new AtomicReference<>(START);
    private final Clock clock = new Clock() {
        @Override public java.time.ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(java.time.ZoneId zone) {return this;}
        @Override public Instant instant() {return now.get();}
    };

    private InMemoryMindMapStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        var sg = store.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), TENANT);
        store.addNode(NodeInput.of("final exam", sg)
                               .withProperties(java.util.Map.of("visibility", "public"))
                               .withValidFrom(EXAM)
                               .withPleasure(-0.8)
                               .withConfidence(Confidence.stated(1.0, START)), TENANT);
    }

    @Test
    void aProspectIsHeldForAsLongAsTheEventIsAheadAndGrowsDayByDay() {
        var prospects = new StandingProspects(store, null, clock, AnticipationConfig.defaults());

        double previous = 0.0;
        for (int day = 0; day < 14; day++) {
            now.set(START.plus(Duration.ofDays(day)));
            var held = prospects.current("alice", TENANT);
            assertThat(held).as("day %d", day).hasSize(1);
            assertThat(held.getFirst().intensity()).isGreaterThan(previous);
            previous = held.getFirst().intensity();
        }

        now.set(EXAM.plus(Duration.ofHours(1)));
        assertThat(prospects.current("alice", TENANT)).as("its outcome is not yet known").hasSize(1);

        prospects.settle("alice", TENANT, prospects.current("alice", TENANT).getFirst().nodeId());
        assertThat(prospects.current("alice", TENANT)).as("once the agent knows how it went").isEmpty();
        assertThat(prospects.current("bob", TENANT)).as("someone who has not heard still waits").hasSize(1);

        now.set(EXAM.plus(Duration.ofDays(2)));
        assertThat(prospects.current("bob", TENANT)).as("with no word after a day it is let go").isEmpty();
    }

    @Test
    void theBuildUpIsWrittenAsAnticipatoryAffectOnlyWhenItMoves() {
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var prospects = new StandingProspects(store, memory, clock, AnticipationConfig.defaults());

        prospects.currentAndRecord("alice", TENANT);
        prospects.currentAndRecord("alice", TENANT);   // same instant: nothing new to say
        assertThat(memory.scan(new MemoryScanRequest(TENANT, "affect", null, null, 50, null, null))).hasSize(1);

        now.set(EXAM.minus(Duration.ofHours(12)));
        prospects.currentAndRecord("alice", TENANT);

        var entries = memory.scan(new MemoryScanRequest(TENANT, "affect", null, null, 50, null, null));
        assertThat(entries).hasSize(2);
        assertThat(entries).allSatisfy(e -> {
            assertThat(e.attributes()).containsEntry("affect-type", "anticipatory");
            assertThat(e.pleasure()).isNegative();
        });
        assertThat(entries.get(1).pleasure()).as("dread has deepened").isLessThan(entries.get(0).pleasure());
    }

    @Test
    void eachAgentRecordsItsOwnBuildUp() {
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var prospects = new StandingProspects(store, memory, clock, AnticipationConfig.defaults());

        prospects.currentAndRecord("alice", TENANT);
        prospects.currentAndRecord("bob", TENANT);

        assertThat(memory.scan(new MemoryScanRequest(TENANT, "affect", null, null, 50, null, null))).hasSize(2);
    }

    /** An upcoming event is a prospect for the agents who may see it: its owner, or everyone when public. */
    @Test
    void anEventWithNoOwnerIsNobodysProspect_anOwnedEventIsItsOwnersOnly() {
        store = new InMemoryMindMapStore();
        var sg = store.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), TENANT);
        store.addNode(NodeInput.of("nobody's hearing", sg).withValidFrom(EXAM).withPleasure(-0.8)
                               .withConfidence(Confidence.stated(1.0, START)), TENANT);
        store.addNode(NodeInput.of("alice's interview", sg).withValidFrom(EXAM).withPleasure(-0.8)
                               .withProperties(java.util.Map.of("agent-id", "alice"))
                               .withConfidence(Confidence.stated(1.0, START)), TENANT);
        store.addNode(NodeInput.of("the town fair", sg).withValidFrom(EXAM).withPleasure(0.8)
                               .withProperties(java.util.Map.of("visibility", "public"))
                               .withConfidence(Confidence.stated(1.0, START)), TENANT);
        var prospects = new StandingProspects(store, null, clock, AnticipationConfig.defaults());

        assertThat(prospects.current("alice", TENANT)).hasSize(2);
        assertThat(prospects.current("bob", TENANT)).hasSize(1);
    }
}
