package io.casehub.neocortex.mindmap.inmem;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.EdgeTypeDefinition;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapVocabulary;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeRef;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryMindMapStoreSnapshotTest {

    static final Instant START = Instant.parse("2026-01-05T08:00:00Z");
    static final String T = "t1";

    static InMemoryMindMapStore store(SimulatedClock clock) {
        return new InMemoryMindMapStore(clock, IdSource.sequence("mm"));
    }

    static void populate(InMemoryMindMapStore s, SimulatedClock clock) {
        s.registerVocabulary(new MindMapVocabulary(List.of(new EdgeTypeDefinition("knows", Set.of("met"), 30.0))));
        var sg = s.createSubgraph(new SubgraphInput("people", SubgraphTypes.PERSON, null), T);
        clock.advance(Duration.ofMinutes(1));
        var a = s.addNode(NodeInput.of("Ada", sg).withTraits(Set.of("z", "a")).withProperties(Map.of("k2", "v", "k1", "w"))
                                   .withConfidence(Confidence.stated(0.9, START)), T);
        var b = s.addNode(NodeInput.of("Ben", sg).withRefs(Set.of(new NodeRef("x", "1", null))), T);
        s.addNode(NodeInput.of("Other tenant", sg), "t2");
        clock.advance(Duration.ofMinutes(1));
        s.addEdge(EdgeInput.of(a, b, "met"), T);
        s.updateNode(b, NodeUpdate.empty().withPleasure(0.3), T);
        s.addAlias(a, "Ada L", T);
        var c = s.addNode(NodeInput.of("Gone", sg), T);
        s.supersede(c, a, "merged", T);
    }

    @Test
    void sameScriptSameIdsAndTimes() {
        var c1 = new SimulatedClock(START);
        var s1 = store(c1);
        populate(s1, c1);
        var c2 = new SimulatedClock(START);
        var s2 = store(c2);
        populate(s2, c2);
        assertThat(s2.snapshot(T)).isEqualTo(s1.snapshot(T));
        assertThat(s1.snapshot(T).nodes().getFirst().id()).isEqualTo("mm-000000000002");
        assertThat(s1.snapshot(T).nodes().getFirst().createdAt()).isEqualTo(START.plus(Duration.ofMinutes(1)));
    }

    @Test
    void restoringIntoANewStoreGivesTheSameContentAndContinuesTheIdSequence() {
        var clock = new SimulatedClock(START);
        var original = store(clock);
        populate(original, clock);
        var saved = original.snapshot(T);

        var copy = store(new SimulatedClock(clock.instant()));
        copy.restore(saved);
        assertThat(copy.snapshot(T)).isEqualTo(saved);
        assertThat(copy.search(MindMapQuery.of(T, 100)).stream().map(n -> n.name()).toList())
                .containsExactly("Ada", "Ben");
        assertThat(copy.resolveNode("ada l", null, T).name()).isEqualTo("Ada");
        assertThat(copy.getSupersessionStatus(saved.nodes().getLast().id(), T).superseded()).isTrue();

        var sg = saved.subgraphs().getFirst().id();
        assertThat(copy.addNode(NodeInput.of("Next", sg), T)).isEqualTo(original.addNode(NodeInput.of("Next", sg), T));
    }

    @Test
    void aSnapshotSharesNothingWithTheLiveStore() {
        var clock = new SimulatedClock(START);
        var s = store(clock);
        populate(s, clock);
        var saved = s.snapshot(T);
        var ada = saved.nodes().getFirst().id();
        s.updateNode(ada, NodeUpdate.empty().withPropertiesToSet(Map.of("k1", "changed")).withTraitsToAdd(Set.of("new")), T);
        assertThat(saved.nodes().getFirst().properties()).containsEntry("k1", "w");
        assertThat(saved.nodes().getFirst().traits()).containsExactly("a", "z");

        var restored = store(clock);
        restored.restore(saved);
        restored.updateNode(ada, NodeUpdate.empty().withPropertiesToSet(Map.of("k1", "again")), T);
        assertThat(saved.nodes().getFirst().properties()).containsEntry("k1", "w");
    }

    @Test
    void restoreReplacesOnlyTheTenantAndRejectsAForeignIdWithoutChangingAnything() {
        var clock = new SimulatedClock(START);
        var s = store(clock);
        populate(s, clock);
        var otherBefore = s.snapshot("t2");
        var empty = new InMemoryMindMapStore(clock, IdSource.sequence("mm")).snapshot(T);
        s.restore(empty);
        assertThat(s.snapshot(T).nodes()).isEmpty();
        assertThat(s.snapshot("t2").nodes()).isEqualTo(otherBefore.nodes());
        // The sequence is store-wide: it does not move back over an id another tenant still holds.
        var next = s.addNode(NodeInput.of("After", otherBefore.nodes().getFirst().subgraphId()), T);
        assertThat(next).isGreaterThan(otherBefore.nodes().getFirst().id());
        s.restore(empty);

        var foreign = otherBefore.nodes().getFirst();
        var bad = new io.casehub.neocortex.mindmap.MindMapStoreSnapshot(T, null, List.of(), List.of(foreign),
                List.of(), Map.of(), List.of());
        var beforeBad = s.snapshot(T);
        assertThatThrownBy(() -> s.restore(bad)).isInstanceOf(IllegalArgumentException.class)
                                                 .hasMessageContaining("belongs to tenant t2");
        assertThat(s.snapshot(T)).isEqualTo(beforeBad);
    }
}
