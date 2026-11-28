package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DispositionThreatSensitivityTest {

    private static CapsTopology topology;

    @BeforeAll
    static void loadTopology() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
    }

    @Test
    void conservativeAgentIsMoreThreatSensitiveThanMeasuredThanBold() {
        double conservative = threatSensitivity("conservative", Map.of("physical_threat", 1.0));
        double measured = threatSensitivity("measured", Map.of("physical_threat", 1.0));
        double bold = threatSensitivity("bold", Map.of("physical_threat", 1.0));

        assertThat(conservative).as("conservative").isGreaterThan(measured);
        assertThat(measured).as("measured").isGreaterThan(bold);
        assertThat(bold).as("bold").isGreaterThan(0.0);
    }

    @Test
    void emptyInputLeavesThreatSensitivityAtZeroWithNoAttractors() {
        for (String risk : new String[]{"conservative", "measured", "bold"}) {
            SettlingResult result = settle(risk, Map.of());
            // Resting seeds (e.g. BIS 0.3 for conservative) decay geometrically and the settler stops once the
            // per-iteration change is below epsilon, so a sub-epsilon residue is expected; a real tonic leak
            // would be orders of magnitude larger.
            assertThat(result.activations().getOrDefault("threat_sensitivity", 0.0))
                    .as(risk + " threat_sensitivity with no input")
                    .isCloseTo(0.0, within(topology.weightUpdate().epsilon()));
            assertThat(result.attractors()).as(risk + " attractors with no input").isEmpty();
        }
    }

    private double threatSensitivity(String riskAppetite, Map<String, Double> input) {
        return settle(riskAppetite, input).activations().getOrDefault("threat_sensitivity", 0.0);
    }

    private SettlingResult settle(String riskAppetite, Map<String, Double> input) {
        var disposition = new DispositionAxes("collaborative", "principled",
                riskAppetite, "semi-autonomous", "collaborating");
        var state = new DispositionWeightMapper(topology).initializeWeights("t1", "agent-1", disposition);
        return new CapsSettler(topology).settle(state, input);
    }
}
