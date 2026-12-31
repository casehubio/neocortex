package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EdgeNormalizationPhaseTest {

    private static final String TENANT = "t1";

    private InMemoryMindMapStore store;
    private EdgeNormalizationPhase phase;
    private String sgId;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        phase = new EdgeNormalizationPhase(store);
        sgId = store.createSubgraph(
                new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
    }

    // --- Type normalization ---

    @Test
    void non_canonical_edge_type_is_retyped() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Natural Selection", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "depicts-concept"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(a, TENANT);
        assertThat(edges).hasSize(1);
        assertThat(edges.get(0).edgeType()).isEqualTo("embodies");
    }

    @Test
    void canonical_edge_type_is_unchanged() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("HMS Beagle", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "participated"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(a, TENANT);
        assertThat(edges).hasSize(1);
        assertThat(edges.get(0).edgeType()).isEqualTo("participated");
    }

    @Test
    void second_pass_produces_zero_outcome() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Natural Selection", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "depicts-concept"), TENANT);

        phase.runWithOutcome(TENANT, List.of());
        PhaseOutcome second = phase.runWithOutcome(TENANT, List.of());

        assertThat(second.totalMutations()).isZero();
    }
}
