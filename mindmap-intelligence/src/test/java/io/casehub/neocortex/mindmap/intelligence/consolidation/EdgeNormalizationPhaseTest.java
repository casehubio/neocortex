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

    // --- Inverted parent-of ---

    @Test
    void inverted_parent_of_is_corrected() {
        String darwin = store.addNode(NodeInput.of("Charles Darwin", sgId), TENANT);
        String mother = store.addNode(NodeInput.of("Susannah Darwin (mother)", sgId), TENANT);
        store.addEdge(EdgeInput.of(darwin, mother, "parent-of"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(mother, "parent-of", TENANT);
        assertThat(edges).hasSize(1);
        assertThat(edges.get(0).sourceNodeId()).isEqualTo(mother);
        assertThat(edges.get(0).targetNodeId()).isEqualTo(darwin);
    }

    @Test
    void correct_parent_of_is_unchanged() {
        String parent = store.addNode(NodeInput.of("Robert Darwin", sgId), TENANT);
        String child = store.addNode(NodeInput.of("Charles Darwin", sgId), TENANT);
        store.addEdge(EdgeInput.of(parent, child, "parent-of"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(parent, "parent-of", TENANT);
        assertThat(edges).hasSize(1);
        assertThat(edges.get(0).sourceNodeId()).isEqualTo(parent);
    }

    // --- Symmetric dedup ---

    @Test
    void symmetric_duplicate_married_to_removed() {
        String a = store.addNode(NodeInput.of("Charles Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Emma Wedgwood", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "married-to"), TENANT);
        store.addEdge(EdgeInput.of(b, a, "married-to"), TENANT);

        phase.run(TENANT, List.of());

        Set<String> edgeIds = new HashSet<>();
        store.neighbors(a, "married-to", TENANT).forEach(e -> edgeIds.add(e.id()));
        store.neighbors(b, "married-to", TENANT).forEach(e -> edgeIds.add(e.id()));
        assertThat(edgeIds).hasSize(1);
    }

    @Test
    void non_symmetric_bidirectional_edges_kept() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Wallace", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "influenced-by"), TENANT);
        store.addEdge(EdgeInput.of(b, a, "influenced-by"), TENANT);

        phase.run(TENANT, List.of());

        Set<String> edgeIds = new HashSet<>();
        store.neighbors(a, "influenced-by", TENANT).forEach(e -> edgeIds.add(e.id()));
        store.neighbors(b, "influenced-by", TENANT).forEach(e -> edgeIds.add(e.id()));
        assertThat(edgeIds).hasSize(2);
    }

    // --- Directional duplicate dedup ---

    @Test
    void duplicate_edges_same_direction_deduped() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Beagle", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "participated"), TENANT);
        store.addEdge(EdgeInput.of(a, b, "participated"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(a, "participated", TENANT);
        assertThat(edges).hasSize(1);
    }

    // --- Edge corrections ---

    @Test
    void retype_correction_applied() {
        String frida = store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);
        String alejandro = store.addNode(NodeInput.of("Alejandro Gomez Arias", sgId), TENANT);
        store.addEdge(EdgeInput.of(frida, alejandro, "married-to"), TENANT);

        var rule = new EdgeCorrections.CorrectionRule(
                "married-to", "Frida Kahlo", null, "Alejandro",
                "retype", "romantic-partner");
        var corrected = new EdgeNormalizationPhase(store,
                new EdgeCorrections(List.of(rule)));
        corrected.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(frida, TENANT);
        assertThat(edges).hasSize(1);
        assertThat(edges.get(0).edgeType()).isEqualTo("romantic-partner");
    }

    @Test
    void remove_correction_applied() {
        String frida = store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);
        String zapata = store.addNode(NodeInput.of("Emiliano Zapata", sgId), TENANT);
        store.addEdge(EdgeInput.of(frida, zapata, "collaborated-with"), TENANT);

        var rule = new EdgeCorrections.CorrectionRule(
                "collaborated-with", null, "Emiliano Zapata", null,
                "remove", null);
        var corrected = new EdgeNormalizationPhase(store,
                new EdgeCorrections(List.of(rule)));
        corrected.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(frida, TENANT);
        assertThat(edges).isEmpty();
    }

    @Test
    void no_corrections_is_noop() {
        String a = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String b = store.addNode(NodeInput.of("Wallace", sgId), TENANT);
        store.addEdge(EdgeInput.of(a, b, "collaborated-with"), TENANT);

        phase.run(TENANT, List.of());

        List<MindMapEdge> edges = store.neighbors(a, "collaborated-with", TENANT);
        assertThat(edges).hasSize(1);
    }
}
