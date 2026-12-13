package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.CognitiveGoalRecognizer;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.RecognizedGoal;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GoalRecognitionPhaseTest {


    private InMemoryMindMapStore mindMapStore;
    private InMemoryMemoryStore memoryStore;
    private String goalSubgraphId;
    private static final String TENANT = "t1";

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @BeforeEach
    void setUp() {
        mindMapStore = new InMemoryMindMapStore();
        memoryStore = new InMemoryMemoryStore(principal);
        goalSubgraphId = mindMapStore.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
    }

    private GoalRecognitionPhase phase(CognitiveGoalRecognizer recognizer) {
        return new GoalRecognitionPhase(mindMapStore, memoryStore, recognizer);
    }

    @Test
    void phaseNameAndPriority() {
        var p = phase((text, existing, tid) -> List.of());
        assertThat(p.name()).isEqualTo("goal-recognition");
    }

    // --- isolation between agents (audit U6) ---

    @Test
    void recognisedGoal_belongsToTheAgentWhoseExperienceProducedIt() {
        memoryStore.store(MemoryInput.ownedBy(io.casehub.neocortex.memory.Subject.of("agent", "ava"),
                new MemoryDomain("experience"), TENANT, "I must find the heir before the others do",
                io.casehub.platform.api.identity.PrincipalId.agent("ava")));
        memoryStore.store(MemoryInput.ownedBy(io.casehub.neocortex.memory.Subject.of("agent", "ben"),
                new MemoryDomain("experience"), TENANT, "I want a quiet evening",
                io.casehub.platform.api.identity.PrincipalId.agent("ben")));
        mindMapStore.addNode(NodeInput.of("ben's standing goal", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ben")), TENANT);

        var texts = new java.util.ArrayList<String>();
        var contexts = new java.util.ArrayList<List<MindMapNode>>();
        CognitiveGoalRecognizer recognizer = (text, existing, tid) -> {
            texts.add(text);
            contexts.add(existing);
            return text.contains("heir")
                   ? List.of(new RecognizedGoal("find the heir", "conversation", "short", 0.9))
                   : List.of();
        };
        var p = phase(recognizer);
        p.beginTick();
        p.run(TENANT, List.of());

        // one recogniser call per agent, never both agents' text in one
        assertThat(texts).hasSize(2).noneMatch(t -> t.contains("heir") && t.contains("quiet evening"));
        // ava's call does not carry ben's goal as context
        int avaCall = texts.get(0).contains("heir") ? 0 : 1;
        assertThat(contexts.get(avaCall)).isEmpty();
        var goal = mindMapStore.nodesIn(goalSubgraphId, TENANT).stream()
                .filter(n -> n.name().equals("find the heir")).findFirst().orElseThrow();
        assertThat(goal.properties()).containsEntry("agent-id", "ava");
        assertThat(goal.principalId()).isEqualTo(io.casehub.platform.api.identity.PrincipalId.agent("ava"));
        assertThat(p.signals()).isNotEmpty().allSatisfy(s -> assertThat(s.principalId()).isEqualTo("ava"));
    }

    @Test
    void recognizesGoalFromExperienceMemory() {
        memoryStore.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                                         "I really want to learn quantum computing"));

        CognitiveGoalRecognizer recognizer = (text, existing, tid) ->
                                                     List.of(new RecognizedGoal("learn quantum computing",
                                                                                "conversation", "long", 0.85));

        phase(recognizer).run(TENANT, List.of());

        List<MindMapNode> goals = mindMapStore.nodesIn(goalSubgraphId, TENANT);
        assertThat(goals).hasSize(1);
        assertThat(goals.get(0).name()).isEqualTo("learn quantum computing");
        assertThat(goals.get(0).property("recognitionSource")).contains("conversation");
        assertThat(goals.get(0).property("horizon")).contains("long");
        assertThat(goals.get(0).property("status")).contains("active");
        assertThat(goals.get(0).property("need-tier")).contains("TASKS");
        assertThat(goals.get(0).property("goal-tier")).contains("STRATEGIC");
        assertThat(goals.get(0).property("initial-emotion")).contains("HOPE");
        assertThat(goals.get(0).property("initial-emotion-intensity")).contains("0.85");
    }

    @Test
    void deduplicatesAgainstExistingGoals() {
        mindMapStore.addNode(NodeInput.of("learn quantum computing", goalSubgraphId)
                .withProperties(Map.of("description", "learn quantum computing",
                        "status", "active", "agent-id", "agent-1")), TENANT);

        memoryStore.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                "I really want to learn quantum computing"));

        CognitiveGoalRecognizer recognizer = (text, existing, tid) ->
                List.of(new RecognizedGoal("learn quantum computing",
                        "conversation", "long", 0.85));

        phase(recognizer).run(TENANT, List.of());

        List<MindMapNode> goals = mindMapStore.nodesIn(goalSubgraphId, TENANT);
        assertThat(goals).hasSize(1);
    }

    @Test
    void deduplicatesViaJaroWinklerSimilarity() {
        mindMapStore.addNode(NodeInput.of("learn quantum computing", goalSubgraphId)
                                      .withProperties(Map.of("description", "learn quantum computing",
                                                             "status", "active", "agent-id", "agent-1")), TENANT);

        memoryStore.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                                         "I want to study quantum computation"));

        CognitiveGoalRecognizer recognizer = (text, existing, tid) ->
                                                     List.of(new RecognizedGoal("learn quantum computation",
                                                                                "conversation", "long", 0.8));

        phase(recognizer).run(TENANT, List.of());

        List<MindMapNode> goals = mindMapStore.nodesIn(goalSubgraphId, TENANT);
        assertThat(goals).hasSize(1);
    }

    @Test
    void deduplicatesAgainstExistingGoalDescription() {
        mindMapStore.addNode(NodeInput.of("goal-node-1", goalSubgraphId)
                                      .withProperties(Map.of("description", "improve physical fitness",
                                                             "status", "active", "agent-id", "agent-1")), TENANT);

        memoryStore.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                                         "I want to get fit"));

        CognitiveGoalRecognizer recognizer = (text, existing, tid) ->
                                                     List.of(new RecognizedGoal("improve physical fitness",
                                                                                "conversation", "medium", 0.9));

        phase(recognizer).run(TENANT, List.of());

        List<MindMapNode> goals = mindMapStore.nodesIn(goalSubgraphId, TENANT);
        assertThat(goals).hasSize(1);
    }


    @Test
    void noOpRecognizerCreatesNothing() {
        memoryStore.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                "Some experience text"));

        phase((text, existing, tid) -> List.of()).run(TENANT, List.of());

        List<MindMapNode> goals = mindMapStore.nodesIn(goalSubgraphId, TENANT);
        assertThat(goals).isEmpty();
    }

    @Test
    void noMemories_doesNotCallRecognizer() {
        CognitiveGoalRecognizer recognizer = (text, existing, tid) -> {
            throw new AssertionError("Should not be called with no memories");
        };

        phase(recognizer).run(TENANT, List.of());
    }

    @Test
    void noGoalSubgraph_doesNothing() {
        var emptyMindMap = new InMemoryMindMapStore();
        new GoalRecognitionPhase(emptyMindMap, memoryStore,
                (text, existing, tid) -> List.of()).run(TENANT, List.of());
    }
}
