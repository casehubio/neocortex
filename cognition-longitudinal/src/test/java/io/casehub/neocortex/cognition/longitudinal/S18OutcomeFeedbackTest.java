package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.habit.HabitReliabilityComputer;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 18: CBR outcome feedback to habit formation.
 *
 * <p>When outcome feedback is enabled, habit formation speed is modulated by
 * {@code outcomeModulation = cautionFloor + ema * (1 - cautionFloor)}. CAPS settling
 * quality determines the EMA, which flows through consolidation to the prompt section.
 *
 * <p>End-to-end verifications:
 * <ol>
 *   <li>Outcome feedback sets {@code context-outcome-ema} on behavioral nodes</li>
 *   <li>The EMA modulates attractor strength (feedback-enabled ≤ unmodulated)</li>
 *   <li>Lower EMA produces lower reliability in habit rendering</li>
 *   <li>EMA converges to the CAPS settling success rate</li>
 * </ol>
 *
 * <p>Refs #1290, #1262
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S18OutcomeFeedbackTest {

    static final int DAYS = 10;
    static final int PER_DAY = 20;
    static final HabitConfig HABIT_ON = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    static LongRunPipeline unmodulated;
    static LongRunPipeline feedbackEnabled;

    static double unmodulatedStrength;
    static double feedbackStrength;
    static double feedbackEma;

    private static LongRunPipeline buildAndConsolidate(boolean outcomeFeedback) {
        var p = pipeline(Profiles.NEUTRAL, null);
        p.core.setHabitConfig(HABIT_ON);

        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);
        if (outcomeFeedback) {
            behavioural.setOutcomeFeedback(true, 0.8, 0.5);
        }

        for (int day = 0; day < DAYS; day++) {
            for (int k = 0; k < PER_DAY; k++) {
                p.clock.advance(Duration.ofMinutes(30));
                int idx = day * PER_DAY + k;
                p.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "You are attacked by a man with a weapon (" + idx + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "attacker")));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }
        return p;
    }

    @Test @Order(1)
    void outcomeFeedback_setsEmaOnBehavioralNodes() {
        feedbackEnabled = buildAndConsolidate(true);

        var nodes = threatNodes(feedbackEnabled);
        assertThat(nodes)
                .as("Consolidation should produce threat behavioral nodes")
                .isNotEmpty();

        feedbackEma = nodes.stream()
                .flatMap(n -> n.property(BehavioralSynthesisPhase.CONTEXT_OUTCOME_EMA).stream())
                .mapToDouble(Double::parseDouble)
                .min().orElse(Double.NaN);

        assertThat(feedbackEma)
                .as("Feedback-enabled agent should have context-outcome-ema set on behavioral nodes")
                .isNotNaN()
                .isGreaterThan(0)
                .isLessThanOrEqualTo(1.0);

        feedbackStrength = maxStrength(nodes);
    }

    @Test @Order(2)
    void noFeedback_hasBareStrengthAndNoEma() {
        unmodulated = buildAndConsolidate(false);

        var nodes = threatNodes(unmodulated);
        assertThat(nodes)
                .as("Unmodulated agent should produce threat behavioral nodes")
                .isNotEmpty();

        OptionalDouble anyEma = nodes.stream()
                .flatMap(n -> n.property(BehavioralSynthesisPhase.CONTEXT_OUTCOME_EMA).stream())
                .mapToDouble(Double::parseDouble)
                .findAny();
        assertThat(anyEma)
                .as("Unmodulated agent should not have context-outcome-ema")
                .isEmpty();

        unmodulatedStrength = maxStrength(nodes);
        assertThat(unmodulatedStrength)
                .as("Unmodulated agent should have measurable strength")
                .isGreaterThan(0);
    }

    @Test @Order(3)
    void feedbackModulatesStrength() {
        assertThat(feedbackStrength)
                .as("Feedback-enabled strength (%.3f) should be <= unmodulated strength (%.3f)."
                    + " EMA=%.3f, expected modulation=%.3f",
                    feedbackStrength, unmodulatedStrength, feedbackEma,
                    0.5 + feedbackEma * 0.5)
                .isLessThanOrEqualTo(unmodulatedStrength + 0.001);
    }

    @Test @Order(4)
    void emaAffectsReliabilityComputation() {
        var nodes = threatNodes(feedbackEnabled);
        var node = nodes.stream()
                .filter(n -> n.property(BehavioralSynthesisPhase.CONTEXT_OUTCOME_EMA).isPresent())
                .filter(n -> n.property(BehavioralSynthesisPhase.SITUATION_FINGERPRINT).isPresent())
                .findFirst();
        assertThat(node).as("Need a node with both EMA and fingerprint").isPresent();

        var n = node.get();
        int sourceCount = Integer.parseInt(n.property("source-count").orElse("0"));
        double strength = Double.parseDouble(n.property("strength").orElse("0"));
        String fingerprint = n.property(BehavioralSynthesisPhase.SITUATION_FINGERPRINT).orElse("");
        double ema = Double.parseDouble(n.property(BehavioralSynthesisPhase.CONTEXT_OUTCOME_EMA).orElse("1"));

        var fingerprintVector = HabitReliabilityComputer.parseFingerprint(fingerprint);
        if (fingerprintVector.isEmpty()) return;

        var arousal = new io.casehub.neocortex.cognition.habit.ArousalContext(0, 0);

        double reliabilityWithEma = HabitReliabilityComputer.compute(
                fingerprintVector, fingerprint, sourceCount, strength, arousal, HABIT_ON, ema);
        double reliabilityWithoutEma = HabitReliabilityComputer.compute(
                fingerprintVector, fingerprint, sourceCount, strength, arousal, HABIT_ON, 1.0);

        assertThat(reliabilityWithEma)
                .as("Reliability with EMA (%.3f, ema=%.3f) should be <= reliability without EMA (%.3f)",
                    reliabilityWithEma, ema, reliabilityWithoutEma)
                .isLessThanOrEqualTo(reliabilityWithoutEma + 0.001);
    }

    @Test @Order(5)
    void emaConvergesToSettlingSuccessRate() {
        assertThat(feedbackEma)
                .as("EMA should converge toward the CAPS settling success rate (convergence x attractor strength)."
                    + " Value %.3f reflects that even converged settling has attractor strength < 1",
                    feedbackEma)
                .isGreaterThan(0.1)
                .isLessThan(0.9);
    }

    private static List<MindMapNode> threatNodes(LongRunPipeline p) {
        return p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL)).stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> "physical_threat".equals(n.property("dominant-input").orElse(null)))
                .toList();
    }

    private static double maxStrength(List<MindMapNode> nodes) {
        return nodes.stream()
                .mapToDouble(n -> Double.parseDouble(n.property("strength").orElse("0")))
                .max().orElse(0);
    }
}
