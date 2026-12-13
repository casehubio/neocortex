package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SubgraphUtilsTest {

    private MindMapStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
    }

    @Test
    void ensureSubgraphCreatesWhenAbsent() {
        String id = SubgraphUtils.ensureSubgraph(store, SubgraphTypes.PLACE, "t1");
        assertThat(id).isNotNull();
        assertThat(store.listSubgraphs("t1")).hasSize(1);
    }

    @Test
    void ensureSubgraphReusesExisting() {
        String first = SubgraphUtils.ensureSubgraph(store, SubgraphTypes.PLACE, "t1");
        String second = SubgraphUtils.ensureSubgraph(store, SubgraphTypes.PLACE, "t1");
        assertThat(second).isEqualTo(first);
        assertThat(store.listSubgraphs("t1")).hasSize(1);
    }

    @Test
    void ensureSubgraphDifferentTypesCreatesSeparate() {
        String place = SubgraphUtils.ensureSubgraph(store, SubgraphTypes.PLACE, "t1");
        String activity = SubgraphUtils.ensureSubgraph(store, SubgraphTypes.ACTIVITY, "t1");
        assertThat(place).isNotEqualTo(activity);
        assertThat(store.listSubgraphs("t1")).hasSize(2);
    }

    @Test
    void ensureSubgraphWithExplicitName() {
        String id = SubgraphUtils.ensureSubgraph(store, "Cognitive", SubgraphTypes.COGNITIVE, "t1");
        assertThat(id).isNotNull();
        var sg = store.listSubgraphs("t1").get(0);
        assertThat(sg.type()).isEqualTo(SubgraphTypes.COGNITIVE);
    }

    // --- whose subgraph, whose person node (isolation audit U16, U18) ---

    @org.junit.jupiter.api.Test
    void cognitiveSubgraphOf_isTheAgentsOwn_notOneWhoseNameMerelyContainsTheAgentId() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        String joannas = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "cognitive-joanna", io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), "t");
        assertThat(SubgraphUtils.cognitiveSubgraphOf(store, "t", "ann")).isNull();

        String anns = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "cognitive-ann", io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), "t");
        assertThat(SubgraphUtils.cognitiveSubgraphOf(store, "t", "ann")).isEqualTo(anns);
        assertThat(SubgraphUtils.cognitiveSubgraphOf(store, "t", "joanna")).isEqualTo(joannas);
    }

    @org.junit.jupiter.api.Test
    void cognitiveSubgraphOf_fallsBackToTheSubgraphWhereTheAgentOwnsNodes() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        String bens = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "beliefs-of-ben", io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), "t");
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("x", bens).withProperties(java.util.Map.of("agent-id", "ben")), "t");
        String minds = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "minds", io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), "t");
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("y", minds).withProperties(java.util.Map.of("agent-id", "be")), "t");

        assertThat(SubgraphUtils.cognitiveSubgraphOf(store, "t", "be")).isEqualTo(minds);
        assertThat(SubgraphUtils.cognitiveSubgraphOf(store, "t", "ben")).isEqualTo(bens);
    }

    @org.junit.jupiter.api.Test
    void personNodeOf_isTheNodeOfThatAgent_notTheFirstNodeThatMentionsIt() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        String people = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "people", io.casehub.neocortex.mindmap.SubgraphTypes.PERSON, null), "t");
        // Nodes that mention "ann" and are not Ann: a longer id, and another agent's overlay about her.
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("joanna", people)
                .withProperties(java.util.Map.of("agentId", "joanna", "archetype-1-family", "ruler")), "t");
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("overlay-ben-ann", people)
                .withTraits(java.util.Set.of("overlay"))
                .withProperties(java.util.Map.of("agentId", "ben", "archetype-1-family", "outlaw")), "t");
        assertThat(SubgraphUtils.personNodeOf(store, "ann", "t")).isEmpty();

        String ann = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("ann", people)
                .withProperties(java.util.Map.of("archetype-1-family", "sage")), "t");
        assertThat(SubgraphUtils.personNodeOf(store, "ann", "t")).map(io.casehub.neocortex.mindmap.MindMapNode::id).contains(ann);
    }

    /**
     * What another agent keeps about Ann (its own private node that stands for her in its view) is never
     * Ann's person node: her archetype is not read from another agent's notes, and theirs do not hide hers.
     */
    @org.junit.jupiter.api.Test
    void personNodeOf_isNeverAnotherAgentsPrivateNodeAboutThatAgent() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        String people = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "people", io.casehub.neocortex.mindmap.SubgraphTypes.PERSON, null), "t");
        for (int i = 0; i < 40; i++) {
            store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("ann", people)
                    .withProperties(java.util.Map.of("agentId", "ann", "agent-id", "ben" + i,
                            "archetype-1-family", "outlaw")), "t");
        }
        assertThat(SubgraphUtils.personNodeOf(store, "ann", "t")).isEmpty();

        String own = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("ann", people)
                .withProperties(java.util.Map.of("agent-id", "ann", "archetype-1-family", "sage")), "t");
        String shared = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("ann", people)
                .withProperties(java.util.Map.of("visibility", "public", "archetype-1-family", "sage")), "t");
        assertThat(SubgraphUtils.personNodeOf(store, "ann", "t")).map(io.casehub.neocortex.mindmap.MindMapNode::id)
                .get().isIn(own, shared);
    }
}
