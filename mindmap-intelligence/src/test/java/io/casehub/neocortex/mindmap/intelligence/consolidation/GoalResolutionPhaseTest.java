package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.CognitiveGoalDecomposer;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.GoalDecompositionResult;
import io.casehub.neocortex.mindmap.GoalLifecycleProvider;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class GoalResolutionPhaseTest {

    private InMemoryMindMapStore store;
    private String goalSubgraphId;
    private static final String TENANT = "t1";

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        goalSubgraphId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
    }

    private GoalResolutionPhase phase(CognitiveGoalDecomposer decomposer,
                                       GoalLifecycleProvider lifecycleProvider) {
        return new GoalResolutionPhase(store, decomposer, lifecycleProvider);
    }

    private GoalResolutionPhase noOpPhase() {
        return phase(
                (desc, ctx, tid) -> GoalDecompositionResult.EMPTY,
                (agentId, tid) -> Map.of());
    }

    // --- Phase metadata ---

    @Test
    void phaseNameAndPriority() {
        var p = noOpPhase();
        assertThat(p.name()).isEqualTo("goal-resolution");
    }

    // --- Prune step ---

    @Test
    void prune_collapsesDistantGoalSubNodes() {
        String parentId = store.addNode(NodeInput.of("Learn ML", goalSubgraphId)
                .withProperties(Map.of("description", "learn machine learning",
                        "status", "active", "horizon", "aspirational",
                        "resolution", "high")), TENANT);

        String sub1 = store.addNode(NodeInput.of("Linear Algebra", goalSubgraphId)
                .withProperties(Map.of("description", "learn linear algebra",
                        "status", "active")), TENANT);
        String sub2 = store.addNode(NodeInput.of("Calculus", goalSubgraphId)
                .withProperties(Map.of("description", "learn calculus",
                        "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(parentId, sub1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parentId, sub2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode parent = store.getNode(parentId, TENANT);
        assertThat(parent.property("resolution")).contains("low");
        assertThat(store.getNode(sub1, TENANT)).isNull();
        assertThat(store.getNode(sub2, TENANT)).isNull();
    }

    @Test
    void prune_doesNotCollapsUrgentGoals() {
        String parentId = store.addNode(NodeInput.of("Ship feature", goalSubgraphId)
                .withProperties(Map.of("description", "ship the feature",
                        "status", "active", "horizon", "immediate",
                        "resolution", "high", "urgency", "0.9")), TENANT);

        String sub1 = store.addNode(NodeInput.of("Write tests", goalSubgraphId)
                .withProperties(Map.of("description", "write tests",
                        "status", "active")), TENANT);
        store.addEdge(EdgeInput.of(parentId, sub1, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        assertThat(store.getNode(sub1, TENANT)).isNotNull();
        MindMapNode parent = store.getNode(parentId, TENANT);
        assertThat(parent.property("resolution")).contains("high");
    }

    // --- Revise step ---

    @Test
    void revise_unblocksGoalWhenBlockerCompleted() {
        String goalA = store.addNode(NodeInput.of("Goal A", goalSubgraphId)
                .withProperties(Map.of("description", "goal A",
                        "status", "blocked")), TENANT);
        String goalB = store.addNode(NodeInput.of("Goal B", goalSubgraphId)
                .withProperties(Map.of("description", "goal B",
                        "status", "completed")), TENANT);

        store.addEdge(EdgeInput.of(goalB, goalA, "blocks"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode a = store.getNode(goalA, TENANT);
        assertThat(a.property("status")).contains("active");
    }

    @Test
    void revise_staysBlockedWhenBlockerStillActive() {
        String goalA = store.addNode(NodeInput.of("Goal A", goalSubgraphId)
                .withProperties(Map.of("description", "goal A",
                        "status", "blocked")), TENANT);
        String goalB = store.addNode(NodeInput.of("Goal B", goalSubgraphId)
                .withProperties(Map.of("description", "goal B",
                        "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(goalB, goalA, "blocks"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode a = store.getNode(goalA, TENANT);
        assertThat(a.property("status")).contains("blocked");
    }

    @Test
    void revise_detectsAndBreaksCycle() {
        String goalA = store.addNode(NodeInput.of("A", goalSubgraphId)
                                              .withProperties(Map.of("description", "a", "status", "active")), TENANT);
        String goalB = store.addNode(NodeInput.of("B", goalSubgraphId)
                                              .withProperties(Map.of("description", "b", "status", "active")), TENANT);
        String goalC = store.addNode(NodeInput.of("C", goalSubgraphId)
                                              .withProperties(Map.of("description", "c", "status", "active")), TENANT);

        String edgeAB = store.addEdge(EdgeInput.of(goalA, goalB, "blocks"), TENANT);
        String edgeBC = store.addEdge(EdgeInput.of(goalB, goalC, "blocks"), TENANT);
        String edgeCA = store.addEdge(EdgeInput.of(goalC, goalA, "blocks"), TENANT);

        noOpPhase().run(TENANT, List.of());

        int removedCount = 0;
        if (store.getEdge(edgeAB, TENANT) == null) {removedCount++;}
        if (store.getEdge(edgeBC, TENANT) == null) {removedCount++;}
        if (store.getEdge(edgeCA, TENANT) == null) {removedCount++;}
        assertThat(removedCount).as("exactly one edge should be removed to break cycle")
                                .isEqualTo(1);
    }

    // --- Sync step ---

    @Test
    void sync_updatesLinkedGoalStatusFromProvider() {
        String goalId = store.addNode(NodeInput.of("Explore topic", goalSubgraphId)
                .withProperties(Map.of("description", "explore topic",
                        "status", "active",
                        "eidos-goal-name", "explore-topic")), TENANT);

        GoalLifecycleProvider provider = (agentId, tid) ->
                Map.of("explore-topic", "completed");

        phase((d, c, t) -> GoalDecompositionResult.EMPTY, provider)
                .run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("completed");
    }

    @Test
    void sync_clearsDecaySignalAfterSync() {
        String goalId = store.addNode(NodeInput.of("Explore topic", goalSubgraphId)
                .withProperties(Map.of("description", "explore topic",
                        "status", "active",
                        "eidos-goal-name", "explore-topic",
                        "decay-signal", "dormant")), TENANT);

        GoalLifecycleProvider provider = (agentId, tid) ->
                Map.of("explore-topic", "active");

        phase((d, c, t) -> GoalDecompositionResult.EMPTY, provider)
                .run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
        assertThat(goal.property("decay-signal")).isEmpty();
    }

    @Test
    void sync_noOpProviderDoesNothing() {
        String goalId = store.addNode(NodeInput.of("Standalone", goalSubgraphId)
                .withProperties(Map.of("description", "standalone goal",
                        "status", "active",
                        "eidos-goal-name", "standalone")), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
    }

    @Test
    void sync_ignoresUnlinkedGoals() {
        String goalId = store.addNode(NodeInput.of("No link", goalSubgraphId)
                .withProperties(Map.of("description", "no link",
                        "status", "active")), TENANT);

        GoalLifecycleProvider provider = (agentId, tid) ->
                Map.of("some-other-goal", "completed");

        phase((d, c, t) -> GoalDecompositionResult.EMPTY, provider)
                .run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
    }

    // --- Ordering ---


// --- Expand step ---

    // --- isolation between agents (audit U10) ---

    @Test
    void expand_passesOnlyTheOwnersGoalsAsContext_andOwnsTheSubGoals() {
        store.addNode(NodeInput.of("Unmask the heir", goalSubgraphId)
                .withProperties(Map.of("description", "unmask the heir", "status", "active",
                        "urgency", "0.9", "resolution", "low", "agent-id", "ava")), TENANT);
        store.addNode(NodeInput.of("ava's other goal", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ava")), TENANT);
        store.addNode(NodeInput.of("ben is the heir and must hide it", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ben")), TENANT);
        store.addNode(NodeInput.of("somebody's ownerless goal", goalSubgraphId)
                .withProperties(Map.of("status", "active")), TENANT);

        var contexts = new java.util.ArrayList<List<String>>();
        CognitiveGoalDecomposer decomposer = (desc, ctx, tid) -> {
            contexts.add(ctx.stream().map(MindMapNode::name).toList());
            return new GoalDecompositionResult(
                    List.of(new GoalDecompositionResult.SubGoal("search the study", "short", Map.of())),
                    List.of(new GoalDecompositionResult.GoalRelationship("unmask the heir", "search the study", "decomposes-into")));
        };

        phase(decomposer, (a, t) -> Map.of()).run(TENANT, List.of());

        assertThat(contexts).containsExactly(List.of("ava's other goal"));
        MindMapNode sub = store.nodesIn(goalSubgraphId, TENANT).stream()
                .filter(n -> n.name().equals("search the study")).findFirst().orElseThrow();
        assertThat(sub.properties()).containsEntry("agent-id", "ava");
        assertThat(io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(sub, "ben")).isFalse();
    }

    @Test
    void merge_doesNotMergeSubGoalsOfDifferentOwners() {
        String parent1 = store.addNode(NodeInput.of("Learn AI", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ava")), TENANT);
        String parent2 = store.addNode(NodeInput.of("Research ML", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ben")), TENANT);
        String sub1 = store.addNode(NodeInput.of("study linear algebra", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ava")), TENANT);
        String sub2 = store.addNode(NodeInput.of("study linear algebra basics", goalSubgraphId)
                .withProperties(Map.of("status", "active", "agent-id", "ben")), TENANT);
        store.addEdge(EdgeInput.of(parent1, sub1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent2, sub2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        assertThat(store.nodesIn(goalSubgraphId, TENANT)).hasSize(4);
    }

    @Test
    void aPublicGoal_isNeverExpandedOrRewritten_onlyTheHostWritesPublicContent() {
        Map<String, String> props = Map.of("description", "ship the MVP", "status", "active",
                "urgency", "0.9", "resolution", "low", "visibility", "public");
        String parentId = store.addNode(NodeInput.of("Ship MVP", goalSubgraphId).withProperties(props), TENANT);
        CognitiveGoalDecomposer decomposer = (desc, ctx, tid) -> new GoalDecompositionResult(
                List.of(new GoalDecompositionResult.SubGoal("write tests", "short", Map.of())),
                List.of(new GoalDecompositionResult.GoalRelationship("ship the MVP", "write tests", "decomposes-into")));

        phase(decomposer, (agentId, tid) -> Map.of()).run(TENANT, List.of());

        assertThat(store.getNode(parentId, TENANT).properties()).isEqualTo(props);
        assertThat(store.nodesIn(goalSubgraphId, TENANT)).hasSize(1);
    }

    @Test
    void expand_decomposesApproachingGoal() {
        String parentId = store.addNode(NodeInput.of("Ship MVP", goalSubgraphId)
                                                 .withProperties(Map.of("description", "ship the MVP",
                                                                        "status", "active", "urgency", "0.9",
                                                                        "resolution", "low")), TENANT);

        CognitiveGoalDecomposer decomposer = (desc, ctx, tid) ->
                                                     new GoalDecompositionResult(
                                                             List.of(new GoalDecompositionResult.SubGoal("write tests", "short", Map.of()),
                                                                     new GoalDecompositionResult.SubGoal("deploy to prod", "immediate", Map.of())),
                                                             List.of(new GoalDecompositionResult.GoalRelationship("ship the MVP", "write tests", "decomposes-into"),
                                                                     new GoalDecompositionResult.GoalRelationship("ship the MVP", "deploy to prod", "decomposes-into")));

        phase(decomposer, (a, t) -> Map.of()).run(TENANT, List.of());

        MindMapNode parent = store.getNode(parentId, TENANT);
        assertThat(parent.property("resolution")).contains("high");

        List<MindMapNode> allGoals = store.nodesIn(goalSubgraphId, TENANT);
        assertThat(allGoals).hasSize(3);
        assertThat(allGoals.stream().map(MindMapNode::name))
                .containsExactlyInAnyOrder("Ship MVP", "write tests", "deploy to prod");

        MindMapNode writeTests = allGoals.stream().filter(n -> n.name().equals("write tests")).findFirst().orElseThrow();
        assertThat(writeTests.property("goal-tier")).contains("TACTICAL");
        assertThat(writeTests.property("horizon")).contains("short");

        MindMapNode deployToProd = allGoals.stream().filter(n -> n.name().equals("deploy to prod")).findFirst().orElseThrow();
        assertThat(deployToProd.property("goal-tier")).contains("TACTICAL");
        assertThat(deployToProd.property("horizon")).contains("immediate");
    }

    @Test
    void expand_skipsAlreadyHighResolution() {
        store.addNode(NodeInput.of("Already detailed", goalSubgraphId)
                               .withProperties(Map.of("description", "already detailed",
                                                      "status", "active", "urgency", "0.9",
                                                      "resolution", "high")), TENANT);

        CognitiveGoalDecomposer decomposer = (desc, ctx, tid) -> {
            throw new AssertionError("Should not be called for high-resolution goals");
        };

        phase(decomposer, (a, t) -> Map.of()).run(TENANT, List.of());
    }

    @Test
    void expand_noOpDecomposerDoesNothing() {
        store.addNode(NodeInput.of("Urgent goal", goalSubgraphId)
                               .withProperties(Map.of("description", "urgent",
                                                      "status", "active", "urgency", "0.9",
                                                      "resolution", "low")), TENANT);

        noOpPhase().run(TENANT, List.of());

        List<MindMapNode> allGoals = store.nodesIn(goalSubgraphId, TENANT);
        assertThat(allGoals).hasSize(1);
    }

    @Test
    void expand_propagatesTaxonomyToSubGoals() {
        store.addNode(NodeInput.of("Master painting", goalSubgraphId)
                               .withProperties(Map.of("description", "master painting techniques",
                                                      "status", "active", "urgency", "0.9",
                                                      "resolution", "low",
                                                      "contentDomain", "mastery-and-competence",
                                                      "motivationOrigin", "intrinsic")), TENANT);

        CognitiveGoalDecomposer decomposer = (desc, ctx, tid) ->
                                                     new GoalDecompositionResult(
                                                             List.of(new GoalDecompositionResult.SubGoal("Learn color theory", "medium", Map.of())),
                                                             List.of());

        phase(decomposer, (a, t) -> Map.of()).run(TENANT, List.of());

        List<MindMapNode> allGoals = store.nodesIn(goalSubgraphId, TENANT);
        MindMapNode subGoal = allGoals.stream()
                                      .filter(n -> n.name().equals("Learn color theory"))
                                      .findFirst().orElseThrow();
        assertThat(subGoal.property("contentDomain")).contains("mastery-and-competence");
        assertThat(subGoal.property("motivationOrigin")).contains("intrinsic");
    }


// --- Merge step ---

    @Test
    void merge_combinesSharedSubGoals() {
        String parent1 = store.addNode(NodeInput.of("Learn AI", goalSubgraphId)
                                                .withProperties(Map.of("description", "learn AI", "status", "active")), TENANT);
        String parent2 = store.addNode(NodeInput.of("Research ML", goalSubgraphId)
                                                .withProperties(Map.of("description", "research ML", "status", "active")), TENANT);

        String sub1 = store.addNode(NodeInput.of("study linear algebra", goalSubgraphId)
                                             .withProperties(Map.of("description", "study linear algebra", "status", "active")), TENANT);
        String sub2 = store.addNode(NodeInput.of("study linear algebra basics", goalSubgraphId)
                                             .withProperties(Map.of("description", "study linear algebra basics", "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(parent1, sub1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent2, sub2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        List<MindMapNode> allGoals = store.nodesIn(goalSubgraphId, TENANT);
        assertThat(allGoals).hasSize(3);

        MindMapNode survivingChild = allGoals.stream()
                                             .filter(n -> n.name().contains("linear algebra"))
                                             .findFirst().orElseThrow();
        List<MindMapEdge> contributesTo = store.neighbors(survivingChild.id(), "contributes-to", TENANT);
        assertThat(contributesTo).isNotEmpty();
    }

    @Test
    void merge_doesNotMergeAcrossContentDomains() {
        String parent1 = store.addNode(NodeInput.of("Learn AI research", goalSubgraphId)
                                                .withProperties(Map.of("description", "learn AI", "status", "active")), TENANT);
        String parent2 = store.addNode(NodeInput.of("Master cooking", goalSubgraphId)
                                                .withProperties(Map.of("description", "master cooking", "status", "active")), TENANT);

        String sub1 = store.addNode(NodeInput.of("study techniques", goalSubgraphId)
                                             .withProperties(Map.of("description", "study techniques", "status", "active",
                                                                    "contentDomain", "mastery-and-competence")), TENANT);
        String sub2 = store.addNode(NodeInput.of("study techniques and recipes", goalSubgraphId)
                                             .withProperties(Map.of("description", "study techniques and recipes", "status", "active",
                                                                    "contentDomain", "health")), TENANT);

        store.addEdge(EdgeInput.of(parent1, sub1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent2, sub2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        List<MindMapNode> allGoals = store.nodesIn(goalSubgraphId, TENANT);
        long subGoalCount = allGoals.stream()
                                    .filter(n -> n.name().contains("study techniques"))
                                    .count();
        assertThat(subGoalCount).isEqualTo(2);
    }

    @Test
    void merge_doesNotMergeGoalsWithDifferentWordTokens() {
        String parent = store.addNode(NodeInput.of("Write book", goalSubgraphId)
                                               .withProperties(Map.of("description", "write book", "status", "active")), TENANT);
        String ch1 = store.addNode(NodeInput.of("Write chapter 1", goalSubgraphId)
                                            .withProperties(Map.of("description", "ch1", "status", "active")), TENANT);
        String ch2 = store.addNode(NodeInput.of("Write chapter 2", goalSubgraphId)
                                            .withProperties(Map.of("description", "ch2", "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(parent, ch1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent, ch2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        assertThat(store.getNode(ch1, TENANT)).as("Chapter 1 should survive").isNotNull();
        assertThat(store.getNode(ch2, TENANT)).as("Chapter 2 should survive").isNotNull();
    }

    @Test
    void merge_handlesGoalNamesWithRepeatedWords() {
        String parent = store.addNode(NodeInput.of("Run errands", goalSubgraphId)
                                               .withProperties(Map.of("description", "errands", "status", "active")), TENANT);
        String milk = store.addNode(NodeInput.of("Go to the shop to buy the milk", goalSubgraphId)
                                             .withProperties(Map.of("description", "milk", "status", "active")), TENANT);
        String bread = store.addNode(NodeInput.of("Go to the shop to buy the bread", goalSubgraphId)
                                              .withProperties(Map.of("description", "bread", "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(parent, milk, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent, bread, "decomposes-into"), TENANT);

        // "to" and "the" each occur twice; building the word set must not reject duplicates.
        assertThatCode(() -> noOpPhase().run(TENANT, List.of())).doesNotThrowAnyException();
        assertThat(store.getNode(parent, TENANT)).isNotNull();
    }

    @Test
    void merge_keepsGoalsThatDifferInWhatTheyAreAbout() {
        String parent = store.addNode(NodeInput.of("Run errands", goalSubgraphId)
                                               .withProperties(Map.of("description", "errands", "status", "active")), TENANT);
        String milk = store.addNode(NodeInput.of("Go to the shop to buy the milk", goalSubgraphId)
                                             .withProperties(Map.of("description", "milk", "status", "active")), TENANT);
        String bread = store.addNode(NodeInput.of("Go to the shop to buy the bread", goalSubgraphId)
                                              .withProperties(Map.of("description", "bread", "status", "active")), TENANT);
        store.addEdge(EdgeInput.of(parent, milk, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent, bread, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        // The names share every word except the one that says what the goal is for.
        assertThat(store.getNode(milk, TENANT)).isNotNull();
        assertThat(store.getNode(bread, TENANT)).isNotNull();
    }

    @Test
    void merge_blocksWhenOneDomainNullOtherSet() {
        String parent = store.addNode(NodeInput.of("Learn skills", goalSubgraphId)
                                               .withProperties(Map.of("description", "learn", "status", "active")), TENANT);
        String g1 = store.addNode(NodeInput.of("Learn Python", goalSubgraphId)
                                           .withProperties(Map.of("description", "learn python", "status", "active",
                                                                  "contentDomain", "data-science")), TENANT);
        String g2 = store.addNode(NodeInput.of("Learn Python", goalSubgraphId)
                                           .withProperties(Map.of("description", "learn python", "status", "active")), TENANT);

        store.addEdge(EdgeInput.of(parent, g1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parent, g2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        assertThat(store.getNode(g1, TENANT)).as("Domain-tagged goal should survive").isNotNull();
        assertThat(store.getNode(g2, TENANT)).as("No-domain goal should survive — null != 'data-science'").isNotNull();
    }


    // --- Progress computation ---

    @Test
    void computeProgress_twoOfThreeSubGoalsCompleted() {
        String parentId = store.addNode(NodeInput.of("Ship MVP", goalSubgraphId)
                                                 .withProperties(Map.of("status", "active")), TENANT);
        String child1 = store.addNode(NodeInput.of("Write tests", goalSubgraphId)
                                               .withProperties(Map.of("status", "completed")), TENANT);
        String child2 = store.addNode(NodeInput.of("Deploy to prod", goalSubgraphId)
                                               .withProperties(Map.of("status", "active")), TENANT);
        String child3 = store.addNode(NodeInput.of("Update docs", goalSubgraphId)
                                               .withProperties(Map.of("status", "completed")), TENANT);

        store.addEdge(EdgeInput.of(parentId, child1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parentId, child2, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parentId, child3, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode parent = store.getNode(parentId, TENANT);
        assertThat(parent.property("progress")).contains("0.67");
    }

    @Test
    void computeProgress_recursivePropagation() {
        String root = store.addNode(NodeInput.of("Root goal", goalSubgraphId)
                                             .withProperties(Map.of("status", "active")), TENANT);
        String mid = store.addNode(NodeInput.of("Mid goal", goalSubgraphId)
                                            .withProperties(Map.of("status", "active")), TENANT);
        String leaf1 = store.addNode(NodeInput.of("Write documentation", goalSubgraphId)
                                              .withProperties(Map.of("status", "completed")), TENANT);
        String leaf2 = store.addNode(NodeInput.of("Run benchmarks", goalSubgraphId)
                                              .withProperties(Map.of("status", "active")), TENANT);
        String directChild = store.addNode(NodeInput.of("Deploy service", goalSubgraphId)
                                                    .withProperties(Map.of("status", "completed")), TENANT);

        store.addEdge(EdgeInput.of(root, mid, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(root, directChild, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(mid, leaf1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(mid, leaf2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode midNode = store.getNode(mid, TENANT);
        assertThat(midNode.property("progress")).contains("0.50");

        MindMapNode rootNode = store.getNode(root, TENANT);
        assertThat(rootNode.property("progress")).contains("0.75");
    }

    @Test
    void computeProgress_leafGoalsHaveNoProgressProperty() {
        String leafId = store.addNode(NodeInput.of("Leaf goal", goalSubgraphId)
                                               .withProperties(Map.of("status", "active")), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode leaf = store.getNode(leafId, TENANT);
        assertThat(leaf.property("progress")).isEmpty();
    }

    @Test
    void computeProgress_allCompleted() {
        String parentId = store.addNode(NodeInput.of("Done goal", goalSubgraphId)
                                                 .withProperties(Map.of("status", "active")), TENANT);
        String child1 = store.addNode(NodeInput.of("Task A", goalSubgraphId)
                                               .withProperties(Map.of("status", "completed")), TENANT);
        String child2 = store.addNode(NodeInput.of("Task B", goalSubgraphId)
                                               .withProperties(Map.of("status", "completed")), TENANT);

        store.addEdge(EdgeInput.of(parentId, child1, "decomposes-into"), TENANT);
        store.addEdge(EdgeInput.of(parentId, child2, "decomposes-into"), TENANT);

        noOpPhase().run(TENANT, List.of());

        MindMapNode parent = store.getNode(parentId, TENANT);
        assertThat(parent.property("progress")).contains("1.00");
    }

    @Test
    void runningWithNoGoalSubgraph_doesNothing() {
        var emptyStore = new InMemoryMindMapStore();
        new GoalResolutionPhase(emptyStore,
                (d, c, t) -> GoalDecompositionResult.EMPTY,
                (a, t) -> Map.of()).run(TENANT, List.of());
    }
}
