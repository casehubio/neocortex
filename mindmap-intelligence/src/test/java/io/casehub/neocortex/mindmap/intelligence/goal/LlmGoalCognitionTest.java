package io.casehub.neocortex.mindmap.intelligence.goal;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.GoalDecompositionResult;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.RecognizedGoal;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalRecognitionPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalResolutionPhase;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LlmGoalCognitionTest {

    private static final String TENANT = "t1";

    /** Recognizer with a canned LLM response and a pretend pipeline. */
    static class CannedRecognizer extends LlmCognitiveGoalRecognizer {
        final String response;
        final List<String> prompts = new ArrayList<>();
        CannedRecognizer(String response) {
            super((io.casehub.platform.agent.session.SessionPipeline) null);
            this.response = response;
        }
        @Override protected boolean available() {return true;}
        @Override protected String invoke(String system, String user) {
            prompts.add(user);
            return response;
        }
    }

    static class CannedDecomposer extends LlmCognitiveGoalDecomposer {
        final String response;
        CannedDecomposer(String response) {
            super((io.casehub.platform.agent.session.SessionPipeline) null);
            this.response = response;
        }
        @Override protected boolean available() {return true;}
        @Override protected String invoke(String system, String user) {return response;}
    }

    @Test
    void parsesRecognizedGoals() {
        var goals = LlmCognitiveGoalRecognizer.parse("""
            Here you go:
            ```json
            {"goals": [
              {"description": "learn Portuguese", "origin": "explicit", "horizon": "Long", "confidence": 0.9},
              {"description": "  ", "origin": "implicit"},
              {"description": "fix the roof", "horizon": "someday", "confidence": 3}
            ]}
            ```""");
        assertThat(goals).containsExactly(
                new RecognizedGoal("learn Portuguese", "explicit", "long", 0.9),
                new RecognizedGoal("fix the roof", "implicit", null, 1.0));
    }

    @Test
    void malformedOrMissingResponsesRecogniseNothing() {
        assertThat(LlmCognitiveGoalRecognizer.parse(null)).isEmpty();
        assertThat(LlmCognitiveGoalRecognizer.parse("no json here")).isEmpty();
        assertThat(LlmCognitiveGoalRecognizer.parse("{\"goals\": 3}")).isEmpty();
        assertThat(LlmCognitiveGoalRecognizer.parse("{not json}")).isEmpty();
    }

    @Test
    void withoutASessionPipelineItBehavesLikeTheNoOp() {
        var recognizer = new LlmCognitiveGoalRecognizer((io.casehub.platform.agent.session.SessionPipeline) null);
        assertThat(recognizer.recognize("I want to run a marathon", List.of(), TENANT)).isEmpty();
        var decomposer = new LlmCognitiveGoalDecomposer((io.casehub.platform.agent.session.SessionPipeline) null);
        assertThat(decomposer.decompose("run a marathon", List.of(), TENANT)).isEqualTo(GoalDecompositionResult.EMPTY);
    }

    @Test
    void parsesDecompositionAndKeepsOnlyKnownGoalEdges() {
        var r = LlmCognitiveGoalDecomposer.parse("""
            {"subGoals": [{"description": "build base mileage", "horizon": "medium"},
                          {"description": "buy shoes", "horizon": "immediate"},
                          {"description": "run a marathon"}],
             "relationships": [{"source": "buy shoes", "target": "build base mileage", "type": "enables"},
                               {"source": "goal", "target": "build base mileage", "type": "decomposes-into"},
                               {"source": "buy shoes", "target": "a stranger", "type": "enables"},
                               {"source": "buy shoes", "target": "build base mileage", "type": "loves"}]}""",
                "run a marathon");
        assertThat(r.subGoals()).extracting(GoalDecompositionResult.SubGoal::description)
                .containsExactly("build base mileage", "buy shoes");
        assertThat(r.relationships()).containsExactlyInAnyOrder(
                new GoalDecompositionResult.GoalRelationship("buy shoes", "build base mileage", "enables"),
                new GoalDecompositionResult.GoalRelationship("run a marathon", "build base mileage", "decomposes-into"),
                new GoalDecompositionResult.GoalRelationship("run a marathon", "buy shoes", "decomposes-into"));
        assertThat(LlmCognitiveGoalDecomposer.parse("{}", "x")).isEqualTo(GoalDecompositionResult.EMPTY);
    }

    @Test
    void recognitionPhaseCreatesGoalNodesFromTheLlmRecognizer() {
        var store = new InMemoryMindMapStore();
        String goals = store.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        var memory = new InMemoryMemoryStore(new CurrentPrincipal() {
            @Override public String actorId() {return "actor";}
            @Override public Set<String> groups() {return Set.of();}
            @Override public String tenancyId() {return TENANT;}
            @Override public boolean isCrossTenantAdmin() {return true;}
        });
        memory.store(MemoryInput.of("agent-1", new MemoryDomain("experience"), TENANT,
                "I keep thinking I should learn Portuguese before the trip"));
        var recognizer = new CannedRecognizer(
                "{\"goals\": [{\"description\": \"learn Portuguese\", \"origin\": \"explicit\", \"horizon\": \"short\", \"confidence\": 0.8}]}");

        new GoalRecognitionPhase(store, memory, recognizer).run(TENANT, List.of());

        List<MindMapNode> nodes = store.nodesIn(goals, TENANT);
        assertThat(nodes).extracting(MindMapNode::name).containsExactly("learn Portuguese");
        assertThat(nodes.getFirst().property("horizon")).contains("short");
        assertThat(nodes.getFirst().property("recognitionSource")).contains("explicit");
        assertThat(recognizer.prompts.getFirst()).contains("learn Portuguese before the trip");
    }

    @Test
    void resolutionPhaseExpandsAnUrgentGoalWithTheLlmDecomposer() {
        var store = new InMemoryMindMapStore();
        String goals = store.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        String goalId = store.addNode(NodeInput.of("run a marathon", goals)
                .withProperties(Map.of("description", "run a marathon", "status", "active", "urgency", "0.9")), TENANT);
        var decomposer = new CannedDecomposer(
                "{\"subGoals\": [{\"description\": \"build base mileage\", \"horizon\": \"medium\"}], \"relationships\": []}");

        new GoalResolutionPhase(store, decomposer, (a, t) -> Map.of()).run(TENANT, List.of());

        assertThat(store.nodesIn(goals, TENANT)).extracting(MindMapNode::name).contains("build base mileage");
        assertThat(store.neighbors(goalId, "decomposes-into", TENANT)).extracting(MindMapEdge::edgeType)
                .containsExactly("decomposes-into");
        assertThat(store.getNode(goalId, TENANT).property("resolution")).contains("high");
    }

    @Test
    void phasesForwardTheSchedulersPipelineToLlmBackends() {
        var recognizer = new LlmCognitiveGoalRecognizer((io.casehub.platform.agent.session.SessionPipeline) null);
        assertThat(recognizer.available()).isFalse();
        var phase = new GoalRecognitionPhase(new InMemoryMindMapStore(), null, recognizer);
        phase.setSessionPipeline(new io.casehub.platform.agent.session.SessionPipeline(null, "test", 1, 1));
        assertThat(recognizer.available()).isTrue();
    }
}
