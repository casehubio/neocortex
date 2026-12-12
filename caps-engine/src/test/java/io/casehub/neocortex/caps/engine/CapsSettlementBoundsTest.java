package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.NodeRange;
import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Hop check for the settlement step of the signal chain "appraisal → settlement → behavioural section":
 * whatever the inputs, every settled activation stays inside its node's range (bipolar [-1, 1],
 * unipolar [0, 1]), only topology nodes come out, the same state and inputs settle identically, and
 * settling one agent leaves another agent's result untouched.
 */
class CapsSettlementBoundsTest {

    static final List<DispositionAxes> DISPOSITIONS = List.of(
            new DispositionAxes("collaborative", "defiant", "bold", "autonomous", "confrontational"),
            new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "avoiding"),
            new DispositionAxes("collaborative", "flexible", "bold", "autonomous", "accommodating"));

    final CapsTopologyLoader loader = new CapsTopologyLoader();
    final io.casehub.neocortex.caps.CapsTopology topology = loader.loadFromClasspath("caps-topology.yaml");
    final DispositionWeightMapper mapper = new DispositionWeightMapper(topology);

    /** Every input at its extremes, one at a time and all together, and no input. */
    List<Map<String, Double>> inputPatterns() {
        List<Map<String, Double>> patterns = new ArrayList<>();
        Map<String, Double> allHigh = new LinkedHashMap<>(), allLow = new LinkedHashMap<>();
        for (CapsNode n : topology.nodes().values()) {
            if (n.type() != NodeType.INPUT) continue;
            double low = n.range() == NodeRange.BIPOLAR ? -1.0 : 0.0;
            patterns.add(Map.of(n.id(), 1.0));
            if (low < 0) patterns.add(Map.of(n.id(), low));
            allHigh.put(n.id(), 1.0);
            allLow.put(n.id(), low);
        }
        patterns.add(allHigh);
        patterns.add(allLow);
        patterns.add(Map.of());
        assertThat(allHigh).as("topology has input nodes").isNotEmpty();
        return patterns;
    }

    @Test
    void settledActivationsStayInTheirNodeRange() {
        List<String> violations = new ArrayList<>();
        int settled = 0;
        for (var axes : DISPOSITIONS) {
            for (var inputs : inputPatterns()) {
                var state = mapper.initializeWeights("t1", "agent", axes);
                SettlingResult r = new CapsSettler(topology).settle(state, inputs);
                settled++;
                for (var e : r.activations().entrySet()) {
                    CapsNode node = topology.nodes().get(e.getKey());
                    if (node == null) {violations.add("unknown node " + e.getKey()); continue;}
                    double v = e.getValue();
                    double lo = node.range() == NodeRange.BIPOLAR ? -1.0 : 0.0;
                    if (!Double.isFinite(v) || v < lo || v > 1.0) {
                        violations.add(axes + " " + inputs + ": " + e.getKey() + "=" + v + " outside [" + lo + ",1]");
                    }
                }
            }
        }
        assertThat(settled).isGreaterThan(10);
        assertThat(violations).isEmpty();
    }

    @Test
    void settlementIsDeterministic() {
        for (var axes : DISPOSITIONS) {
            for (var inputs : inputPatterns()) {
                var a = new CapsSettler(topology).settle(mapper.initializeWeights("t1", "agent", axes), inputs);
                var b = new CapsSettler(topology).settle(mapper.initializeWeights("t1", "agent", axes), inputs);
                assertThat(b.activations()).as(axes + " " + inputs).isEqualTo(a.activations());
                assertThat(b.iterations()).isEqualTo(a.iterations());
            }
        }
    }

    @Test
    void settlingOneAgentLeavesAnotherUntouched() {
        var settler = new CapsSettler(topology);
        var ava = mapper.initializeWeights("t1", "ava", DISPOSITIONS.get(0));
        var ben = mapper.initializeWeights("t1", "ben", DISPOSITIONS.get(1));
        var benAlone = settler.settle(ben, Map.of());
        for (var inputs : inputPatterns()) settler.settle(ava, inputs);
        assertThat(settler.settle(ben, Map.of()).activations()).isEqualTo(benAlone.activations());
    }
}
