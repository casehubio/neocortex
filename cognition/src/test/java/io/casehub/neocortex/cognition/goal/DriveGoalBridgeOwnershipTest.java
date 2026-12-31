package io.casehub.neocortex.cognition.goal;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.psyche.Psyche;
import io.casehub.neocortex.knowledge.ExpandedTerm;
import io.casehub.neocortex.knowledge.TermNormalizer;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What the drive-goal bridge writes to the goal subgraph, and whose node it writes to.
 *
 * <p>It writes the goals on an agent's registered list and nothing else: a proposal the proposal
 * orchestrator formed and nobody registered is not written. And a goal node belongs to the agent whose
 * {@code agent-id} it carries: two agents who register a goal of the same name each get their own node, and
 * one agent abandoning its goal leaves the other's node alone.
 */
class DriveGoalBridgeOwnershipTest {

    private static final String T = "tenant1";
    private static final String A1 = "agent1";
    private static final String A2 = "agent2";
    private static final TermNormalizer PASSTHROUGH = (term, domain) -> ExpandedTerm.passthrough(term);

    private InMemoryMindMapStore store;
    private DriveOrchestrator drives;
    private DriveGoalMapper mapper;
    private GoalProposalOrchestrator orchestrator;
    private DriveGoalBridgeParticipant bridge;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        drives = mock(DriveOrchestrator.class);
        mapper = mock(DriveGoalMapper.class);
        orchestrator = new GoalProposalOrchestrator(drives, List.of(mapper), Optional.empty(),
                                                    GoalProposalConfig.defaults(), Clock.systemUTC());
        bridge = new DriveGoalBridgeParticipant(orchestrator, store, PASSTHROUGH,
                                                CognitionConfig.none().with("goals", true));
    }

    private static DriveGoalProposal spanish(DriveAxis axis) {
        return new DriveGoalProposal(axis, "Learn Spanish", "Study the Spanish language", "a reason", 0.8);
    }

    private static CognitionTickContext context(String agentId) {
        return new CognitionTickContext(agentId, T, null, (a, t) -> Set.of());
    }

    private static List<MindMapNode> goalNodes(MindMapStore store, String tenantId) {
        return store.listSubgraphs(tenantId).stream()
                    .filter(sg -> SubgraphTypes.GOAL.equals(sg.type()))
                    .flatMap(sg -> store.nodesIn(sg.id(), tenantId).stream())
                    .toList();
    }

    private List<MindMapNode> goalNodes() {return goalNodes(store, T);}

    private MindMapNode nodeOf(String agentId) {
        return goalNodes().stream().filter(n -> agentId.equals(n.properties().get("agent-id")))
                          .reduce((a, b) -> {throw new AssertionError("two goal nodes of " + agentId);})
                          .orElseThrow(() -> new AssertionError("no goal node of " + agentId + " in " + goalNodes()));
    }

    // ---- what the bridge writes ----

    @Test
    void aProposalTheOrchestratorFormedAndNobodyRegisteredProducesNoGoalNode() {
        var intensity = new DriveIntensity(DriveAxis.CURIOSITY, 0.8, "test");
        when(drives.currentDrives(A1, T)).thenReturn(Optional.of(
                new DriveProfile(A1, T, Map.of(DriveAxis.CURIOSITY, intensity), 0.8, DriveAxis.CURIOSITY, Instant.now())));
        when(mapper.evaluate(any(), any(), any())).thenReturn(spanish(DriveAxis.CURIOSITY));
        var tick = orchestrator.tick(A1, T, AgentDescriptor.builder().agentId(A1).name("A").slot("s").tenancyId(T)
                                                           .goals(List.of()).build());
        assertThat(tick).as("the orchestrator formed a proposal").isInstanceOf(GoalProposalTick.Changes.class);
        assertThat(orchestrator.currentProposals(A1, T).orElseThrow())
                .as("and holds it").extracting(DriveGoalProposal::goalName).containsExactly("Learn Spanish");
        assertThat(orchestrator.registeredGoals(A1, T)).as("nobody registered it").isEmpty();

        bridge.tick(context(A1));

        assertThat(goalNodes()).as("goal nodes written for a proposal nobody registered").isEmpty();
    }

    @Test
    void aRegisteredProposalProducesOneGoalNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        bridge.tick(context(A1));
        assertThat(goalNodes()).singleElement().satisfies(n -> {
            assertThat(n.name()).isEqualTo("Learn Spanish");
            assertThat(n.properties()).containsEntry("agent-id", A1);
        });
    }

    /** {@code takeUpGoal}, which the pipeline calls for a goal a coping episode creates, appends it. */
    @Test
    void aGoalAppendedToTheRegisteredListProducesOneGoalNode() {
        orchestrator.appendGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        assertThat(goalNodes()).hasSize(1);
    }

    @Test
    void aGoalAParticipantRegisteredUnderItsOwnNameProducesNoGoalNode() {
        orchestrator.registerParticipantGoals("some-participant", A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        assertThat(goalNodes()).isEmpty();
    }

    // ---- giving up, putting off, taking up again ----

    @Test
    void aGoalGivenUpLeavesTheListAndItsNodeKeepsTheAgentsOwnReason() {
        var orchestrator = overTheStore();
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        orchestrator.registerGoals(A2, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));

        orchestrator.requestAbandonment(A1, T, " learn spanish", "it was never going to work");
        bridge.tick(context(A1));
        bridge.tick(context(A2));

        assertThat(orchestrator.registeredGoals(A1, T)).isEmpty();
        assertThat(orchestrator.heldGoals(A1, T)).isEmpty();
        assertThat(nodeOf(A1).properties()).containsEntry("status", "abandoned")
                                           .containsEntry("abandonment-reason", "it was never going to work");
        assertThat(orchestrator.heldGoals(A2, T)).as("the other agent's goal").hasSize(1);
        assertThat(nodeOf(A2).properties()).containsEntry("status", "active");
    }

    @Test
    void aGoalPutOffIsStillHeldUntilItIsTakenUpAgain() {
        var orchestrator = overTheStore();
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));

        orchestrator.requestDemotion(A1, T, "Learn Spanish", io.casehub.eidos.api.GoalPriority.SECONDARY, "not today");
        assertThat(orchestrator.heldGoals(A1, T)).singleElement().satisfies(g -> assertThat(g.putOff()).isTrue());
        assertThat(orchestrator.registeredGoals(A1, T)).singleElement()
                .satisfies(g -> assertThat(g.driveIntensity()).as("no number is changed").isEqualTo(0.8));
        assertThat(nodeOf(A1).properties()).containsEntry("put-off", "true").containsEntry("status", "active");

        orchestrator.takeUpGoal(A1, T, spanish(DriveAxis.CURIOSITY));
        assertThat(orchestrator.heldGoals(A1, T)).singleElement().satisfies(g -> assertThat(g.putOff()).isFalse());
        assertThat(nodeOf(A1).properties()).containsEntry("put-off", "false");
    }

    @Test
    void aGoalGivenUpAndTakenUpAgainIsActive() {
        var orchestrator = overTheStore();
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        orchestrator.requestAbandonment(A1, T, "Learn Spanish", "no");
        bridge.tick(context(A1));
        orchestrator.takeUpGoal(A1, T, spanish(DriveAxis.CURIOSITY));
        bridge.tick(context(A1));
        assertThat(nodeOf(A1).properties()).containsEntry("status", "active");
    }

    private GoalProposalOrchestrator overTheStore() {
        orchestrator = new GoalProposalOrchestrator(drives, List.of(mapper), null, null, Optional.empty(), null, null, null,
                GoalProposalConfig.defaults(), io.casehub.neocortex.cognition.goal.GoalEscalationConfig.defaults(),
                Clock.systemUTC(), null, null, null, store);
        bridge = new DriveGoalBridgeParticipant(orchestrator, store, PASSTHROUGH, CognitionConfig.none().with("goals", true));
        return orchestrator;
    }

    // ---- whose node ----

    @Test
    void twoAgentsWhoRegisterAGoalOfTheSameNameEachGetTheirOwnNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        orchestrator.registerGoals(A2, T, List.of(spanish(DriveAxis.COMPETENCE)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));

        assertThat(goalNodes()).as("goal nodes").hasSize(2);
        assertThat(nodeOf(A1).properties()).containsEntry("origin-drive", "CURIOSITY");
        assertThat(nodeOf(A2).properties()).containsEntry("origin-drive", "COMPETENCE");
    }

    @Test
    void anotherAgentsProposalDoesNotRewriteAnAgentsGoalNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        var before = nodeOf(A1).properties();

        orchestrator.registerGoals(A2, T, List.of(new DriveGoalProposal(
                DriveAxis.COMPETENCE, "Learn Spanish", "Study the Spanish language", "another agent's reason", 0.6)));
        bridge.tick(context(A2));

        assertThat(nodeOf(A1).properties()).as("agent1's node after agent2's tick").isEqualTo(before);
    }

    @Test
    void aNearlyEqualGoalNameOfAnotherAgentIsNotAMatchEither() {
        orchestrator.registerGoals(A1, T, List.of(new DriveGoalProposal(
                DriveAxis.CURIOSITY, "Improve coding skills", "Get better at coding", "a reason", 0.8)));
        orchestrator.registerGoals(A2, T, List.of(new DriveGoalProposal(
                DriveAxis.CURIOSITY, "Improve coding skill", "Get better at coding", "a reason", 0.8)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));
        assertThat(goalNodes()).extracting(n -> n.properties().get("agent-id")).containsExactlyInAnyOrder(A1, A2);
    }

    @Test
    void oneAgentAbandoningItsGoalDoesNotMarkTheOthersNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        orchestrator.registerGoals(A2, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));

        orchestrator.registerGoals(A2, T, List.of());
        bridge.tick(context(A2));
        bridge.tick(context(A1));

        assertThat(nodeOf(A1).properties()).as("agent1 still holds its goal").containsEntry("status", "active")
                                           .doesNotContainKey("abandonment-reason");
        assertThat(nodeOf(A2).properties()).as("agent2 abandoned its own").containsEntry("status", "dormant");
    }

    @Test
    void anAgentStillMatchesItsOwnNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        // A second bridge (as after a restart with no save point) finds the agent's own node again.
        new DriveGoalBridgeParticipant(orchestrator, store, PASSTHROUGH, CognitionConfig.none().with("goals", true))
                .tick(context(A1));
        assertThat(goalNodes()).as("the agent's own node is matched, not duplicated").hasSize(1);
    }

    /** A node with no owner is nobody's: the bridge does not adopt, enrich or later mark it dormant. */
    @Test
    void aGoalNodeWithNoOwnerIsNotAMatch_theAgentGetsItsOwnNode() {
        String sg = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput("goals", SubgraphTypes.GOAL, null), T);
        String ownerless = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Learn Spanish", sg)
                .withProperties(Map.of("status", "active")), T);
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));

        assertThat(goalNodes()).hasSize(2);
        assertThat(nodeOf(A1).id()).isNotEqualTo(ownerless);
        assertThat(store.getNode(ownerless, T).properties()).as("the ownerless node is left alone")
                .isEqualTo(Map.of("status", "active"));

        orchestrator.registerGoals(A1, T, List.of());
        bridge.tick(context(A1));
        assertThat(store.getNode(ownerless, T).properties()).containsEntry("status", "active");
    }

    /**
     * A goal the host marked public is read by every agent and written by none. A proposal of the same name
     * is that goal (no duplicate node), but the agent does not enrich it, and abandoning it changes only the
     * agent's own bridge state: the node stays as the host wrote it and the other agent still holds it.
     */
    @Test
    void aPublicGoalIsMatchedForReference_andNeverWrittenByAnAgent() {
        String sg = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput("goals", SubgraphTypes.GOAL, null), T);
        var asHostWroteIt = Map.of("status", "active", "visibility", "public");
        String shared = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Learn Spanish", sg)
                .withProperties(asHostWroteIt), T);
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        orchestrator.registerGoals(A2, T, List.of(spanish(DriveAxis.COMPETENCE)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));

        assertThat(goalNodes()).as("no duplicate: both agents refer to the public node").singleElement()
                .satisfies(n -> assertThat(n.id()).isEqualTo(shared));
        assertThat(store.getNode(shared, T).properties()).as("not enriched by either agent").isEqualTo(asHostWroteIt);
        assertThat(bridge.snapshot(A1, T).nameToNodeId()).containsExactly(Map.entry("Learn Spanish", shared));
        assertThat(bridge.snapshot(A2, T).nameToNodeId()).containsExactly(Map.entry("Learn Spanish", shared));

        orchestrator.registerGoals(A2, T, List.of());
        bridge.tick(context(A2));
        bridge.tick(context(A1));

        assertThat(store.getNode(shared, T).properties()).as("unchanged after one agent abandoned it").isEqualTo(asHostWroteIt);
        assertThat(bridge.snapshot(A2, T).nameToNodeId()).as("the abandonment is in the abandoning agent's own state").isEmpty();
        assertThat(bridge.snapshot(A1, T).nameToNodeId()).as("the other agent still holds the goal")
                .containsExactly(Map.entry("Learn Spanish", shared));
    }

    // ---- save point ----

    @Test
    void theBridgesStateRoundTripsAndStillPointsAtTheAgentsOwnNode() {
        orchestrator.registerGoals(A1, T, List.of(spanish(DriveAxis.CURIOSITY)));
        orchestrator.registerGoals(A2, T, List.of(spanish(DriveAxis.CURIOSITY)));
        bridge.tick(context(A1));
        bridge.tick(context(A2));
        var saved = bridge.snapshot(A2, T);
        assertThat(saved).isNotNull();
        assertThat(saved.nameToNodeId()).containsExactly(Map.entry("Learn Spanish", nodeOf(A2).id()));

        var restarted = new DriveGoalBridgeParticipant(orchestrator, store, PASSTHROUGH,
                                                       CognitionConfig.none().with("goals", true));
        restarted.restore(A2, T, saved);
        assertThat(restarted.snapshot(A2, T)).isEqualTo(saved);

        orchestrator.registerGoals(A2, T, List.of());
        restarted.tick(context(A2));
        assertThat(nodeOf(A2).properties()).containsEntry("status", "dormant");
        assertThat(nodeOf(A1).properties()).containsEntry("status", "active");
    }

    /** Through the core's save point, on both assembly paths: the bridge is configured on the core the path built. */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void theBridgesStateIsInTheCoresSavePoint(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all());
        h.core.configureDriveGoalBridge(h.mindMap, PASSTHROUGH);
        h.core.goals().registerGoals(FlowHost.AVA, FlowHost.TENANT, List.of(spanish(DriveAxis.CURIOSITY)));
        h.core.goals().registerGoals(FlowHost.BEN, FlowHost.TENANT, List.of(spanish(DriveAxis.CURIOSITY)));
        h.step(FlowHost.AVA, Duration.ofMinutes(5), null, null, null);
        h.step(FlowHost.BEN, Duration.ofMinutes(5), null, null, null);

        var mine = goalNodes(h.mindMap, FlowHost.TENANT).stream()
                .filter(n -> "Learn Spanish".equals(n.name())).toList();
        assertThat(mine).as("one node each").extracting(n -> n.properties().get("agent-id"))
                        .containsExactlyInAnyOrder(FlowHost.AVA, FlowHost.BEN);
        String bens = mine.stream().filter(n -> FlowHost.BEN.equals(n.properties().get("agent-id")))
                          .findFirst().orElseThrow().id();

        var saved = h.core.snapshot(FlowHost.BEN, FlowHost.TENANT);
        assertThat(saved.goalBridge()).as("bridge state in the save point").isNotNull();
        assertThat(saved.goalBridge().nameToNodeId()).containsExactly(Map.entry("Learn Spanish", bens));

        var world = Psyche.of(h.core, FlowHost.TENANT).with("cbr", h.cbr).agents(FlowHost.AVA, FlowHost.BEN)
                          .clock(h.clock);
        var point = world.capture();
        world.restore(point);
        assertThat(h.core.snapshot(FlowHost.BEN, FlowHost.TENANT).goalBridge()).isEqualTo(saved.goalBridge());
    }
}
