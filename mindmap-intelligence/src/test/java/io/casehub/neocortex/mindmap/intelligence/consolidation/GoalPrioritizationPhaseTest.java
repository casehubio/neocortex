package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SignalCategory;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoalPrioritizationPhaseTest {

    private InMemoryMindMapStore store;
    private String goalSubgraphId;
    private static final String TENANT = "t1";

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        goalSubgraphId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
    }

    @Test
    void phaseNameAndPriority() {
        var phase = new GoalPrioritizationPhase(store);
        assertThat(phase.name()).isEqualTo("goal-prioritization");
    }

    // --- isolation between agents (audit U15) ---

    @Test
    void importance_isNormalisedWithinOneAgentsGoals() {
        java.util.function.BiFunction<String, String, String> goal = (name, agent) ->
            store.addNode(NodeInput.of(name, goalSubgraphId)
                .withProperties(Map.of("description", name, "status", "active",
                        "urgency", "0.5", "feasibility", "0.5", "agent-id", agent)), TENANT);
        // ben's goal has one supporter: the busiest of ben's goals, so importance 1.0
        String bens = goal.apply("ben main", "ben");
        store.addEdge(EdgeInput.of(goal.apply("ben helper", "ben"), bens, "contributes-to"), TENANT);
        // ava's goal has four supporters; that must not shrink ben's importance to 0.25
        String avas = goal.apply("ava main", "ava");
        for (int i = 0; i < 4; i++) {
            store.addEdge(EdgeInput.of(goal.apply("ava helper " + i, "ava"), avas, "contributes-to"), TENANT);
        }

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        assertThat(store.getNode(bens, TENANT).property("importance")).contains("1.0");
        assertThat(store.getNode(avas, TENANT).property("importance")).contains("1.0");
    }

    @Test
    void aPublicGoal_isNeverRePrioritised_evenWhenAnAgentsGoalPointsAtIt() {
        Map<String, String> props = Map.of("description", "host goal", "status", "active",
                "urgency", "0.5", "feasibility", "0.5", "visibility", "public");
        String shared = store.addNode(NodeInput.of("host goal", goalSubgraphId).withProperties(props), TENANT);
        String avas = store.addNode(NodeInput.of("ava helper", goalSubgraphId)
                .withProperties(Map.of("description", "h", "status", "active",
                        "urgency", "0.5", "feasibility", "0.5", "agent-id", "ava")), TENANT);
        store.addEdge(EdgeInput.of(avas, shared, "contributes-to"), TENANT);

        var phase = new GoalPrioritizationPhase(store);
        phase.run(TENANT, List.of());

        assertThat(store.getNode(shared, TENANT).properties()).isEqualTo(props);
        assertThat(store.getNode(avas, TENANT).property("priority")).isPresent();
    }

    @Test
    void computesPriorityFromFormula() {
        String goalId = store.addNode(NodeInput.of("Prioritized goal", goalSubgraphId)
                .withProperties(Map.of("description", "test",
                        "status", "active",
                        "urgency", "0.8",
                        "feasibility", "0.6"))
                .withPleasure(0.5).withDominance(0.7), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("priority")).isPresent();
        double priority = Double.parseDouble(goal.property("priority").get());
        assertThat(priority).isBetween(0.0, 1.0);
    }

    @Test
    void importanceFromInboundEdges() {
        String goalA = store.addNode(NodeInput.of("Important goal", goalSubgraphId)
                .withProperties(Map.of("description", "important",
                        "status", "active",
                        "urgency", "0.5", "feasibility", "0.5")), TENANT);
        String goalB = store.addNode(NodeInput.of("Helper 1", goalSubgraphId)
                .withProperties(Map.of("description", "helper1",
                        "status", "active",
                        "urgency", "0.5", "feasibility", "0.5")), TENANT);
        String goalC = store.addNode(NodeInput.of("Helper 2", goalSubgraphId)
                .withProperties(Map.of("description", "helper2",
                        "status", "active",
                        "urgency", "0.5", "feasibility", "0.5")), TENANT);

        store.addEdge(EdgeInput.of(goalB, goalA, "contributes-to"), TENANT);
        store.addEdge(EdgeInput.of(goalC, goalA, "enables"), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        double priorityA = Double.parseDouble(store.getNode(goalA, TENANT).property("priority").get());
        double priorityB = Double.parseDouble(store.getNode(goalB, TENANT).property("priority").get());
        assertThat(priorityA).isGreaterThan(priorityB);
    }

    @Test
    void neutralPadYieldsNeutralValence() {
        String goalId = store.addNode(NodeInput.of("Neutral", goalSubgraphId)
                .withProperties(Map.of("description", "neutral",
                        "status", "active",
                        "urgency", "0.5", "feasibility", "0.5")), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        double priority = Double.parseDouble(goal.property("priority").get());
        double expectedValence = 0.5;
        double expected = 0.3 * 0.5 + 0.2 * 0.5 + 0.2 * expectedValence + 0.3 * 0.0;
        assertThat(priority).isCloseTo(expected, org.assertj.core.api.Assertions.within(0.01));
    }

    @Test
    void skipsNonActiveGoals() {
        String goalId = store.addNode(NodeInput.of("Completed", goalSubgraphId)
                .withProperties(Map.of("description", "completed",
                        "status", "completed",
                        "urgency", "0.8", "feasibility", "0.9")), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("priority")).isEmpty();
    }

    @Test
    void noGoalSubgraph_doesNothing() {
        var emptyStore = new InMemoryMindMapStore();
        new GoalPrioritizationPhase(emptyStore).run(TENANT, List.of());
    }

    @Test
    void dynamicUrgency_usesTargetDateInPriorityFormula() {
        java.time.Clock clock = java.time.Clock.fixed(
                java.time.Instant.parse("2026-09-23T12:00:00Z"),
                java.time.ZoneOffset.UTC);
        // target-date 3.5 days away, medium horizon (7 days) → dynamic urgency ≈ 0.5
        String goalId = store.addNode(NodeInput.of("Dynamic goal", goalSubgraphId)
                                               .withProperties(Map.of("description", "test",
                                                                      "status", "active",
                                                                      "target-date", "2026-09-27",
                                                                      "horizon", "medium",
                                                                      "feasibility", "0.6"))
                                               .withPleasure(0.5).withDominance(0.7), TENANT);

        new GoalPrioritizationPhase(store, clock).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("priority")).isPresent();
        double priority = Double.parseDouble(goal.property("priority").get());
        // urgency ≈ 0.5, feasibility = 0.6, valence = (0.5+0.7+2)/4 = 0.8, importance = 0
        // priority = 0.3*0.5 + 0.2*0.6 + 0.2*0.8 + 0.3*0 = 0.15 + 0.12 + 0.16 = 0.43
        assertThat(priority).isCloseTo(0.43, org.assertj.core.api.Assertions.within(0.05));
    }

    @Test
    void decay_standaloneGoalWithLowConfidence_becomesDormant() {
        String goalId = store.addNode(NodeInput.of("Stale goal", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.3, java.time.Instant.parse("2026-08-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "stale", "status", "active"))
                                               .withPleasure(0.0), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("dormant");
    }

    @Test
    void decay_standaloneGoalWithVeryLowConfidenceAndNegativeAffect_becomesAbandoned() {
        String goalId = store.addNode(NodeInput.of("Abandoned goal", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.15, java.time.Instant.parse("2026-07-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "abandoned", "status", "active"))
                                               .withPleasure(-0.3), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("abandoned");
        assertThat(goal.property("abandonment-reason")).isPresent();
    }

    @Test
    void decay_linkedGoalWithLowConfidence_getsDecaySignalNotStatusChange() {
        String goalId = store.addNode(NodeInput.of("Linked stale", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.3, java.time.Instant.parse("2026-08-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "linked",
                                                                      "status", "active",
                                                                      "eidos-goal-name", "explore-topic"))
                                               .withPleasure(0.0), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
        assertThat(goal.property("decay-signal")).contains("dormant");
    }

    @Test
    void decay_linkedGoalWithVeryLowConfidence_getsAbandonSignal() {
        String goalId = store.addNode(NodeInput.of("Linked abandoned", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.15, java.time.Instant.parse("2026-07-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "linked abandoned",
                                                                      "status", "active",
                                                                      "eidos-goal-name", "stale-goal"))
                                               .withPleasure(-0.3), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
        assertThat(goal.property("decay-signal")).contains("abandon");
    }

    @Test
    void decay_activeGoalWithHealthyConfidence_unchanged() {
        String goalId = store.addNode(NodeInput.of("Healthy goal", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.8, java.time.Instant.parse("2026-09-20T00:00:00Z")))
                                               .withProperties(Map.of("description", "healthy", "status", "active"))
                                               .withPleasure(0.0), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("active");
        assertThat(goal.property("decay-signal")).isEmpty();
    }

    @Test
    void decay_nonActiveGoal_skipped() {
        String goalId = store.addNode(NodeInput.of("Completed goal", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.15, java.time.Instant.parse("2026-07-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "done", "status", "completed"))
                                               .withPleasure(-0.5), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("completed");
    }

    @Test
    void decay_activeGoalWithLowConfidenceButPositiveAffect_decaysNormally() {
        String goalId = store.addNode(NodeInput.of("Still valued", goalSubgraphId)
                                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                                       0.3, java.time.Instant.parse("2026-08-01T00:00:00Z")))
                                               .withProperties(Map.of("description", "valued", "status", "active"))
                                               .withPleasure(0.5), TENANT);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        MindMapNode goal = store.getNode(goalId, TENANT);
        assertThat(goal.property("status")).contains("dormant");
    }


    @Test
    void emits_urgency_spike_signal_when_urgency_exceeds_threshold() {
        java.time.Clock clock = java.time.Clock.fixed(
                java.time.Instant.parse("2026-09-24T20:00:00Z"),
                java.time.ZoneOffset.UTC);
        var phase = new GoalPrioritizationPhase(store, clock);

        store.addNode(NodeInput.of("Urgent task", goalSubgraphId)
                               .withProperties(Map.of("description", "test",
                                                      "status", "active",
                                                      "target-date", "2026-09-25",
                                                      "horizon", "short",
                                                      "agent-id", "agent-1",
                                                      "feasibility", "0.5")), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> signals = phase.signals();
        assertThat(signals).anyMatch(
                s -> s.category() == SignalCategory.URGENCY_SPIKE
                     && "agent-1".equals(s.principalId()));
    }

    @Test
    void emits_decay_detected_signal_when_goal_becomes_dormant() {
        var phase = new GoalPrioritizationPhase(store);

        store.addNode(NodeInput.of("Stale goal", goalSubgraphId)
                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                       0.3, java.time.Instant.parse("2026-08-01T00:00:00Z")))
                               .withProperties(Map.of("description", "stale",
                                                      "status", "active",
                                                      "agent-id", "agent-2"))
                               .withPleasure(0.0), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> signals = phase.signals();
        assertThat(signals).anyMatch(
                s -> s.category() == SignalCategory.DECAY_DETECTED
                     && "agent-2".equals(s.principalId()));
    }

    @Test
    void emits_priority_shift_signal_when_priority_changes_significantly() {
        var phase = new GoalPrioritizationPhase(store);

        String goalId = store.addNode(NodeInput.of("Shifting goal", goalSubgraphId)
                                               .withProperties(Map.of("description", "test",
                                                                      "status", "active",
                                                                      "urgency", "0.3",
                                                                      "feasibility", "0.3",
                                                                      "priority", "0.2",
                                                                      "agent-id", "agent-3")), TENANT);

        // Add importance edges to boost priority significantly
        String helper1 = store.addNode(NodeInput.of("Helper 1", goalSubgraphId)
                                                .withProperties(Map.of("description", "h1", "status", "active",
                                                                       "urgency", "0.1", "feasibility", "0.1")), TENANT);
        String helper2 = store.addNode(NodeInput.of("Helper 2", goalSubgraphId)
                                                .withProperties(Map.of("description", "h2", "status", "active",
                                                                       "urgency", "0.1", "feasibility", "0.1")), TENANT);
        store.addEdge(EdgeInput.of(helper1, goalId, "contributes-to"), TENANT);
        store.addEdge(EdgeInput.of(helper2, goalId, "enables"), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> signals = phase.signals();
        assertThat(signals).anyMatch(
                s -> s.category() == SignalCategory.PRIORITY_SHIFT
                     && "agent-3".equals(s.principalId()));
    }

    @Test
    void signals_drained_after_read() {
        var phase = new GoalPrioritizationPhase(store);

        store.addNode(NodeInput.of("Stale goal", goalSubgraphId)
                               .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(
                                       0.3, java.time.Instant.parse("2026-08-01T00:00:00Z")))
                               .withProperties(Map.of("description", "stale",
                                                      "status", "active"))
                               .withPleasure(0.0), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> first = phase.signals();
        assertThat(first).isNotEmpty();

        List<AttentionSignal> second = phase.signals();
        assertThat(second).isEmpty();
    }

    @Test
    void urgency_spike_is_signalled_once_while_it_persists_and_again_after_it_clears() {
        var phase = new GoalPrioritizationPhase(store);
        String id = store.addNode(NodeInput.of("Urgent task", goalSubgraphId)
                                           .withProperties(Map.of("description", "test",
                                                                  "status", "active",
                                                                  "urgency", "0.95",
                                                                  "agent-id", "agent-1",
                                                                  "feasibility", "0.5")), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());
        assertThat(phase.signals()).filteredOn(s -> s.category() == SignalCategory.URGENCY_SPIKE).hasSize(1);

        // Still urgent on the next consolidation pass: nothing new happened, so no new signal.
        phase.beginTick();
        phase.run(TENANT, List.of());
        assertThat(phase.signals()).filteredOn(s -> s.category() == SignalCategory.URGENCY_SPIKE).isEmpty();

        // Urgency drops, then rises again: that is a new spike.
        store.updateNode(id, io.casehub.neocortex.mindmap.NodeUpdate.empty()
                .withPropertiesToSet(Map.of("urgency", "0.1")), TENANT);
        phase.beginTick();
        phase.run(TENANT, List.of());
        phase.signals();
        store.updateNode(id, io.casehub.neocortex.mindmap.NodeUpdate.empty()
                .withPropertiesToSet(Map.of("urgency", "0.95")), TENANT);
        phase.beginTick();
        phase.run(TENANT, List.of());
        assertThat(phase.signals()).filteredOn(s -> s.category() == SignalCategory.URGENCY_SPIKE).hasSize(1);
    }

    @Test
    void no_signal_when_urgency_below_threshold() {
        var phase = new GoalPrioritizationPhase(store);

        store.addNode(NodeInput.of("Low urgency", goalSubgraphId)
                               .withProperties(Map.of("description", "test",
                                                      "status", "active",
                                                      "urgency", "0.3",
                                                      "feasibility", "0.5")), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> signals = phase.signals();
        assertThat(signals.stream().filter(
                s -> s.category() == SignalCategory.URGENCY_SPIKE)).isEmpty();
    }

    @Test
    void null_principalId_when_no_agent_id_property() {
        java.time.Clock clock = java.time.Clock.fixed(
                java.time.Instant.parse("2026-09-24T20:00:00Z"),
                java.time.ZoneOffset.UTC);
        var phase = new GoalPrioritizationPhase(store, clock);

        store.addNode(NodeInput.of("Unowned urgent", goalSubgraphId)
                               .withProperties(Map.of("description", "test",
                                                      "status", "active",
                                                      "target-date", "2026-09-25",
                                                      "horizon", "short",
                                                      "feasibility", "0.5")), TENANT);

        phase.beginTick();
        phase.run(TENANT, List.of());

        List<AttentionSignal> signals = phase.signals();
        assertThat(signals).anyMatch(
                s -> s.category() == SignalCategory.URGENCY_SPIKE
                     && s.principalId() == null);
    }

}
