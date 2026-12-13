package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.mood.MoodSignal;

import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 16: implementation intention overrides through the full consolidation → tick → prompt cycle.
 *
 * Tests the three longitudinal scenarios from #1260 §6.2:
 * 1. Intention override trajectory — established habit + active goal → override framing
 * 2. Goal completion removes override — completed goal → normal habit framing returns
 * 3. Intention with arousal — high arousal suppresses both habit and intention
 *
 * Refs #1275
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S16ImplementationIntentionTest {

    static final int DAYS = 20;
    static final int PER_DAY = 20;
    static final HabitConfig HABIT_ON = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.15, 0.15);

    static final String CALM_THREAT = "calm_threat";
    static final String T_CALM_THREAT = "Someone mentioned a weapon nearby";

    static LongRunPipeline p;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        p.core.setHabitConfig(HABIT_ON);
        p.model.situation(CALM_THREAT, new ScriptedModel.Dims(
                0.40, -0.10, 0.70, 0.10, 0.10, 0.90, 0.90, 0.00, 0.50));

        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);

        for (int day = 0; day < DAYS; day++) {
            for (int k = 0; k < PER_DAY; k++) {
                p.clock.advance(Duration.ofMinutes(30));
                p.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "You are attacked by a man with a weapon (" + (day * PER_DAY + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "attacker")));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }
    }

    @Test @Order(1)
    void habitEstablished_beforeIntention() {
        var nodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var capsNodes = nodes.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .toList();
        assertThat(capsNodes)
                .as("Consolidation should produce agent-scoped BEHAVIORAL nodes")
                .isNotEmpty();

        p.step(AGENT, Duration.ofMinutes(1),
                obs(CALM_THREAT, T_CALM_THREAT, 999), "attacker");

        var rendered = findBehavioralRendering();
        assertThat(rendered)
                .as("Before any intention, habit should render normally")
                .isNotNull();
        assertThat(rendered).doesNotContainIgnoringCase("committed");
        assertThat(rendered).doesNotContainIgnoringCase("kicks in");
    }

    @Test @Order(2)
    void intentionOverrideTrajectory_activeGoalReplacesHabitFraming() {
        var behavioralNodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var allThreatNodes = behavioralNodes.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> "physical_threat".equals(n.property("dominant-input").orElse(null)))
                .toList();
        assertThat(allThreatNodes)
                .as("Should have consolidated behavioral nodes with dominant-input=physical_threat")
                .isNotEmpty();

        var goalSgId = p.mindMap.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), LongRunPipeline.TENANT);
        for (var node : allThreatNodes) {
            String cid = node.property("caps-node-id").orElse("");
            if (cid.isEmpty()) continue;
            p.mindMap.addNode(
                    NodeInput.of("stay calm and assess the situation", goalSgId)
                            .withProperties(Map.of(
                                    "status", "active", "agent-id", AGENT,
                                    "intention-trigger", "physical_threat",
                                    "intention-suppress", cid,
                                    "intention-replace", "stay calm and assess the situation")),
                    LongRunPipeline.TENANT);
        }

        p.step(AGENT, Duration.ofMinutes(1),
                obs(CALM_THREAT, T_CALM_THREAT, 1000), "attacker");

        var rendered = findBehavioralRendering();
        assertThat(rendered)
                .as("With active goal intentions, rendering should show override framing")
                .isNotNull();
        assertThat(rendered)
                .as("Override framing should mention the replacement behavior")
                .containsIgnoringCase("stay calm and assess the situation");
        assertThat(rendered)
                .as("Override framing should NOT use the automatic habit framing")
                .doesNotContainIgnoringCase("without thinking");
    }

    @Test @Order(3)
    void goalCompletionRemovesOverride_habitRendersNormally() {
        var goalNodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100).withType(SubgraphTypes.GOAL));
        assertThat(goalNodes).as("Goal nodes should have been created in test 2").isNotEmpty();
        for (var g : goalNodes) {
            p.mindMap.updateNode(g.id(),
                    NodeUpdate.empty().withPropertiesToSet(Map.of("status", "completed")),
                    LongRunPipeline.TENANT);
        }

        p.step(AGENT, Duration.ofMinutes(1),
                obs(CALM_THREAT, T_CALM_THREAT, 1001), "attacker");

        var rendered = findBehavioralRendering();
        assertThat(rendered)
                .as("After goal completion, behavioral rendering should still appear")
                .isNotNull();
        assertThat(rendered)
                .as("Completed goal should not produce override framing")
                .doesNotContainIgnoringCase("stay calm and assess the situation");
        assertThat(rendered)
                .as("Completed goal should not show commitment language")
                .doesNotContainIgnoringCase("committed");
        assertThat(rendered)
                .as("Completed goal should not show kicks-in language")
                .doesNotContainIgnoringCase("kicks in");
    }

    @Test @Order(4)
    void intentionWithArousal_highArousalSuppressesBothHabitAndIntention() {
        for (var g : p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100).withType(SubgraphTypes.GOAL))) {
            p.mindMap.updateNode(g.id(),
                    NodeUpdate.empty().withPropertiesToSet(Map.of("status", "active")),
                    LongRunPipeline.TENANT);
        }

        p.mood.record(new MoodSignal.DirectShift(0, 1.0, 0, "sudden shock"),
                AGENT, LongRunPipeline.TENANT);
        p.mood.tick(AGENT, LongRunPipeline.TENANT);

        p.step(AGENT, Duration.ofMinutes(1),
                obs(OVERWHELM, T_OVERWHELM, 1002), "attacker");

        var rendered = findBehavioralRendering();
        if (rendered != null) {
            assertThat(rendered)
                    .as("High arousal should suppress automatic habit framing")
                    .doesNotContainIgnoringCase("without thinking");
            assertThat(rendered)
                    .as("High arousal should suppress intention override framing")
                    .doesNotContainIgnoringCase("stay calm and assess the situation");
            assertThat(rendered)
                    .as("High arousal should suppress commitment language")
                    .doesNotContainIgnoringCase("committed");
            assertThat(rendered)
                    .as("High arousal should suppress kicks-in language")
                    .doesNotContainIgnoringCase("kicks in");
            assertThat(rendered)
                    .as("If behavioral rendering survives arousal, it should only contain tendency framing")
                    .doesNotContainIgnoringCase("familiar pull");
        }
    }

    @Test @Order(5)
    void graphDerivedIntention_blocksEdgeProducesOverride() {
        p.mood.record(new MoodSignal.DirectShift(0, -1.0, 0, "calm down"),
                AGENT, LongRunPipeline.TENANT);
        p.mood.tick(AGENT, LongRunPipeline.TENANT);

        for (var g : p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100).withType(SubgraphTypes.GOAL))) {
            p.mindMap.updateNode(g.id(),
                    NodeUpdate.empty().withPropertiesToSet(Map.of("status", "abandoned")),
                    LongRunPipeline.TENANT);
        }

        var behavioralNodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var threatNodes = behavioralNodes.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> "physical_threat".equals(n.property("dominant-input").orElse(null)))
                .toList();
        assertThat(threatNodes).as("Should still have behavioral nodes").isNotEmpty();

        var existingGoals = p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 10).withType(SubgraphTypes.GOAL));
        String goalSgId = existingGoals.get(0).subgraphId();
        var blockerGoalId = p.mindMap.addNode(
                NodeInput.of("respond with measured composure", goalSgId)
                        .withProperties(Map.of("status", "active", "agent-id", AGENT)),
                LongRunPipeline.TENANT);

        for (var node : threatNodes) {
            p.mindMap.addEdge(EdgeInput.of(blockerGoalId, node.id(), "blocks"),
                    LongRunPipeline.TENANT);
        }

        p.step(AGENT, Duration.ofMinutes(1),
                obs(CALM_THREAT, T_CALM_THREAT, 1003), "attacker");

        var rendered = findBehavioralRendering();
        assertThat(rendered)
                .as("Graph-derived intention via blocks edge should produce override framing")
                .isNotNull();
        assertThat(rendered)
                .as("Should mention the goal node's name as the replacement behavior")
                .containsIgnoringCase("respond with measured composure");
        assertThat(rendered)
                .as("Graph-derived override should not use automatic habit framing")
                .doesNotContainIgnoringCase("without thinking");
    }

    private String findBehavioralRendering() {
        var sections = p.renderSections(AGENT, null);
        return sections.entrySet().stream()
                .filter(e -> e.getKey().startsWith("BehavioralPromptSection"))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }
}
