package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.cognitive.ModulationProfile;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.Subject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GoalRelevanceModulationFactorTest {

    private InMemoryMindMapStore store;
    private String goalSgId;
    private String conceptSgId;
    private static final String TENANT = "t1";
    private static final ModulationProfile<Memory> PROFILE = ModulationProfiles.MEMORY;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        conceptSgId = store.createSubgraph(
                new SubgraphInput("Concepts", SubgraphTypes.CONCEPT, null), TENANT);
    }

    private Memory memory(String entityId) {
        return new Memory("m1", Subject.of("concept", entityId),
                new MemoryDomain("experience"), TENANT, null,
                "test", Map.of(), Instant.now(),
                new Confidence(ConfidenceOrigin.STATED, 0.8, null),
                null, null, null, null, Set.of());
    }

    /** Retrieval for one agent is weighted by that agent's goals (and public ones), never another's. */
    @Test
    void anotherAgentsGoal_doesNotWeightThisAgentsRetrieval() {
        String bensGoal = store.addNode(NodeInput.of("Learn ML", goalSgId)
                .withProperties(Map.of("status", "active", "agent-id", "ben")), TENANT);
        String avasGoal = store.addNode(NodeInput.of("Learn to sail", goalSgId)
                .withProperties(Map.of("status", "active", "agent-id", "ava")), TENANT);
        String ml = store.addNode(NodeInput.of("ML-entity", conceptSgId)
                .withProperties(Map.of("visibility", "public")), TENANT);
        store.addEdge(EdgeInput.of(ml, bensGoal, "contributes-to"), TENANT);

        // ava has a goal, and the entity is not within reach of it: ben's goal next to it does not count
        assertThat(new GoalRelevanceModulationFactor(store, TENANT, "ava").apply(memory("ML-entity"), PROFILE))
                .isEqualTo(0.0);
        assertThat(new GoalRelevanceModulationFactor(store, TENANT, "ben").apply(memory("ML-entity"), PROFILE))
                .isEqualTo(1.0);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new GoalRelevanceModulationFactor(store, TENANT, null))
                .isInstanceOf(NullPointerException.class);
        assertThat(avasGoal).isNotNull();
    }

    /**
     * Protocol section 15.3, T3. With no active goal at all the factor is neutral, so each case also holds one
     * unrelated active goal: the weight then says whether the goal under test counted.
     */
    @Test
    void aGoalWithNoStatus_weightsRetrievalAsAnActiveGoal() {
        assertThat(weightOfEntityLinkedToGoalWith(null)).isEqualTo(1.0);
        assertThat(weightOfEntityLinkedToGoalWith("active")).isEqualTo(1.0);
    }

    @Test
    void aGoalThatIsNotActive_doesNotWeightRetrieval() {
        for (String status : java.util.List.of("dormant", "abandoned", "completed", "blocked", "planned")) {
            setUp();
            assertThat(weightOfEntityLinkedToGoalWith(status)).as(status).isEqualTo(0.0);
        }
    }

    private double weightOfEntityLinkedToGoalWith(String status) {
        store.addNode(NodeInput.of("Unrelated", goalSgId)
                .withProperties(Map.of("status", "active", "agent-id", "ava")), TENANT);
        var props = new java.util.HashMap<String, String>(Map.of("agent-id", "ava"));
        if (status != null) {props.put("status", status);}
        String goalId = store.addNode(NodeInput.of("Learn ML " + status, goalSgId).withProperties(props), TENANT);
        String entityId = store.addNode(NodeInput.of("ML-entity " + status, conceptSgId)
                .withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addEdge(EdgeInput.of(entityId, goalId, "contributes-to"), TENANT);
        return new GoalRelevanceModulationFactor(store, TENANT, "ava").apply(memory("ML-entity " + status), PROFILE);
    }

    @Test
    void directEdge_returnsFullWeight() {
        String goalId = store.addNode(NodeInput.of("Learn ML", goalSgId)
                .withProperties(Map.of("description", "learn ML", "status", "active", "agent-id", "ava")), TENANT);
        String entityId = store.addNode(NodeInput.of("ML-entity", conceptSgId)
                .withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addEdge(EdgeInput.of(entityId, goalId, "contributes-to"), TENANT);

        var factor = new GoalRelevanceModulationFactor(store, TENANT, "ava");
        double weight = factor.apply(memory("ML-entity"), PROFILE);
        assertThat(weight).isEqualTo(1.0);
    }

    @Test
    void twoEdgeProximity_returnsDecayedWeight() {
        String goalId = store.addNode(NodeInput.of("Learn ML", goalSgId)
                .withProperties(Map.of("description", "learn ML", "status", "active", "agent-id", "ava")), TENANT);
        String bridgeId = store.addNode(NodeInput.of("Bridge", conceptSgId)
                .withProperties(Map.of("agent-id", "ava")), TENANT);
        String entityId = store.addNode(NodeInput.of("Entity", conceptSgId)
                .withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addEdge(EdgeInput.of(bridgeId, goalId, "contributes-to"), TENANT);
        store.addEdge(EdgeInput.of(entityId, bridgeId, "enables"), TENANT);

        var factor = new GoalRelevanceModulationFactor(store, TENANT, "ava");
        double weight = factor.apply(memory("Entity"), PROFILE);
        assertThat(weight).isEqualTo(0.7);
    }

    @Test
    void noEntityNode_returnsNeutral() {
        store.addNode(NodeInput.of("Learn ML", goalSgId)
                .withProperties(Map.of("description", "learn ML", "status", "active", "agent-id", "ava")), TENANT);

        var factor = new GoalRelevanceModulationFactor(store, TENANT, "ava");
        double weight = factor.apply(memory("nonexistent"), PROFILE);
        assertThat(weight).isEqualTo(1.0);
    }

    @Test
    void noActiveGoals_returnsNeutral() {
        store.addNode(NodeInput.of("Done goal", goalSgId)
                .withProperties(Map.of("description", "done", "status", "completed", "agent-id", "ava")), TENANT);

        var factor = new GoalRelevanceModulationFactor(store, TENANT, "ava");
        double weight = factor.apply(memory("some-entity"), PROFILE);
        assertThat(weight).isEqualTo(1.0);
    }

    @Test
    void fourPlusEdges_returnsZero() {
        String goalId = store.addNode(NodeInput.of("Goal", goalSgId)
                .withProperties(Map.of("description", "goal", "status", "active", "agent-id", "ava")), TENANT);
        String n1 = store.addNode(NodeInput.of("N1", conceptSgId).withProperties(Map.of("agent-id", "ava")), TENANT);
        String n2 = store.addNode(NodeInput.of("N2", conceptSgId).withProperties(Map.of("agent-id", "ava")), TENANT);
        String n3 = store.addNode(NodeInput.of("N3", conceptSgId).withProperties(Map.of("agent-id", "ava")), TENANT);
        String entity = store.addNode(NodeInput.of("Far", conceptSgId).withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addEdge(EdgeInput.of(n1, goalId, "enables"), TENANT);
        store.addEdge(EdgeInput.of(n2, n1, "enables"), TENANT);
        store.addEdge(EdgeInput.of(n3, n2, "enables"), TENANT);
        store.addEdge(EdgeInput.of(entity, n3, "enables"), TENANT);

        var factor = new GoalRelevanceModulationFactor(store, TENANT, "ava");
        double weight = factor.apply(memory("Far"), PROFILE);
        assertThat(weight).isEqualTo(0.0);
    }
}
