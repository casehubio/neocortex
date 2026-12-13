package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.cognitive.index.AffinityProfile;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AffinityGoalSeedingTest {

    @Test
    void writesGoalNodesForAffinitiesAboveThreshold() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("mastery-and-competence",
                        "intellectual-competence", 0.8, null),
                new SeededAffinity("creative-expression",
                        null, 0.6, "Express ideas unconventionally")),
                null);
        int count = SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        assertEquals(2, count);
        var goals = goalNodes(store);
        assertEquals(2, goals.size());
    }

    @Test
    void skipsAffinitiesBelowThreshold() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("weak-domain", null, 0.2, null)),
                null);
        int count = SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        assertEquals(0, count);
    }

    @Test
    void usesContentWhenProvided() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("art", null, 0.7,
                        "Create visual art that challenges perception")),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = goalNodes(store);
        assertEquals("Create visual art that challenges perception",
                goals.get(0).name());
    }

    @Test
    void derivesTextFromSubdomainWhenNoContent() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("mastery-and-competence",
                        "intellectual-competence", 0.8, null)),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = goalNodes(store);
        assertTrue(goals.get(0).name().contains("intellectual-competence"));
    }

    @Test
    void derivesTextFromDomainWhenNoSubdomain() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("creative-expression",
                        null, 0.7, null)),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = goalNodes(store);
        assertTrue(goals.get(0).name().contains("creative-expression"));
    }

    @Test
    void setsProvenanceAndProperties() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("art", "painting", 0.7, null)),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = goalNodes(store);
        var node = goals.get(0);
        assertEquals("art", node.properties().get("source-affinity"));
        assertEquals("painting", node.properties().get("affinity-subdomain"));
        assertEquals("0.7", node.properties().get("priority"));
        assertEquals("ongoing", node.properties().get("horizon"));
        assertEquals("agent1", node.properties().get("agent-id"));
    }

    private static List<? extends MindMapNode> goalNodes(InMemoryMindMapStore store) {
        return store.search(MindMapQuery.of("tenant1", 100)
                .withType(SubgraphTypes.GOAL));
    }
}
