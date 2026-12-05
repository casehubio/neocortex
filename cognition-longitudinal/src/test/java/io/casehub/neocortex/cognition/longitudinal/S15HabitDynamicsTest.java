package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.cognition.prompt.BehavioralPromptSection;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.MindMapQuery;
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
 * Scenario 15: habit formation, context discrimination, and arousal override
 * through the full consolidation → tick → prompt cycle.
 *
 * Refs #1263
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S15HabitDynamicsTest {

    static final int DAYS = 10;
    static final int PER_DAY = 20;
    static final HabitConfig HABIT_ON = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    static LongRunPipeline p;
    static int behavioralNodeCount;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        p.core.setHabitConfig(HABIT_ON);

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

        behavioralNodeCount = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 1000)
                        .withType(SubgraphTypes.BEHAVIORAL)).size();
    }

    @Test @Order(1)
    void consolidationProducesBehavioralNodes() {
        assertThat(behavioralNodeCount)
                .as("Repeated experiences should crystallise BEHAVIORAL nodes")
                .isGreaterThan(0);
    }

    @Test @Order(2)
    void habitFormation_producesHabitRelevantRendering() {
        var nodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var capsNodes = nodes.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .toList();
        assertThat(capsNodes)
                .as("Consolidation should produce agent-scoped BEHAVIORAL CapsGenerated nodes")
                .isNotEmpty();

        p.step(AGENT, Duration.ofMinutes(1),
                obs(OVERWHELM, T_OVERWHELM, 999), "attacker");

        var sections = p.renderSections(AGENT, "attacker");
        var behavioralEntry = sections.entrySet().stream()
                .filter(e -> e.getKey().startsWith("BehavioralPromptSection"))
                .findFirst();
        assertThat(behavioralEntry)
                .as("BehavioralPromptSection should render after consolidation of repeated experiences."
                    + " Nodes: " + capsNodes.stream()
                        .map(n -> n.name() + "[strength=" + n.property("strength").orElse("?")
                                + ",src=" + n.property("source-count").orElse("?")
                                + ",dom=" + n.property("dominant-input").orElse("?")
                                + ",fp=" + n.property(BehavioralSynthesisPhase.SITUATION_FINGERPRINT).map(s -> s.substring(0, Math.min(50, s.length()))).orElse("?")
                                + "]")
                        .toList())
                .isPresent();
    }

    @Test @Order(3)
    void arousalOverride_suppressesAutomaticFraming() {
        p.mood.record(new MoodSignal.DirectShift(0, 1.0, 0, "sudden shock"),
                AGENT, LongRunPipeline.TENANT);
        p.mood.tick(AGENT, LongRunPipeline.TENANT);

        p.step(AGENT, Duration.ofMinutes(1),
                obs(OVERWHELM, T_OVERWHELM, 1000), "attacker");

        var rendered = findBehavioralRendering();
        if (rendered != null) {
            assertThat(rendered)
                    .as("High arousal should suppress automatic habit framing")
                    .doesNotContainIgnoringCase("without thinking");
        }
    }

    @Test @Order(4)
    void contextDiscrimination_differentContextGetsWeakerFraming() {
        p.mood.record(new MoodSignal.DirectShift(0, -1.0, 0, "calm down"),
                AGENT, LongRunPipeline.TENANT);
        p.mood.tick(AGENT, LongRunPipeline.TENANT);

        p.step(AGENT, Duration.ofMinutes(1),
                obs(AVERSIVE, T_AVERSIVE, 1001), "mara");

        var rendered = findBehavioralRendering();
        if (rendered != null) {
            assertThat(rendered)
                    .as("Different context should not produce automatic framing for the threat habit")
                    .doesNotContainIgnoringCase("without thinking");
        }
    }

    @Test @Order(5)
    void extinction_strengthDecaysWithDifferentExperiences() {
        var nodes = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var threatNode = nodes.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> "physical_threat".equals(n.property("dominant-input").orElse(null)))
                .findFirst();
        assertThat(threatNode).as("Should have a threat-based behavioral node").isPresent();
        double strengthBefore = Double.parseDouble(
                threatNode.get().property("strength").orElse("0"));

        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);

        for (int day = 0; day < 5; day++) {
            for (int k = 0; k < PER_DAY; k++) {
                p.clock.advance(Duration.ofMinutes(30));
                p.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "Sam welcomed you warmly and helped with your work (" + (1000 + day * PER_DAY + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "sam")));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }

        var nodesAfter = p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL));
        var threatNodeAfter = nodesAfter.stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> "physical_threat".equals(n.property("dominant-input").orElse(null)))
                .findFirst();
        if (threatNodeAfter.isPresent()) {
            double strengthAfter = Double.parseDouble(
                    threatNodeAfter.get().property("strength").orElse("0"));
            assertThat(strengthAfter)
                    .as("After consolidation with different experiences, threat habit strength should not increase. Before: %f", strengthBefore)
                    .isLessThanOrEqualTo(strengthBefore);
        }
    }

    @Test @Order(6)
    void personalityContrast_differentProfilesProduceDifferentBehavioralPatterns() {
        var cautious = buildAndConsolidate(Profiles.ANXIOUS_CAUTIOUS);
        var bold = buildAndConsolidate(Profiles.BOLD_CALM);

        var cautiousNodes = cautious.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL)).stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .toList();
        var boldNodes = bold.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL)).stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .toList();

        assertThat(cautiousNodes).isNotEmpty();
        assertThat(boldNodes).isNotEmpty();

        var cautiousStrengths = cautiousNodes.stream()
                .mapToDouble(n -> Double.parseDouble(n.property("strength").orElse("0")))
                .sorted().toArray();
        var boldStrengths = boldNodes.stream()
                .mapToDouble(n -> Double.parseDouble(n.property("strength").orElse("0")))
                .sorted().toArray();

        boolean different = cautiousNodes.size() != boldNodes.size()
                || !java.util.Arrays.equals(cautiousStrengths, boldStrengths);
        assertThat(different)
                .as("Different personality profiles should produce different behavioral patterns")
                .isTrue();
    }

    private static LongRunPipeline buildAndConsolidate(Profiles profile) {
        var pl = pipeline(profile, null);
        pl.core.setHabitConfig(HABIT_ON);
        var experience = LongitudinalConsolidationAccess.experienceConsolidation(pl.memory, pl.mindMap);
        var behavioural = new BehavioralSynthesisPhase(pl.mindMap, pl.caps,
                new RuleBasedSituationClassifier(pl.caps.topology()), 20, pl.cbr, pl.defaults);
        experience.setClock(pl.clock);
        behavioural.setClock(pl.clock);

        for (int day = 0; day < DAYS; day++) {
            for (int k = 0; k < PER_DAY; k++) {
                pl.clock.advance(Duration.ofMinutes(30));
                pl.memory.store(MemoryInput.of(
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
        return pl;
    }

    private String findBehavioralRendering() {
        var ctx = new CognitionRenderContext(AGENT, LongRunPipeline.TENANT, null,
                p.core.activatedDriveCategories(AGENT, LongRunPipeline.TENANT));
        for (CognitionPromptRenderer section : p.core.promptSections(AGENT, LongRunPipeline.TENANT)) {
            if (section instanceof BehavioralPromptSection behavioral) {
                return behavioral.render(ctx);
            }
        }
        return null;
    }
}
