package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.goal.CognitiveGoalConfig;
import io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.GoalAppraisal;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A7: the goal-emotion mood bridge holds a standing bias while the appraised goals stand, and takes the same
 * centre as the appraisal bridges (members of one appraisal's ramp split pooled, EmotionCentre).
 */
class GoalEmotionMoodBridgeTest {

    private static final String TENANT = "t1";
    private static final String AGENT = "agent-1";
    private static final Instant T0 = Instant.parse("2026-09-24T10:00:00Z");

    private final InMemoryMindMapStore store = new InMemoryMindMapStore();
    private final String goals = store.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
    private final MutableClock clock = new MutableClock(T0);
    private final MoodOrchestrator mood = new MoodOrchestrator(MoodConfig.defaults(), clock);

    private static CognitiveEmotion emotion(EmotionType type, double intensity, double p, double a, double d) {
        return new CognitiveEmotion(type, intensity, "goal", T0, EmotionSource.INTRINSIC, new PadProjection(p, a, d));
    }

    private GoalEmotionMoodBridge bridge(GoalAppraisal appraisal) {
        CurrentPrincipal principal = new CurrentPrincipal() {
            @Override public String actorId() {return AGENT;}
            @Override public Set<String> groups() {return Set.of();}
            @Override public String tenancyId() {return TENANT;}
            @Override public boolean isCrossTenantAdmin() {return true;}
        };
        var goalOrchestrator = new CognitiveGoalOrchestrator(store, appraisal, new InMemoryMemoryStore(principal),
                CognitiveGoalConfig.defaults(), (a, t) -> PadProjection.NEUTRAL, clock);
        var bridge = new GoalEmotionMoodBridge(goalOrchestrator, mood);
        this.goalOrchestrator = goalOrchestrator;
        return bridge;
    }

    private CognitiveGoalOrchestrator goalOrchestrator;

    private void goal(String name) {
        store.addNode(NodeInput.of(name, goals).withProperties(Map.of("status", "active", "priority", "0.7", "agent-id", AGENT)), TENANT);
    }

    private void tick(GoalEmotionMoodBridge bridge) {
        var ctx = new CognitionTickContext(AGENT, TENANT, null, (a, t) -> Set.of());
        goalOrchestrator.tick(ctx);
        bridge.tick(ctx);
    }

    private List<Double> bias() {
        var snapshot = mood.snapshot(AGENT, TENANT);
        return snapshot == null ? null : snapshot.standingBiases().get("goal-emotions");
    }

    @Test
    void theBiasStandsWhileTheGoalIsOnItsSurfacingCooldown() {
        goal("finish the bridge");
        var bridge = bridge((g, c) -> List.of(emotion(EmotionType.FEAR, 0.6, -0.4, 0.4, -0.3)));
        tick(bridge);
        assertThat(bias()).as("bias after the goal was appraised").isNotNull();
        var first = bias();

        clock.advance(java.time.Duration.ofMinutes(5));   // inside the one-hour surfacing cooldown
        tick(bridge);
        assertThat(bias()).as("bias on a cooldown tick, the goal still standing").isEqualTo(first);
    }

    @Test
    void theBiasEndsWhenNoGoalStands() {
        goal("finish the bridge");
        var bridge = bridge((g, c) -> List.of(emotion(EmotionType.FEAR, 0.6, -0.4, 0.4, -0.3)));
        tick(bridge);
        store.nodesIn(goals, TENANT).forEach(n -> store.updateNode(n.id(),
                io.casehub.neocortex.mindmap.NodeUpdate.empty().withPropertiesToSet(Map.of("status", "achieved")), TENANT));
        clock.advance(java.time.Duration.ofMinutes(5));
        tick(bridge);
        assertThat(bias()).isNull();
    }

    @Test
    void aRampSplitWithinOneGoalsAppraisalIsPooledAsTheAppraisalBridgesPoolIt() {
        goal("finish the bridge");
        var split = List.of(emotion(EmotionType.FEAR, 0.5, -0.32, 0.30, -0.30),
                            emotion(EmotionType.DISTRESS, 0.5, -0.20, 0.10, -0.10));
        var bridge = bridge((g, c) -> split);
        tick(bridge);
        double[] expected = EmotionCentre.signal(split);
        assertThat(bias().get(0)).isCloseTo(expected[0], within(1e-12));
        assertThat(bias().get(1)).isCloseTo(expected[1], within(1e-12));
        assertThat(bias().get(2)).isCloseTo(expected[2], within(1e-12));
    }

    @Test
    void separateGoalsAreNotPooledTogether() {
        goal("finish the bridge");
        goal("win the race");
        var bridge = bridge((g, c) -> List.of(emotion(EmotionType.FEAR, 0.5, -0.30, 0.20, -0.20)));
        tick(bridge);
        assertThat(bias().get(0)).isCloseTo(-0.30, within(1e-12));
    }

    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) {this.now = now;}
        void advance(java.time.Duration d) {now = now.plus(d);}
        @Override public ZoneOffset getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(java.time.ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }
}
