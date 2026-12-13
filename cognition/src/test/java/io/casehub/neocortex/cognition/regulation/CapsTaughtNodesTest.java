package io.casehub.neocortex.cognition.regulation;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsConnection;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.caps.engine.VolatileCapsEngine;
import io.casehub.neocortex.cognition.coping.CopingStrategy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The CAPS output nodes that regulation and coping teach (cognitive-model rationale §4.4: both teach the
 * output node of the strategy used, at its effectiveness, once per episode).
 *
 * <p>The learning rule credits only the incoming connections of the taught node whose source was active in
 * the episode. So a node can learn only if some situation can activate one of its sources, and the learning
 * step must be handed the whole settled network, not the situation inputs alone, or no mediating source
 * would ever count as active.
 */
class CapsTaughtNodesTest {

    private static final String INSULT = "Mara mocked you in front of everyone";

    /**
     * Why the seven secondary coping strategies cannot learn: the shipped topology gives them no incoming
     * connection, by decision.
     */
    private static final String SECONDARY_COPING =
            "secondary coping strategy, predictor-only by decision (caps-topology.yaml, casehubio/neocortex#1051): "
            + "the coping subsystem selects it directly and CAPS settles only on the broad regulation family, so the "
            + "node has no incoming connection and a learning step that names it adjusts nothing";

    /**
     * Nodes the cascade names in a learning step that cannot learn, each with the reason. An entry is removed
     * when the node gains a connection from a source a situation can activate
     * ({@link #theAllowListNamesOnlyNodesThatCannotLearn}).
     */
    static final Map<String, String> CANNOT_LEARN = Map.of(
            "seek_information", SECONDARY_COPING,
            "suppress_information", SECONDARY_COPING,
            "shift_responsibility", SECONDARY_COPING,
            "wishful_thinking", SECONDARY_COPING,
            "denial", SECONDARY_COPING,
            "procrastination", SECONDARY_COPING,
            "resignation", SECONDARY_COPING);

    private static final CapsTopology TOPOLOGY = new VolatileCapsEngine().topology();

    // --- which nodes can learn at all --------------------------------------------------------------

    @Test
    void everyNodeTheCascadeTeachesHasASourceASituationCanActivate() {
        var failing = new TreeMap<>(nodesThatCannotLearn());
        failing.keySet().removeAll(CANNOT_LEARN.keySet());
        assertThat(failing)
                .as("output nodes regulation or coping teach that no situation can teach: none of their incoming "
                    + "connections has a source that an input node reaches through non-zero connections, so the "
                    + "learning step credits nothing")
                .isEmpty();
    }

    @Test
    void theAllowListNamesOnlyNodesThatCannotLearn() {
        var failing = nodesThatCannotLearn();
        for (var entry : CANNOT_LEARN.entrySet()) {
            assertThat(taughtNodes()).as("allow-listed node is one the cascade teaches").containsKey(entry.getKey());
            assertThat(failing).as("allow-listed node still cannot learn; remove the entry once it can")
                               .containsKey(entry.getKey());
            assertThat(entry.getValue()).as("reason for " + entry.getKey()).isNotBlank();
        }
    }

    /** Every node a learning step of the cascade can name, with what names it. */
    static Map<String, String> taughtNodes() {
        var nodes = new TreeMap<String, String>();
        for (var strategy : EmotionRegulationStrategy.values()) {
            nodes.merge(EmotionRegulationTickParticipant.taughtNode(strategy.name()), "regulation " + strategy,
                        (a, b) -> a + ", " + b);
        }
        for (var strategy : CopingStrategy.values()) {
            nodes.merge(EmotionRegulationTickParticipant.taughtNode(EmotionRegulationTickParticipant.copingActionName(strategy)),
                        "coping " + strategy, (a, b) -> a + ", " + b);
        }
        return nodes;
    }

    /** Taught nodes that fail the rule, with why. */
    private static Map<String, String> nodesThatCannotLearn() {
        Set<String> reachable = reachableFromInputs();
        var incoming = new HashMap<String, List<CapsConnection>>();
        for (CapsConnection c : TOPOLOGY.connections()) {
            incoming.computeIfAbsent(c.to(), k -> new ArrayList<>()).add(c);
        }
        var failing = new TreeMap<String, String>();
        taughtNodes().forEach((node, taughtBy) -> {
            CapsNode n = TOPOLOGY.nodes().get(node);
            if (n == null) {
                failing.put(node, taughtBy + ": not a node of the topology");
            } else if (n.type() != NodeType.OUTPUT) {
                failing.put(node, taughtBy + ": not an output node");
            } else if (incoming.getOrDefault(node, List.of()).isEmpty()) {
                failing.put(node, taughtBy + ": no incoming connection");
            } else if (incoming.get(node).stream().noneMatch(c -> reachable.contains(c.from()))) {
                failing.put(node, taughtBy + ": no source that an input node reaches, sources "
                                  + incoming.get(node).stream().map(CapsConnection::from).toList());
            }
        });
        return failing;
    }

