package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.TeachingSignals;
import io.casehub.neocortex.caps.WeightUpdateContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Learning must be driven by what actually occurred at each target node (a per-target
 * teaching signal), not by one global good/bad value applied to every node. These tests pin
 * the properties that follow from Rescorla-Wagner error-driven learning.
 */
class CapsTeachingSignalTest {

    private static final String THREAT_TO_BIS = "social_threat__BIS_activation";
    private static final String THREAT_TO_SENSITIVITY = "physical_threat__threat_sensitivity";
    private static final String REWARD_TO_RE = "reward__reinforcement_expectation";
    private static final String AVERSIVE_REMOVAL_TO_RE = "aversive_removal__reinforcement_expectation";

    private CapsTopology topology;
    private CapsWeightUpdater updater;
    private CapsSettler settler;

    @BeforeEach
    void setUp() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        updater = new CapsWeightUpdater(topology);
        settler = new CapsSettler(topology);
    }

    private AgentCapsState freshState() {
        Map<String, ConnectionWeight> weights = new HashMap<>();
        for (var c : topology.connections()) {
            weights.put(c.id(), new ConnectionWeight(c.defaultWeight(), 1.0));
        }
        return new AgentCapsState("agent", "tenant", 0, Map.copyOf(weights), Map.of());
    }

    private double weight(AgentCapsState state, String connectionId) {
        return state.weights().get(connectionId).excitatory();
    }

    private double settled(AgentCapsState state, Map<String, Double> inputs, String node) {
        return settler.settle(state, inputs).activations().get(node);
    }

    private AgentCapsState learn(AgentCapsState state, Map<String, Double> inputs,
                                 Map<String, Double> targets, int repetitions) {
        AgentCapsState s = state;
        for (int i = 0; i < repetitions; i++) {
            var activations = settler.settle(s, inputs).activations();
            s = updater.update(s, WeightUpdateContext.forTargets(activations, targets, 0.5, 1.0, "continuous", 1.0));
        }
        return s;
    }

    @Test
    void repeatedFearUnderThreatStrengthensTheThreatResponse() {
        var inputs = Map.of("social_threat", 1.0);
        var state = freshState();
        double bisBefore = settled(state, inputs, "BIS_activation");

        // The agent was afraid: the inhibition system was strongly engaged in this situation.
        var learned = learn(state, inputs, Map.of("BIS_activation", 0.9), 30);

        assertThat(weight(learned, THREAT_TO_BIS))
                .as("the cue that was present must predict the inhibition response more strongly")
                .isGreaterThan(weight(state, THREAT_TO_BIS));
        assertThat(settled(learned, inputs, "BIS_activation"))
                .as("fear must not extinguish threat sensitivity")
                .isGreaterThan(bisBefore);
    }

    @Test
    void learningConvergesOnTheTargetActivation() {
        // 0.7 sits inside the range where the distortion gate on affect nodes opens. With a
        // step gate it was unreachable by any weight (activation jumped from about 0.6 to 0.8);
        // with a smooth gate every value in between is reachable.
        var inputs = Map.of("social_threat", 1.0);
        for (double target : new double[]{0.5, 0.7, 0.9}) {
            var learned = learn(freshState(), inputs, Map.of("BIS_activation", target), 300);
            assertThat(settled(learned, inputs, "BIS_activation")).as("target %s", target).isCloseTo(target, within(0.05));
        }
    }

    @Test
    void nodesWithoutATeachingSignalAreNotChanged() {
        var inputs = Map.of("social_threat", 1.0, "physical_threat", 1.0);
        var state = freshState();
        var learned = learn(state, inputs, Map.of("BIS_activation", 0.9), 20);

        assertThat(weight(learned, THREAT_TO_SENSITIVITY))
                .as("threat_sensitivity had no target, so its incoming weights must not move")
                .isEqualTo(weight(state, THREAT_TO_SENSITIVITY));
        long changed = topology.connections().stream()
                .filter(c -> !c.to().equals("BIS_activation"))
                .filter(c -> weight(learned, c.id()) != weight(state, c.id()))
                .count();
        assertThat(changed).isZero();
    }

    @Test
    void absentCuesAreNotCredited() {
        var inputs = Map.of("social_threat", 1.0);
        var state = freshState();
        var learned = learn(state, inputs, Map.of("BIS_activation", 0.9), 20);

        assertThat(weight(learned, "exclusion__BIS_activation"))
                .as("exclusion was not present in the situation")
                .isEqualTo(weight(state, "exclusion__BIS_activation"));
    }

    @Test
    void aCueThatAddsNoInformationIsBlocked() {
        // Kamin blocking: once A fully predicts the outcome, pairing A+B with the same
        // outcome teaches almost nothing about B.
        var target = Map.of(TeachingSignals.REINFORCEMENT_EXPECTATION, 0.8);
        var pretrained = learn(freshState(), Map.of("reward", 1.0), target, 200);
        double bBefore = weight(pretrained, AVERSIVE_REMOVAL_TO_RE);

        var compound = Map.of("reward", 1.0, "aversive_removal", 1.0);
        // First compound trial over-predicts (B has its default weight), so the outcome is
        // set to what A+B already predict: no surprise, therefore no learning about B.
        double predicted = settled(pretrained, compound, TeachingSignals.REINFORCEMENT_EXPECTATION);
        var blocked = learn(pretrained, compound,
                Map.of(TeachingSignals.REINFORCEMENT_EXPECTATION, predicted), 30);

        assertThat(weight(blocked, AVERSIVE_REMOVAL_TO_RE)).isCloseTo(bBefore, within(0.02));

        // Control: the same outcome with B alone, never pre-trained, does move B.
        var control = learn(freshState(), Map.of("aversive_removal", 1.0),
                Map.of(TeachingSignals.REINFORCEMENT_EXPECTATION, predicted), 30);
        assertThat(Math.abs(weight(control, AVERSIVE_REMOVAL_TO_RE) - weight(freshState(), AVERSIVE_REMOVAL_TO_RE)))
                .isGreaterThan(0.1);
    }

    @Test
    void anOutcomeThatStopsOccurringExtinguishesWithoutInverting() {
        var inputs = Map.of("reward", 1.0);
        var acquired = learn(freshState(), inputs, Map.of(TeachingSignals.REINFORCEMENT_EXPECTATION, 0.8), 200);
        var extinguished = learn(acquired, inputs, Map.of(TeachingSignals.REINFORCEMENT_EXPECTATION, 0.0), 400);

        assertThat(weight(extinguished, REWARD_TO_RE)).isLessThan(weight(acquired, REWARD_TO_RE));
        assertThat(weight(extinguished, REWARD_TO_RE))
                .as("extinction returns the weight toward zero; it must not drive it negative")
                .isGreaterThan(-0.05);
    }

    @Test
    void aggressiveLearningSettingsStayBounded() {
        var inputs = Map.of("social_threat", 1.0, "exclusion", 1.0, "failure", 1.0, "punishment", 1.0);
        Map<String, ConnectionWeight> weights = new HashMap<>();
        for (var c : topology.connections()) {
            weights.put(c.id(), new ConnectionWeight(c.defaultWeight(), 0.1));   // minimum precision
        }
        AgentCapsState state = new AgentCapsState("agent", "tenant", 0, Map.copyOf(weights), Map.of());
        double previousError = Double.MAX_VALUE;
        for (int i = 0; i < 50; i++) {
            var activations = settler.settle(state, inputs).activations();
            state = updater.update(state, WeightUpdateContext.forTargets(
                    activations, Map.of("BIS_activation", 0.6), 1.0, 10.0, "variable_ratio", 1.0));
            double error = Math.abs(0.6 - settled(state, inputs, "BIS_activation"));
            assertThat(error).as("error must not grow (trial %d)", i).isLessThanOrEqualTo(previousError + 1e-6);
            previousError = error;
        }
        for (var w : state.weights().values()) {
            assertThat(Math.abs(w.excitatory())).isLessThanOrEqualTo(2.0);
        }
    }

    @Test
    void aNegativeOutcomeDoesNotInvertThreatPathways() {
        // The outcome-only form (no explicit targets) is what callers use when all they know
        // is how the episode turned out. A bad outcome must make the agent more wary of the
        // cues that were present, never less.
        var inputs = Map.of("social_threat", 1.0);
        var state = freshState();
        double bisBefore = settled(state, inputs, "BIS_activation");
        AgentCapsState s = state;
        for (int i = 0; i < 30; i++) {
            var activations = settler.settle(s, inputs).activations();
            s = updater.update(s, new WeightUpdateContext(activations, 0.8, -1.0, 1.0, "continuous", 1.0));
        }
        assertThat(weight(s, THREAT_TO_BIS)).isGreaterThan(0.0).isGreaterThanOrEqualTo(weight(state, THREAT_TO_BIS));
        assertThat(settled(s, inputs, "BIS_activation")).isGreaterThanOrEqualTo(bisBefore);
    }

    @Test
    void aGoodOutcomeUnderThreatReducesWariness() {
        // Safety learning: the feared cue was present and things went well.
        var inputs = Map.of("social_threat", 1.0);
        var state = freshState();
        AgentCapsState s = state;
        for (int i = 0; i < 30; i++) {
            var activations = settler.settle(s, inputs).activations();
            s = updater.update(s, new WeightUpdateContext(activations, 0.8, 1.0, 1.0, "continuous", 1.0));
        }
        assertThat(weight(s, THREAT_TO_BIS)).isLessThan(weight(state, THREAT_TO_BIS));
        assertThat(weight(s, THREAT_TO_BIS)).isGreaterThan(-0.05);
    }

    @Test
    void aNeutralOutcomeTeachesNothing() {
        var inputs = Map.of("social_threat", 1.0, "reward", 1.0);
        var state = freshState();
        var activations = settler.settle(state, inputs).activations();
        var after = updater.update(state, new WeightUpdateContext(activations, 0.8, 0.0, 1.0, "continuous", 1.0));

        assertThat(after.weights()).isEqualTo(state.weights());
    }

    @Test
    void unknownTargetNodesAreIgnored() {
        var inputs = Map.of("social_threat", 1.0);
        var state = freshState();
        var activations = settler.settle(state, inputs).activations();
        var after = updater.update(state, WeightUpdateContext.forTargets(
                activations, Map.of("no_such_node", 1.0), 0.5, 1.0, "continuous", 1.0));

        assertThat(after.weights()).isEqualTo(state.weights());
    }
}
