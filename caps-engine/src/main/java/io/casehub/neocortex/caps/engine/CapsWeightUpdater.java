package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsConnection;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.NodeRange;
import io.casehub.neocortex.caps.NodeState;
import io.casehub.neocortex.caps.TeachingSignals;
import io.casehub.neocortex.caps.WeightProvenance;
import io.casehub.neocortex.caps.WeightUpdateContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CapsWeightUpdater {

    private final CapsTopology           topology;
    private final CapsWeightUpdateConfig config;
    private final Map<String, List<CapsConnection>> incomingByTarget;

    public CapsWeightUpdater(CapsTopology topology) {
        this(topology, CapsWeightUpdateConfig.defaults());
    }

    public CapsWeightUpdater(CapsTopology topology, CapsWeightUpdateConfig config) {
        this.topology = topology;
        this.config   = config;
        this.incomingByTarget = topology.connections().stream()
                                        .collect(Collectors.groupingBy(CapsConnection::to));
    }

    /**
     * Activations beyond this magnitude are treated as saturated, for the teaching value and the
     * observed activation alike, so the inverse activation stays finite and a node already at
     * saturation is not pushed back by a teaching value that is also at saturation.
     */
    private static final double MAX_TARGET_MAGNITUDE = 0.95;
    private static final double MAX_OBSERVED_MAGNITUDE = MAX_TARGET_MAGNITUDE;
    private static final double ACTIVE_SOURCE_FLOOR = 0.01;

    /**
     * Applies one learning episode.
     *
     * <p>For each node {@code j} that has a teaching value {@code t_j}, with active sources
     * {@code i} (activation {@code a_i}):
     * <pre>
     *   V_j      = net input node j received             (from its settled activation when
     *                                                    supplied, else sum_i w_ij * a_i)
     *   lambda_j = atanh(t_j) + threshold_j              the net input that yields t_j
     *   delta_j  = lambda_j - V_j                        prediction error (shared by all cues)
     *   w_ij    += eta_i * a_i * delta_j / max(1, sum_i a_i^2)
     * </pre>
     * This is Rescorla &amp; Wagner's (1972) rule with an outcome-specific asymptote: the error is
     * shared by all cues present, so a cue that adds no information is blocked, and an outcome
     * that stops occurring extinguishes its predictors toward zero. Only sources that were
     * active are credited, and nodes without a teaching value do not learn.
     *
     * <p>{@code eta_i} is the base rate (salience, capacity, outcome intensity, schedule)
     * divided by the connection's precision, capped at 1. Dividing by the summed squared
     * activation (normalised least-mean-squares) keeps the update stable for any number of
     * active cues.
     *
     * <p>Precision is the inverse of Pearce &amp; Hall's (1980) associability, in a simplified
     * step form: it grows when the outcome was predicted and shrinks when it was surprising,
     * so surprising connections learn faster.
     */
    public AgentCapsState update(AgentCapsState state, WeightUpdateContext context) {
        Map<String, Double> targets = context.targets().isEmpty()
                                      ? TeachingSignals.fromOutcome(context.outcomeValence())
                                      : context.targets();
        if (targets.isEmpty()) {
            return state;
        }

        var params = topology.weightUpdate();
        double scheduleMod = params.scheduleModifiers()
                                   .getOrDefault(context.reinforcementSchedule(), 1.0);
        double baseAlpha = Math.max(params.alphaMin(),
                                    Math.min(params.alphaMax(),
                                             context.salienceMultiplier() * config.salienceAlphaScaling()));
        baseAlpha *= context.capacityMultiplier();
        double beta = Math.max(params.betaMin(),
                               Math.min(params.betaMax(), context.outcomeIntensity()));

        Map<String, ConnectionWeight> newWeights = new HashMap<>(state.weights());

        for (var target : targets.entrySet()) {
            CapsNode node = topology.nodes().get(target.getKey());
            List<CapsConnection> incoming = incomingByTarget.get(target.getKey());
            if (node == null || incoming == null) {continue;}

            double predicted = 0.0;
            double energy = 0.0;
            for (CapsConnection conn : incoming) {
                double sourceAct = context.inputActivations().getOrDefault(conn.from(), 0.0);
                if (Math.abs(sourceAct) < ACTIVE_SOURCE_FLOOR) {continue;}
                predicted += weightOf(state, conn).effectiveWeight() * sourceAct;
                energy += sourceAct * sourceAct;
            }
            if (energy == 0.0) {continue;}

            double threshold = state.nodeStates().getOrDefault(node.id(), NodeState.DEFAULT).activationThreshold();
            double delivered = deliveredNet(node, context.inputActivations().get(node.id()), predicted, threshold);
            double delta = predictionError(node, target.getValue(), delivered, threshold);
            boolean confirmed = Math.abs(delta) < config.confirmEpsilon();

            for (CapsConnection conn : incoming) {
                double sourceAct = context.inputActivations().getOrDefault(conn.from(), 0.0);
                if (Math.abs(sourceAct) < ACTIVE_SOURCE_FLOOR) {continue;}
                ConnectionWeight cw = weightOf(state, conn);

                double eta = Math.min(1.0, baseAlpha / cw.precision() * beta * scheduleMod);
                double deltaW = eta * sourceAct * delta / Math.max(1.0, energy);
                double newExcitatory = Math.max(-2.0, Math.min(2.0, cw.excitatory() + deltaW));

                double newPrecision = confirmed
                                      ? Math.min(config.maxPrecision(), cw.precision() + config.precisionGrowthRate())
                                      : Math.max(config.minPrecision(),
                                                 cw.precision() * config.precisionDecayFactor());

                newWeights.put(conn.id(), new ConnectionWeight(newExcitatory, newPrecision));
            }
        }

        return new AgentCapsState(state.agentId(), state.tenantId(),
                                  state.generation(), Map.copyOf(newWeights), state.nodeStates());
    }

    /**
     * The net input the node actually received in this episode. When the caller supplies the
     * node's settled activation, that is used (inverted through the activation function), so
     * the error is measured against what the network really produced, including any
     * distortion applied while settling. Otherwise the weighted sum of the present cues is used.
     */
    private static double deliveredNet(CapsNode node, Double settledActivation, double weightedSum, double threshold) {
        if (settledActivation == null) {
            return weightedSum;
        }
        if (node.range() == NodeRange.UNIPOLAR && settledActivation <= 0.0) {
            // Rectified at zero: the activation does not say how far below threshold the node was.
            return Math.min(weightedSum, threshold);
        }
        double o = Math.max(-MAX_OBSERVED_MAGNITUDE, Math.min(MAX_OBSERVED_MAGNITUDE, settledActivation));
        return 0.5 * Math.log((1.0 + o) / (1.0 - o)) + threshold;
    }

    /**
     * Error between the net input that would produce the teaching value and the net input the
     * present cues deliver. A unipolar node is rectified at zero, so when the teaching value
     * is zero any prediction at or below the threshold is already correct.
     */
    private static double predictionError(CapsNode node, double teachingValue, double predicted, double threshold) {
        double t = node.range() == NodeRange.UNIPOLAR
                   ? Math.max(0.0, Math.min(MAX_TARGET_MAGNITUDE, teachingValue))
                   : Math.max(-MAX_TARGET_MAGNITUDE, Math.min(MAX_TARGET_MAGNITUDE, teachingValue));
        if (node.range() == NodeRange.UNIPOLAR && t == 0.0 && predicted <= threshold) {
            return 0.0;
        }
        double desiredNet = 0.5 * Math.log((1.0 + t) / (1.0 - t)) + threshold;
        return desiredNet - predicted;
    }

    private ConnectionWeight weightOf(AgentCapsState state, CapsConnection conn) {
        ConnectionWeight cw = state.weights().get(conn.id());
        return cw != null ? cw : new ConnectionWeight(conn.defaultWeight(), provenancePrecision(conn.provenance()));
    }

    double provenancePrecision(WeightProvenance provenance) {
        return config.provenancePrecision(provenance);
    }
}
