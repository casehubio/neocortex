package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.CapsConnection;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.NodeType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Structural integrity of the species topology. A node that nothing can drive never activates, so
 * any rule that reads it is dead code; this test keeps the YAML honest.
 */
class CapsTopologyIntegrityTest {

    /**
     * Output nodes that are deliberately predictor-only (documented in caps-topology.yaml and
     * casehubio/neocortex#1051): abstract learning operations and the secondary coping strategies
     * that CopingStrategyPredictor offers directly, not through settling.
     */
    private static final Set<String> PREDICTOR_ONLY_OUTPUTS = Set.of(
            "generalize", "discriminate",
            "seek_information", "suppress_information", "shift_responsibility",
            "wishful_thinking", "denial", "procrastination", "resignation");

    private static CapsTopology topology;
    private static Map<String, List<CapsConnection>> incoming;
    private static Map<String, List<CapsConnection>> outgoing;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        incoming = new HashMap<>();
        outgoing = new HashMap<>();
        for (CapsConnection c : topology.connections()) {
            incoming.computeIfAbsent(c.to(), k -> new java.util.ArrayList<>()).add(c);
            outgoing.computeIfAbsent(c.from(), k -> new java.util.ArrayList<>()).add(c);
        }
    }

    @Test
    void everyConnectionEndpointExists() {
        Set<String> bad = new TreeSet<>();
        for (CapsConnection c : topology.connections()) {
            if (!topology.nodes().containsKey(c.from())) bad.add(c.id() + " from " + c.from());
            if (!topology.nodes().containsKey(c.to())) bad.add(c.id() + " to " + c.to());
        }
        assertThat(bad).isEmpty();
    }

    @Test
    void noConnectionTargetsAnInputNode() {
        Set<String> bad = new TreeSet<>();
        for (CapsConnection c : topology.connections()) {
            CapsNode to = topology.nodes().get(c.to());
            if (to != null && to.type() == NodeType.INPUT) bad.add(c.id());
        }
        assertThat(bad).as("input nodes are clamped; incoming edges are ignored").isEmpty();
    }

    @Test
    void everyMediatingAndOutputNodeHasAnIncomingConnection() {
        Set<String> dead = new TreeSet<>();
        for (CapsNode n : topology.nodes().values()) {
            if (n.type() == NodeType.INPUT || PREDICTOR_ONLY_OUTPUTS.contains(n.id())) continue;
            if (incoming.getOrDefault(n.id(), List.of()).isEmpty()) dead.add(n.id());
        }
        assertThat(dead).as("nodes with no incoming connection can never activate").isEmpty();
    }

    @Test
    void everyInputNodeHasAnOutgoingConnection() {
        Set<String> dead = new TreeSet<>();
        for (CapsNode n : topology.nodes().values()) {
            if (n.type() == NodeType.INPUT && outgoing.getOrDefault(n.id(), List.of()).isEmpty()) dead.add(n.id());
        }
        assertThat(dead).isEmpty();
    }

    @Test
    void everyMediatingNodeHasAnOutgoingConnection() {
        Set<String> sinks = new TreeSet<>();
        for (CapsNode n : topology.nodes().values()) {
            if (n.type() == NodeType.MEDIATING && outgoing.getOrDefault(n.id(), List.of()).isEmpty()) sinks.add(n.id());
        }
        assertThat(sinks).as("a mediating node that feeds nothing cannot affect behaviour").isEmpty();
    }

    @Test
    void everyNonPredictorOnlyNodeIsReachableFromSomeInput() {
        Set<String> seen = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        for (CapsNode n : topology.nodes().values()) {
            if (n.type() == NodeType.INPUT) {
                seen.add(n.id());
                queue.add(n.id());
            }
        }
        while (!queue.isEmpty()) {
            String x = queue.poll();
            for (CapsConnection c : outgoing.getOrDefault(x, List.of())) {
                if (seen.add(c.to())) queue.add(c.to());
            }
        }
        Set<String> unreachable = new TreeSet<>();
        for (String id : topology.nodes().keySet()) {
            if (!seen.contains(id) && !PREDICTOR_ONLY_OUTPUTS.contains(id)) unreachable.add(id);
        }
        assertThat(unreachable).isEmpty();
    }

    @Test
    void predictorOnlyAllowListNamesRealUnwiredOutputs() {
        for (String id : PREDICTOR_ONLY_OUTPUTS) {
            assertThat(topology.nodes()).containsKey(id);
            assertThat(topology.nodes().get(id).type()).isEqualTo(NodeType.OUTPUT);
        }
    }

    /**
     * A9d: every output node carries a plain-language description. The behavioural prompt describes a tendency
     * in those words; an output without one is printed as its identifier.
     */
    @Test
    void everyOutputNodeHasADescription() {
        var undescribed = new TreeSet<String>();
        int outputs = 0;
        for (CapsNode node : topology.nodes().values()) {
            if (node.type() != NodeType.OUTPUT) {continue;}
            outputs++;
            if (node.description() == null || node.description().isBlank()) {undescribed.add(node.id());}
        }
        assertThat(outputs).as("output nodes in the shipped topology").isPositive();
        assertThat(undescribed).as("output nodes with no description").isEmpty();
    }
}
