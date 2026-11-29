package io.casehub.neocortex.caps;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The cause of the CAPS weight sum differing in its last bits between two runs of the same build:
 * the weights were held in {@code Map.copyOf} maps, whose iteration order is salted per JVM, so a
 * floating-point sum over them added the same numbers in a different order. A state now holds its
 * maps sorted by key, so iteration (and any sum) does not depend on how the map was built.
 */
class AgentCapsStateOrderTest {

    @Test
    void iterationAndSumsDoNotDependOnTheOrderTheWeightsWereBuiltIn() {
        var rng = new Random(7);
        var keys = new ArrayList<String>();
        var values = new LinkedHashMap<String, ConnectionWeight>();
        for (int i = 0; i < 200; i++) {
            String k = "c" + i;
            keys.add(k);
            values.put(k, new ConnectionWeight(rng.nextGaussian() * 0.7, 1.0));
        }
        double reference = Double.NaN;
        List<String> referenceOrder = null;
        for (int trial = 0; trial < 20; trial++) {
            Collections.shuffle(keys, new Random(trial));
            var built = new LinkedHashMap<String, ConnectionWeight>();
            for (var k : keys) {built.put(k, values.get(k));}
            var state = new AgentCapsState("a", "t", 0, Map.copyOf(built), Map.of());
            double sum = 0;
            for (var w : state.weights().values()) {sum += Math.abs(w.effectiveWeight());}
            var order = new ArrayList<>(state.weights().keySet());
            if (trial == 0) {
                reference = sum;
                referenceOrder = order;
            }
            assertThat(order).isEqualTo(referenceOrder);
            assertThat(sum).isEqualTo(reference);
        }
        var sorted = new ArrayList<>(referenceOrder);
        sorted.sort(null);
        assertThat(referenceOrder).isEqualTo(sorted);
    }

    @Test
    void theMapsAreUnmodifiableAndEqualToPlainMaps() {
        var w = Map.of("b", new ConnectionWeight(1, 1), "a", new ConnectionWeight(2, 1));
        var s = new AgentCapsState("a", "t", 3, w, Map.of("n", NodeState.DEFAULT));
        assertThat(s.weights()).isEqualTo(w);
        assertThat(new AgentCapsState("a", "t", 3, s.weights(), s.nodeStates())).isEqualTo(s);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> s.weights().put("c", new ConnectionWeight(0, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
