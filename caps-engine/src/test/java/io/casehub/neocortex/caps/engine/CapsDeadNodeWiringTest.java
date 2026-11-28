package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ClassificationContext;
import io.casehub.neocortex.caps.SituationActivation;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Behaviour of the mediating nodes that had no incoming connection before review 2:
 * world_predictability, future_outlook, escape_assessment, autonomic_activation, vicarious_learning.
 */
class CapsDeadNodeWiringTest {

    private static CapsTopology topology;
    private static CapsSettler settler;
    private static AgentCapsState agent;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        settler = new CapsSettler(topology);
        agent = new DispositionWeightMapper(topology).initializeWeights("t", "a",
                new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
    }

    private static Map<String, Double> settle(Map<String, Double> in) {
        return settler.settle(agent, in).activations();
    }

    @Test
    void unpredictableDangerShattersAndSecureCareBuildsWorldPredictability() {
        // Janoff-Bulman 1992
        assertThat(settle(Map.of("unpredictable_danger", 1.0)).get("world_predictability")).isLessThan(-0.1);
        assertThat(settle(Map.of("secure_attachment", 1.0)).get("world_predictability")).isGreaterThan(0.1);
    }

    @Test
    void powerlessnessLowersAndMasteryRaisesFutureOutlook() {
        // Seligman 1975; Abramson et al. 1989; Snyder 2002
        var helpless = settle(Map.of("powerlessness", 1.0, "failure", 1.0));
        var mastery = settle(Map.of("mastery", 1.0));
        assertThat(helpless.get("future_outlook")).isLessThan(-0.1);
        assertThat(mastery.get("future_outlook")).isGreaterThan(0.1);
        assertThat(mastery.get("persist")).isGreaterThan(0.0);
        assertThat(helpless.get("abandon")).isGreaterThan(mastery.get("abandon"));
    }

    @Test
    void anEscapeRouteFavoursFlightAndEntrapmentFavoursFreeze() {
        // Blanchard & Blanchard 1988; Gray & McNaughton 2000
        var escapable = settle(Map.of("physical_threat", 1.0, "choice_available", 1.0));
        var trapped = settle(Map.of("physical_threat", 1.0, "powerlessness", 1.0));
        assertThat(escapable.get("escape_assessment")).isGreaterThan(0.1);
        assertThat(trapped.get("escape_assessment")).isEqualTo(0.0);
        assertThat(escapable.get("flight")).isGreaterThan(escapable.get("freeze"));
        assertThat(trapped.get("freeze")).isGreaterThan(trapped.get("flight"));
        assertThat(escapable.get("flight")).isGreaterThan(trapped.get("flight"));
    }

    @Test
    void optionsWithoutThreatDoNotProduceFlight() {
        var options = settler.settle(agent, Map.of("choice_available", 1.0));
        assertThat(options.attractors()).extracting(CapsAttractor::nodeId).doesNotContain("flight");
    }

    @Test
    void acuteThreatRaisesAutonomicActivation() {
        assertThat(settle(Map.of("physical_threat", 1.0)).get("autonomic_activation")).isGreaterThan(0.2);
        assertThat(settle(Map.of("reward", 1.0)).get("autonomic_activation")).isEqualTo(0.0);
    }

    @Test
    void observedOutcomesDriveVicariousLearningWithTheirOwnValence() {
        // Bandura 1965 vicarious reinforcement and punishment
        var success = settle(Map.of("observed_success", 1.0));
        var failure = settle(Map.of("observed_failure", 1.0));
        assertThat(success.get("vicarious_learning")).isGreaterThan(0.1);
        assertThat(failure.get("vicarious_learning")).isGreaterThan(0.1);
        assertThat(success.get("reinforcement_expectation")).isGreaterThan(failure.get("reinforcement_expectation"));
        assertThat(failure.get("punishment_expectation")).isGreaterThan(success.get("punishment_expectation"));
        assertThat(success.get("behavior_schema")).isGreaterThan(0.0);
    }

    @Test
    void theClassifierCanActivateTheNewObservedOutcomeInputs() {
        var classifier = new RuleBasedSituationClassifier(topology);
        var r = classifier.classify("I watched them fail and it was a cautionary tale", Map.of(), ClassificationContext.NONE);
        assertThat(r.activations()).extracting(SituationActivation::nodeId).contains("observed_failure");
        var s = classifier.classify("I saw them succeed, it worked for them", Map.of(), ClassificationContext.NONE);
        assertThat(s.activations()).extracting(SituationActivation::nodeId).contains("observed_success");
    }
}
