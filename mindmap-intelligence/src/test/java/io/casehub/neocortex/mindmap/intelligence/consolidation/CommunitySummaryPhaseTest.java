package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommunitySummaryPhaseTest {

    private InMemoryMindMapStore store;
    private CommunitySummaryPhase phase;
    private String subgraphId;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        phase = new CommunitySummaryPhase(store, 2, 3, 5);
        subgraphId = store.createSubgraph(
            new SubgraphInput("People", SubgraphTypes.PERSON, null), "t1");
    }

    private void createTriangle(String name1, String name2, String name3) {
        String a = store.addNode(NodeInput.of(name1, subgraphId), "t1");
        String b = store.addNode(NodeInput.of(name2, subgraphId), "t1");
        String c = store.addNode(NodeInput.of(name3, subgraphId), "t1");
        store.addEdge(EdgeInput.of(a, b, "knows"), "t1");
        store.addEdge(EdgeInput.of(b, c, "knows"), "t1");
        store.addEdge(EdgeInput.of(a, c, "knows"), "t1");
    }

    @Test
    void run_noLlm_createsSummaryWithDefaultText() {
        createTriangle("Alice", "Bob", "Carol");

        phase.run("t1", List.of());

        var nodes = store.nodesIn(subgraphId, "t1");
        var summaryNodes = nodes.stream()
            .filter(n -> n.traits().contains("Summary"))
            .toList();
        assertThat(summaryNodes).hasSize(1);
        assertThat(summaryNodes.getFirst().property("coreHash")).isPresent();
        assertThat(summaryNodes.getFirst().property("memberCount")).hasValue("3");
    }

    private void triangle(String subgraph, String[] names, String[] owners) {
        String[] ids = new String[3];
        for (int i = 0; i < 3; i++) {
            ids[i] = store.addNode(NodeInput.of(names[i], subgraph)
                .withProperties(java.util.Map.of("agent-id", owners[i])), "t1");
        }
        store.addEdge(EdgeInput.of(ids[0], ids[1], "knows"), "t1");
        store.addEdge(EdgeInput.of(ids[1], ids[2], "knows"), "t1");
        store.addEdge(EdgeInput.of(ids[0], ids[2], "knows"), "t1");
    }

    /**
     * A summary names its members. It belongs to the agent whose nodes they all are; a summary of
     * several agents' nodes has no owner (so no agent sees it), and none is ever public.
     */
    @Test
    void aSummaryBelongsToTheAgentWhoseNodesItSummarises_andAMixedOneIsNobodys() {
        String mixedSg = store.createSubgraph(new SubgraphInput("Mixed", SubgraphTypes.PERSON, null), "t1");
        triangle(subgraphId, new String[]{"Alice", "Bob", "Carol"}, new String[]{"ava", "ava", "ava"});
        triangle(mixedSg, new String[]{"Dan", "Eve", "Finn"}, new String[]{"ava", "ben", "ben"});

        phase.run("t1", List.of());

        var avas = store.nodesIn(subgraphId, "t1").stream().filter(n -> n.traits().contains("Summary")).toList();
        var mixed = store.nodesIn(mixedSg, "t1").stream().filter(n -> n.traits().contains("Summary")).toList();
        assertThat(avas).hasSize(1);
        assertThat(mixed).hasSize(1);
        assertThat(io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(avas.getFirst(), "ava")).isTrue();
        assertThat(io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(avas.getFirst(), "ben")).isFalse();
        for (String agent : List.of("ava", "ben")) {
            assertThat(io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(mixed.getFirst(), agent)).isFalse();
        }
        assertThat(io.casehub.neocortex.mindmap.NodeOwnership.isPublic(avas.getFirst())).isFalse();
    }

    @Test
    void run_unchangedCluster_skipsSummary() {
        createTriangle("Alice", "Bob", "Carol");

        phase.run("t1", List.of());
        phase.run("t1", List.of());

        var summaryNodes = store.nodesIn(subgraphId, "t1").stream()
            .filter(n -> n.traits().contains("Summary"))
            .toList();
        assertThat(summaryNodes).hasSize(1);
    }

    @Test
    void run_dissolvedCluster_erasesStaleSummary() {
        String a = store.addNode(NodeInput.of("Alice", subgraphId), "t1");
        String b = store.addNode(NodeInput.of("Bob", subgraphId), "t1");
        String c = store.addNode(NodeInput.of("Carol", subgraphId), "t1");
        store.addEdge(EdgeInput.of(a, b, "knows"), "t1");
        store.addEdge(EdgeInput.of(b, c, "knows"), "t1");
        store.addEdge(EdgeInput.of(a, c, "knows"), "t1");

        phase.run("t1", List.of());
        assertThat(store.nodesIn(subgraphId, "t1").stream()
            .filter(n -> n.traits().contains("Summary")).count()).isEqualTo(1);

        store.eraseNode(c, "t1");

        phase.run("t1", List.of());
        assertThat(store.nodesIn(subgraphId, "t1").stream()
            .filter(n -> n.traits().contains("Summary")).count()).isEqualTo(0);
    }

    @Test
    void run_disabledByDefault_doesNothing() {
        createTriangle("X", "Y", "Z");

        var disabledPhase = new CommunitySummaryPhase(store, 2, 3, 5, false);
        disabledPhase.run("t1", List.of());

        var summaries = store.search(
                MindMapQuery.of("t1", 100).withTraits(java.util.Set.of("Summary")));
        assertThat(summaries).isEmpty();
    }


    @Test
    void name_returnsCommunitySummary() {
        assertThat(phase.name()).isEqualTo("community-summary");
    }
}
