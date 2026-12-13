package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.mindmap.*;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.memory.experience.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class ActionAppraisalObserverTest {

    private RecordingActionAppraisal appraisal;
    private InMemoryMindMapStore store;
    private ActionAppraisalObserver observer;
    private String goalSubgraphId;

    private static final String TENANT = "t1";

    @BeforeEach
    void setUp() {
        appraisal = new RecordingActionAppraisal();
        store = new InMemoryMindMapStore();
        goalSubgraphId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        observer = new ActionAppraisalObserver(store, appraisal, null);
    }

    @Test
    void outcomeEvent_selfAppraisal_buildsContextCorrectly() {
        store.addNode(NodeInput.of("planning", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.8",
                        "capability", "planning", "agent-id", "agent-a")), TENANT);

        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "completed planning", 0.9,
                Map.of(), "success", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        var ctx = appraisal.contexts.get(0);
        assertThat(ctx.isSelfAction()).isTrue();
        assertThat(ctx.outcome()).isEqualTo(ActionOutcome.SUCCESS);
        assertThat(ctx.goalRelevance()).isGreaterThan(0.0);
    }

    @Test
    void nonOutcomeEvent_ignored() {
        var action = new Action("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "started task", null, Map.of(), "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(action, "mem-1"));

        assertThat(appraisal.contexts).isEmpty();
    }

    @Test
    void targetAgent_triggersOtherAppraisal() {
        store.addNode(NodeInput.of("research", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.6",
                        "capability", "research", "agent-id", "agent-a")), TENANT);

        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "agent-b helped with research", 0.8,
                Map.of(ExperienceAttributeKeys.TARGET_AGENT, "agent-b"),
                "success", "research");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(2);
        var selfCtx = appraisal.contexts.stream()
                .filter(ActionContext::isSelfAction).findFirst().orElseThrow();
        var otherCtx = appraisal.contexts.stream()
                .filter(c -> !c.isSelfAction()).findFirst().orElseThrow();
        assertThat(selfCtx.actingAgentId()).isEqualTo("agent-a");
        assertThat(otherCtx.actingAgentId()).isEqualTo("agent-b");
        assertThat(otherCtx.apprasingAgentId()).isEqualTo("agent-a");
    }

    @Test
    void selfReferentialTargetAgent_onlySelfAppraisal() {
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "self action", 0.8,
                Map.of(ExperienceAttributeKeys.TARGET_AGENT, "agent-a"),
                "done", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        assertThat(appraisal.contexts.get(0).isSelfAction()).isTrue();
    }

    @Test
    void outcomeStatusMetadata_mapsToActionOutcome() {
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "did thing", 0.5,
                Map.of(ExperienceAttributeKeys.OUTCOME_STATUS, "failure"),
                "partial", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        assertThat(appraisal.contexts.get(0).outcome()).isEqualTo(ActionOutcome.FAILURE);
    }

    @Test
    void confidenceFallback_highConfidence_mapsToSuccess() {
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "did thing", 0.9, Map.of(), "done", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts.get(0).outcome()).isEqualTo(ActionOutcome.SUCCESS);
    }

    @Test
    void confidenceFallback_lowConfidence_mapsToFailure() {
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "did thing", 0.2, Map.of(), "done", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts.get(0).outcome()).isEqualTo(ActionOutcome.FAILURE);
    }

    @Test
    void noGoalMatch_zeroRelevance() {
        store.addNode(NodeInput.of("research", goalSubgraphId)
                .withProperties(Map.of("status", "active", "capability", "research")), TENANT);

        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "unrelated action", 0.9, Map.of(), "done", "swimming");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        assertThat(appraisal.contexts.get(0).goalRelevance()).isEqualTo(0.0);
    }

    @Test
    void nullStore_gracefulDegradation() {
        var obs = new ActionAppraisalObserver((MindMapStore) null, appraisal, null);
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "desc", 0.9, Map.of(), "done", "planning");

        obs.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).isEmpty();
    }

    @Test
    void nullAppraisal_gracefulDegradation() {
        var obs = new ActionAppraisalObserver(store, null, null);
        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "desc", 0.9, Map.of(), "done", "planning");

        obs.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));
        // no exception thrown — verified by reaching this line
    }

    @Test
    void failureOutcome_negativeGoalRelevance() {
        store.addNode(NodeInput.of("planning", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.7",
                        "capability", "planning", "agent-id", "agent-a")), TENANT);

        var outcome = new Outcome("agent-a", TENANT, "case-1", "turn-1",
                Instant.now(), "planning failed", 0.1,
                Map.of(ExperienceAttributeKeys.OUTCOME_STATUS, "failure"),
                "failed", "planning");

        observer.onExperienceRecorded(new ExperienceRecorded(outcome, "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        assertThat(appraisal.contexts.get(0).goalRelevance()).isLessThan(0.0);
    }

    // ------------------------------------------------------------------ the emotions an appraisal returns

    private record Delivery(ActionContext context, List<CognitiveEmotion> emotions) {}

    private static CognitiveEmotion emotion(io.casehub.neocortex.cognitive.EmotionType type, double intensity, String subject) {
        return new CognitiveEmotion(type, intensity, subject, Instant.parse("2026-03-02T09:00:00Z"),
                io.casehub.neocortex.cognitive.EmotionSource.INTRINSIC,
                io.casehub.neocortex.cognitive.AlmaPadTable.project(type, intensity));
    }

    private static Outcome outcomeOf(String agent, Map<String, String> metadata) {
        return new Outcome(agent, TENANT, "case-1", "turn-1", Instant.now(), "finished the research", 0.9,
                metadata, "success", "research");
    }

    @Test
    void theEmotionsAnAppraisalReturnsReachTheSinkOnceForTheAgentWhoAppraised() {
        var pride = emotion(io.casehub.neocortex.cognitive.EmotionType.PRIDE, 0.6, "agent-a");
        var deliveries = new ArrayList<Delivery>();
        var obs = new ActionAppraisalObserver(store, ctx -> List.of(pride), null,
                (ctx, emotions) -> deliveries.add(new Delivery(ctx, emotions)));

        obs.onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", Map.of()), "mem-1"));

        assertThat(deliveries).as("one appraisal, one delivery").hasSize(1);
        assertThat(deliveries.get(0).context().apprasingAgentId()).isEqualTo("agent-a");
        assertThat(deliveries.get(0).context().isSelfAction()).isTrue();
        assertThat(deliveries.get(0).emotions()).containsExactly(pride);
    }

    /**
     * The second context is the recording agent's appraisal of the target agent's action
     * ({@code actingAgentId} = the target, {@code apprasingAgentId} = the agent whose outcome it is), so its
     * emotions belong to the recording agent too.
     */
    @Test
    void theEmotionsOfTheAppraisalOfAnotherAgentsActionReachTheSinkForTheAgentWhoAppraised() {
        var pride = emotion(io.casehub.neocortex.cognitive.EmotionType.PRIDE, 0.6, "agent-a");
        var admiration = emotion(io.casehub.neocortex.cognitive.EmotionType.ADMIRATION, 0.4, "agent-b");
        var deliveries = new ArrayList<Delivery>();
        var obs = new ActionAppraisalObserver(store, ctx -> List.of(ctx.isSelfAction() ? pride : admiration), null,
                (ctx, emotions) -> deliveries.add(new Delivery(ctx, emotions)));

        obs.onExperienceRecorded(new ExperienceRecorded(
                outcomeOf("agent-a", Map.of(ExperienceAttributeKeys.TARGET_AGENT, "agent-b")), "mem-1"));

        assertThat(deliveries).as("two appraisals, one delivery each").hasSize(2);
        assertThat(deliveries).allSatisfy(d -> assertThat(d.context().apprasingAgentId()).isEqualTo("agent-a"));
        assertThat(deliveries.get(0).emotions()).containsExactly(pride);
        assertThat(deliveries.get(1).context().actingAgentId()).isEqualTo("agent-b");
        assertThat(deliveries.get(1).emotions()).containsExactly(admiration);
    }

    @Test
    void anAppraisalThatReturnsNothingGivesTheSinkNothing() {
        var deliveries = new ArrayList<Delivery>();
        ActionEmotionSink sink = (ctx, emotions) -> deliveries.add(new Delivery(ctx, emotions));
        var target = Map.of(ExperienceAttributeKeys.TARGET_AGENT, "agent-b");

        new ActionAppraisalObserver(store, new NoOpActionAppraisal(), null, sink)
                .onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", target), "mem-1"));
        new ActionAppraisalObserver(store, ctx -> null, null, sink)
                .onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", target), "mem-2"));

        assertThat(deliveries).as("the default no-op appraisal, and one that returns null").isEmpty();
    }

    // ------------------------------------------------------------------ goal relevance is the acting agent's

    @Test
    void aGoalWithNoOwnerGivesNoGoalRelevance_aPublicGoalDoes() {
        String ownerless = store.addNode(NodeInput.of("research", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.7", "capability", "research")), TENANT);

        observer.onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", Map.of()), "mem-1"));
        assertThat(appraisal.contexts.getLast().goalRelevance()).isZero();

        store.updateNode(ownerless, io.casehub.neocortex.mindmap.NodeUpdate.empty()
                .withPropertiesToSet(Map.of("visibility", "public")), TENANT);
        observer.onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", Map.of()), "mem-2"));
        assertThat(appraisal.contexts.getLast().goalRelevance()).isGreaterThan(0.0);
    }

    @Test
    void anotherAgentsGoalGivesAnOutcomeNoGoalRelevance() {
        store.addNode(NodeInput.of("research", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.9", "capability", "research",
                        "agent-id", "agent-b")), TENANT);

        observer.onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", Map.of()), "mem-1"));

        assertThat(appraisal.contexts).hasSize(1);
        assertThat(appraisal.contexts.get(0).goalRelevance())
                .as("agent-a holds no goal about research; the only such goal is agent-b's").isEqualTo(0.0);
    }

    @Test
    void theActingAgentsOwnGoalGivesItsOutcomeGoalRelevanceWhateverOtherAgentsHold() {
        store.addNode(NodeInput.of("research", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.9", "capability", "research",
                        "agent-id", "agent-b")), TENANT);
        store.addNode(NodeInput.of("research for the review", goalSubgraphId)
                .withProperties(Map.of("status", "active", "priority", "0.4", "capability", "research",
                        "agent-id", "agent-a")), TENANT);

        observer.onExperienceRecorded(new ExperienceRecorded(outcomeOf("agent-a", Map.of()), "mem-1"));

        assertThat(appraisal.contexts.get(0).goalRelevance())
                .as("agent-a's own goal (priority 0.4), not agent-b's (0.9)").isEqualTo(0.4);
    }

    static class RecordingActionAppraisal implements ActionAppraisal {
        final List<ActionContext> contexts = new ArrayList<>();

        @Override
        public List<CognitiveEmotion> appraise(ActionContext context) {
            contexts.add(context);
            return List.of();
        }
    }
}
