package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CapsSettlerConvergenceTest {

    /**
     * Strong reward under strong threat used to be expected to oscillate: with additive
     * superposition nothing resolved the conflict. With response competition (Gray &amp;
     * McNaughton 2000; McClelland &amp; Rumelhart 1981) the network settles on one tendency.
     */
    @Test
    void competingInputsSettleOnOneTendency() {
        var topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        var settler = new CapsSettler(topology);
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "osc",
            new DispositionAxes("collaborative", "defiant", "bold", "autonomous", "confrontational"));

        var result = settler.settle(state, Map.of(
            "physical_threat", 0.9,
            "reward", 0.9
        ));

        assertThat(result.convergence()).isEqualTo(ConvergenceType.CONVERGED);
        double approach = result.activations().get("approach");
        double strongestDefence = java.util.stream.Stream.of("flight", "fight", "freeze", "withdraw", "cautious_approach")
                .mapToDouble(n -> result.activations().get(n)).max().orElseThrow();
        assertThat(Math.max(approach, strongestDefence))
                .isGreaterThan(4 * Math.max(0.0, Math.min(approach, strongestDefence)));
    }
}
