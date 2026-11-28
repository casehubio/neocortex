package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ConnectionWeight;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Settled activation must be a continuous function of input, including across the range in
 * which cognitive-distortion gates open. A step gate made activation jump (about 0.6 to 0.8 on
 * affect nodes), leaving intermediate values unreachable by learning.
 */
class CapsSettlerContinuityTest {

    private static CapsTopology topology;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
    }

    /** A strong cue so that BIS sweeps 0 to about 1 and crosses every distortion threshold. */
    private static AgentCapsState strongCue(String connectionId) {
        Map<String, ConnectionWeight> weights = new HashMap<>();
        for (var c : topology.connections()) {
            weights.put(c.id(), new ConnectionWeight(c.defaultWeight(), 1.0));
        }
        weights.put(connectionId, new ConnectionWeight(2.0, 1.0));
        return new AgentCapsState("a", "t", 0, Map.copyOf(weights), Map.of());
    }

    private static double maxJump(CapsSettler settler, AgentCapsState state, String input, String node, int steps) {
        double previous = Double.NaN;
        double max = 0.0;
        for (int i = 0; i <= steps; i++) {
            double v = settler.settle(state, Map.of(input, (double) i / steps)).activations().get(node);
            if (!Double.isNaN(previous)) {
                max = Math.max(max, Math.abs(v - previous));
            }
            previous = v;
        }
        return max;
    }

    @Test
    void affectNodeActivationHasNoJumpAcrossTheDistortionGate() {
        var settler = new CapsSettler(topology);
        var state = strongCue("social_threat__BIS_activation");

        assertThat(settler.settle(state, Map.of("social_threat", 1.0)).activations().get("BIS_activation"))
                .as("the sweep must reach the distorted range").isGreaterThan(0.9);
        double coarse = maxJump(settler, state, "social_threat", "BIS_activation", 100);
        double fine = maxJump(settler, state, "social_threat", "BIS_activation", 400);
        assertThat(coarse).as("largest change per 0.01 of input").isLessThan(0.04);
        // Continuity: a finer sweep shrinks the largest step in proportion (no hidden jump).
        assertThat(fine).isLessThan(coarse / 3.0);
    }

    @Test
    void selfModelActivationHasNoJumpAcrossTheDistortionGates() {
        // self_model nodes carry two multiplicative distortions (all-or-nothing, mental filtering)
        // and an additive one (overgeneralization).
        var settler = new CapsSettler(topology);
        var state = strongCue("secure_attachment__self_worth");
        assertThat(settler.settle(state, Map.of("secure_attachment", 1.0)).activations().get("self_worth"))
                .isGreaterThan(0.8);
        double coarse = maxJump(settler, state, "secure_attachment", "self_worth", 100);
        double fine = maxJump(settler, state, "secure_attachment", "self_worth", 400);
        assertThat(coarse).isLessThan(0.05);
        assertThat(fine).isLessThan(coarse / 3.0);
    }
}