    /** Input nodes, and every node an input node reaches through connections of non-zero weight. */
    private static Set<String> reachableFromInputs() {
        var outgoing = new HashMap<String, List<CapsConnection>>();
        for (CapsConnection c : TOPOLOGY.connections()) {
            if (c.defaultWeight() != 0.0) {outgoing.computeIfAbsent(c.from(), k -> new ArrayList<>()).add(c);}
        }
        var seen = new TreeSet<String>();
        var queue = new ArrayDeque<String>();
        for (CapsNode n : TOPOLOGY.nodes().values()) {
            if (n.type() == NodeType.INPUT) {
                seen.add(n.id());
                queue.add(n.id());
            }
        }
        while (!queue.isEmpty()) {
            for (CapsConnection c : outgoing.getOrDefault(queue.poll(), List.of())) {
                if (seen.add(c.to())) {queue.add(c.to());}
            }
        }
        return seen;
    }

    // --- what a learning step is handed, on both paths ----------------------------------------------

    /** One learning step: what it taught, what it was handed, the situation inputs of its tick, and the weights it moved. */
    record Episode(int step, String node, WeightUpdateContext context, Map<String, Double> situationInputs,
                   Set<String> movedInto) {}

    /** The default engine, recording every learning step it is asked for. */
    static final class RecordingEngine extends VolatileCapsEngine {
        final List<WeightUpdateContext> asked = new ArrayList<>();

        @Override
        public AgentCapsState updateWeights(AgentCapsState state, WeightUpdateContext context) {
            asked.add(context);
            return super.updateWeights(state, context);
        }
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void copingAndRegulationTeachFromTheSameContext(FlowHost.Path path) {
        var episodes = episodes(path, 8);
        var regulationNodes = new TreeSet<String>();
        for (var s : EmotionRegulationStrategy.values()) {regulationNodes.add(EmotionRegulationTickParticipant.taughtNode(s.name()));}

        assertThat(episodes).as("premise: ordinary regulation taught CAPS in this stream")
                            .anyMatch(e -> regulationNodes.contains(e.node()));
        assertThat(episodes).as("premise: a coping episode taught CAPS in this stream")
                            .anyMatch(e -> !regulationNodes.contains(e.node()));

        for (var e : episodes) {
            String what = (regulationNodes.contains(e.node()) ? "regulation" : "coping") + " episode at step " + e.step()
                          + " teaching " + e.node();
            assertThat(e.context().inputActivations().keySet())
                    .as(what + ": handed the settled activation of every node, not the situation inputs alone")
                    .isEqualTo(TOPOLOGY.nodes().keySet());
            for (CapsNode n : TOPOLOGY.nodes().values()) {
                if (n.type() != NodeType.INPUT) {continue;}
                assertThat(e.context().inputActivations().get(n.id()))
                        .as(what + ": input " + n.id() + " as the tick's settlement had it")
                        .isEqualTo(e.situationInputs().getOrDefault(n.id(), 0.0));
            }
            assertThat(e.movedInto()).as(what + ": the only weights that move lead into the taught node")
                                     .isSubsetOf(Set.of(e.node()));
        }
    }

    private static List<Episode> episodes(FlowHost.Path path, int steps) {
        var engine = new RecordingEngine();
        var h = new FlowHost(path, CognitionConfig.all(), false, host -> host.beans.put(CapsEngine.class, engine), f -> {});
        var episodes = new ArrayList<Episode>();
        for (int i = 0; i < steps; i++) {
            int askedBefore = engine.asked.size();
            int journalBefore = h.journal.entries().size();
            var before = engine.loadState(TENANT, AVA);
            h.step(AVA, Duration.ofMinutes(1), "aversive", INSULT + " " + i, "mara");
            var after = engine.loadState(TENANT, AVA);
            Map<String, Double> inputs = null;
            for (var entry : h.journal.entries().subList(journalBefore, h.journal.entries().size())) {
                if (entry instanceof CognitiveEntry.CapsSettled s && s.agentId().equals(AVA)) {inputs = s.inputActivations();}
            }
            for (var context : engine.asked.subList(askedBefore, engine.asked.size())) {
                assertThat(context.targets()).as("a learning step of the cascade teaches one node").hasSize(1);
                assertThat(inputs).as("the tick that learned also settled").isNotNull();
                episodes.add(new Episode(i, context.targets().keySet().iterator().next(), context, inputs,
                                         movedInto(before, after)));
            }
        }
        return episodes;
    }

    /** The nodes whose incoming weights differ between two states; empty when the agent had no state before. */
    private static Set<String> movedInto(AgentCapsState before, AgentCapsState after) {
        var moved = new TreeSet<String>();
        if (before == null || after == null) {return moved;}
        for (CapsConnection c : TOPOLOGY.connections()) {
            ConnectionWeight a = before.weights().get(c.id());
            ConnectionWeight b = after.weights().get(c.id());
            if (a == null ? b != null : !a.equals(b)) {moved.add(c.to());}
        }
        return moved;
    }
}
