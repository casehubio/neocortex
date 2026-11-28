package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsConnection;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.CompetitionGroup;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.caps.DistortionDefinition;
import io.casehub.neocortex.caps.DistortionEffect;
import io.casehub.neocortex.caps.NodeRange;
import io.casehub.neocortex.caps.NodeState;
import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.caps.SettlingResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Settles a CAPS network to a stable activation pattern for one situation.
 *
 * <p>Each non-input node {@code i} is updated synchronously from the previous state:
 * <pre>
 *   net_i = (1 + r_i) D_i(sum_j w_ji a_j)            distorted appraisal input, scaled by
 *                                                    chronic accessibility r_i
 *         - sum_g beta_g sum_{k in g, k != i} [a_k]+ lateral inhibition from competitors
 *         + sum_g gamma_g beta_g sum_{k<l in g} [a_k]+[a_l]+   response conflict (targets only)
 *   a_i  <- d a_i + (1 - d) f(net_i - theta_i)
 * </pre>
 * with {@code f} = tanh (bipolar) or rectified tanh (unipolar) (Rumelhart, Hinton &amp; McClelland
 * 1986) and damping {@code d} (Hopfield 1984). Lateral inhibition among incompatible responses is
 * the competition of interactive-activation models (McClelland &amp; Rumelhart 1981); only active
 * units inhibit. Response conflict is the co-activation energy of Botvinick et al. (2001); feeding
 * it to the behavioural inhibition system follows Gray &amp; McNaughton (2000), where the BIS is the
 * detector of goal conflict.
 *
 * <p>{@link NodeState#restingActivation()} is applied as chronic accessibility: how readily a unit
 * responds to its inputs (Higgins, King &amp; Mavin 1982; Mischel &amp; Shoda 1995), so a node with
 * positive accessibility is driven harder by the same situation and wins competitions more often,
 * while zero input still gives zero activation. Gray's reinforcement sensitivity theory likewise
 * treats traits as system sensitivities rather than tonic activity. Expressing accessibility as an
 * input gain of {@code 1 + r} is a design choice; the cited work does not fix the functional form.
 *
 * <p>Reported attractor strength is the activation attributable to the situation: settled
 * activation minus the activation the same agent settles to with no input.
 */
public class CapsSettler {

    /** Window jitter, in multiples of epsilon, accepted as convergence. */
    private static final double WINDOW_TOLERANCE = 10.0;

    private final CapsTopology       topology;
    private final CapsSettlingConfig config;
    private final Map<String, List<CapsConnection>> incomingByNode = new HashMap<>();
    /** For each output node, the groups it competes in. */
    private final Map<String, List<CompetitionGroup>> groupsByMember = new HashMap<>();
    /** For each conflict target, the groups whose conflict it receives. */
    private final Map<String, List<CompetitionGroup>> groupsByTarget = new HashMap<>();

    public CapsSettler(CapsTopology topology) {
        this(topology, CapsSettlingConfig.defaults());
    }

    public CapsSettler(CapsTopology topology, CapsSettlingConfig config) {
        this.topology = topology;
        this.config   = config;
        for (CapsConnection conn : topology.connections()) {
            incomingByNode.computeIfAbsent(conn.to(), k -> new ArrayList<>()).add(conn);
        }
        for (CompetitionGroup g : topology.competitionGroups()) {
            for (String m : g.members()) {
                groupsByMember.computeIfAbsent(m, k -> new ArrayList<>()).add(g);
            }
            if (g.conflictTarget() != null && g.conflictGain() != 0.0) {
                groupsByTarget.computeIfAbsent(g.conflictTarget(), k -> new ArrayList<>()).add(g);
            }
        }
    }

    public SettlingResult settle(AgentCapsState state,
                                 Map<String, Double> inputActivations) {
        Run run = run(state, inputActivations);
        boolean anyInput = inputActivations.values().stream().anyMatch(v -> v != null && v != 0.0);
        Map<String, Double> baseline = anyInput ? run(state, Map.of()).activations : run.activations;
        return buildResult(run, baseline, state);
    }

    /**
     * Response conflict of a competition group: {@code beta * sum_{i<j} [a_i]+ [a_j]+}
     * (Botvinick et al. 2001).
     */
    public static double conflict(CompetitionGroup group, Map<String, Double> activations) {
        double sum = 0.0;
        double sumSq = 0.0;
        for (String m : group.members()) {
            double a = Math.max(0.0, activations.getOrDefault(m, 0.0));
            sum += a;
            sumSq += a * a;
        }
        return group.inhibition() * 0.5 * (sum * sum - sumSq);
    }

    private record Run(Map<String, Double> activations, Map<String, Double> peaks,
                       int iterations, ConvergenceType convergence) {}

    private Run run(AgentCapsState state, Map<String, Double> inputActivations) {
        var                 params      = topology.weightUpdate();
        Map<String, Double> activations = new HashMap<>();

        for (var entry : topology.nodes().entrySet()) {
            CapsNode node = entry.getValue();
            if (node.type() == NodeType.INPUT) {
                activations.put(node.id(),
                                inputActivations.getOrDefault(node.id(), 0.0));
            } else {
                activations.put(node.id(), 0.0);
            }
        }

        Map<String, Double>       prevPrev   = null;
        List<Map<String, Double>> lastTen    = new ArrayList<>();
        int                       iterations = 0;

        for (int iter = 0; iter < params.maxIterations(); iter++) {
            iterations = iter + 1;
            Map<String, Double> newActivations = new HashMap<>(activations);

            for (var entry : topology.nodes().entrySet()) {
                CapsNode node = entry.getValue();
                if (node.type() == NodeType.INPUT) {continue;}

                List<CapsConnection> incoming = incomingByNode
                                                        .getOrDefault(node.id(), List.of());
                double netInput = 0.0;
                for (CapsConnection conn : incoming) {
                    ConnectionWeight cw = state.weights()
                                               .getOrDefault(conn.id(),
                                                             new ConnectionWeight(conn.defaultWeight(), 1.0));
                    double sourceActivation = activations
                                                      .getOrDefault(conn.from(), 0.0);
                    netInput += sourceActivation * cw.effectiveWeight();
                }

                netInput = applyDistortions(node, activations.get(node.id()),
                                            netInput, state);

                NodeState ns = state.nodeStates()
                                    .getOrDefault(node.id(), NodeState.DEFAULT);
                netInput *= 1.0 + ns.restingActivation();
                netInput -= lateralInhibition(node.id(), activations);
                netInput += conflictInput(node.id(), activations);

                // Activation functions — Rumelhart, Hinton & Williams (1986) PDP; tanh=bipolar, rectified tanh=unipolar
                double rawAct;
                if (node.range() == NodeRange.BIPOLAR) {
                    rawAct = Math.tanh(netInput - ns.activationThreshold());
                } else {
                    rawAct = Math.max(0.0, Math.tanh(netInput - ns.activationThreshold()));
                }

                double clampedAct = switch (node.range()) {
                    case BIPOLAR -> Math.max(-1.0, Math.min(1.0, rawAct));
                    case UNIPOLAR -> Math.max(0.0, Math.min(1.0, rawAct));
                };

                // Momentum damping — Hopfield (1984): blend with previous to suppress multi-cycle oscillation
                double oldAct = activations.getOrDefault(node.id(), 0.0);
                double newAct = config.dampingFactor() * oldAct + (1.0 - config.dampingFactor()) * clampedAct;

                newActivations.put(node.id(), newAct);
            }

            double maxDelta = 0.0;
            for (var entry : topology.nodes().entrySet()) {
                if (entry.getValue().type() == NodeType.INPUT) {continue;}
                double delta = Math.abs(
                        newActivations.get(entry.getKey()) -
                        activations.get(entry.getKey()));
                maxDelta = Math.max(maxDelta, delta);
            }

            // Two-cycle oscillation detection with mean extraction — Hopfield (1982) attractor dynamics
            if (prevPrev != null && maxDelta >= params.epsilon()) {
                double osc = 0.0;
                for (var entry : topology.nodes().entrySet()) {
                    if (entry.getValue().type() == NodeType.INPUT) {continue;}
                    osc = Math.max(osc, Math.abs(
                            newActivations.get(entry.getKey()) -
                            prevPrev.get(entry.getKey())));
                }
                if (osc < params.epsilon()) {
                    Map<String, Double> averaged = new HashMap<>(newActivations);
                    for (var entry : topology.nodes().entrySet()) {
                        if (entry.getValue().type() == NodeType.INPUT) {continue;}
                        String key = entry.getKey();
                        averaged.put(key, (newActivations.get(key) + activations.get(key)) / 2.0);
                    }
                    return new Run(averaged, null, iterations, ConvergenceType.OSCILLATION);
                }
            }

            prevPrev    = activations;
            activations = newActivations;

            if (lastTen.size() >= 10) {lastTen.removeFirst();}
            lastTen.add(Map.copyOf(activations));

            if (maxDelta < params.epsilon()) {
                return new Run(activations, null, iterations, ConvergenceType.CONVERGED);
            }

            // Wider oscillation detection — average last N states when they jitter around a fixed
            // point. The tolerance is on the standard deviation (10 epsilon), not the variance: a
            // variance bound of 10 epsilon allowed a still-drifting state (std 0.1) to be reported.
            if (iterations >= 20 && lastTen.size() >= 5) {
                double windowMaxVar = windowMaxVariance(lastTen, topology);
                if (windowMaxVar < WINDOW_TOLERANCE * WINDOW_TOLERANCE * params.epsilon() * params.epsilon()) {
                    return new Run(averageStates(lastTen, topology), null, iterations, ConvergenceType.CONVERGED);
                }
            }
        }

        // MAX_ITERATIONS fallback — if window variance is still small, treat as converged
        if (lastTen.size() >= 5) {
            double finalVar = windowMaxVariance(lastTen, topology);
            if (finalVar < WINDOW_TOLERANCE * WINDOW_TOLERANCE * params.epsilon() * params.epsilon()) {
                return new Run(averageStates(lastTen, topology), null, iterations, ConvergenceType.CONVERGED);
            }
        }

        // Multi-cycle oscillation detection — Mischel & Shoda (1995): oscillation
        // between competing behavioral tendencies IS a meaningful cognitive state.
        // When output nodes show significant amplitude variation in the window,
        // the network is oscillating rather than stuck. Extract attractors from
        // peak activations to capture what the network activates during each phase.
        if (lastTen.size() >= 2) {
            double outputAmplitude = maxOutputAmplitude(lastTen, topology);
            if (outputAmplitude > params.epsilon() * 10.0) {
                return new Run(averageStates(lastTen, topology), peakOutputActivations(lastTen, topology),
                               iterations, ConvergenceType.OSCILLATION);
            }
        }

        return new Run(averageStates(lastTen, topology), null, iterations, ConvergenceType.MAX_ITERATIONS);
    }

    private double lateralInhibition(String nodeId, Map<String, Double> activations) {
        List<CompetitionGroup> groups = groupsByMember.get(nodeId);
        if (groups == null) {return 0.0;}
        double inhibition = 0.0;
        for (CompetitionGroup g : groups) {
            double others = 0.0;
            for (String m : g.members()) {
                if (!m.equals(nodeId)) {
                    others += Math.max(0.0, activations.getOrDefault(m, 0.0));
                }
            }
            inhibition += g.inhibition() * others;
        }
        return inhibition;
    }

    private double conflictInput(String nodeId, Map<String, Double> activations) {
        List<CompetitionGroup> groups = groupsByTarget.get(nodeId);
        if (groups == null) {return 0.0;}
        double input = 0.0;
        for (CompetitionGroup g : groups) {
            input += g.conflictGain() * conflict(g, activations);
        }
        return input;
    }

    /**
     * Cognitive distortions (Beck 1976) amplify or attenuate a node's input once its activation is
     * extreme. Each distortion opens through a smooth gate that is closed at its effective threshold
     * and fully open {@link CapsSettlingConfig#distortionGateWidth()} above it, so below threshold
     * nothing changes and settled activation is a continuous function of input. The gate shape and
     * width are a design choice, not a published value.
     */
    private double applyDistortions(CapsNode node, double currentActivation,
                                    double netInput, AgentCapsState state) {
        double compoundMultiplier = 1.0;
        double additiveTotal      = 0.0;
        double magnitude          = Math.abs(currentActivation);

        for (DistortionDefinition dist : topology.distortions()) {
            if (!dist.targetCategories().contains(node.category())) {continue;}

            double effectiveThreshold = dist.baseThreshold() * (
                    1.0 - dist.negativeWeight() * Math.max(0, -currentActivation)
                    - dist.positiveWeight() * Math.max(0, currentActivation));
            effectiveThreshold = Math.max(config.minEffectiveDistortionThreshold(), effectiveThreshold);

            double gate = smoothstep((magnitude - effectiveThreshold) / config.distortionGateWidth());
            if (gate == 0.0) {continue;}

            double t = (magnitude - effectiveThreshold) / (1.0 - effectiveThreshold);
            t = Math.max(0, Math.min(1, t));
            double mult = dist.multiplierMin() + t * (dist.multiplierMax() - dist.multiplierMin());

            if (dist.effect() == DistortionEffect.MULTIPLICATIVE) {
                compoundMultiplier *= 1.0 + gate * (mult - 1.0);
            } else {
                additiveTotal += gate * mult * Math.signum(currentActivation);
            }
        }

        var cap = topology.weightUpdate().compoundDistortionCap();
        compoundMultiplier = Math.max(cap[0], Math.min(cap[1], compoundMultiplier));

        double result = netInput * compoundMultiplier + additiveTotal;
        var    wCap   = topology.weightUpdate().effectiveWeightCap();
        return Math.max(wCap[0], Math.min(wCap[1], result));
    }

    /** Cubic smoothstep: 0 for x <= 0, 1 for x >= 1, C1-continuous and monotone in between. */
    private static double smoothstep(double x) {
        if (x <= 0.0) {return 0.0;}
        if (x >= 1.0) {return 1.0;}
        return x * x * (3.0 - 2.0 * x);
    }

    private SettlingResult buildResult(Run run, Map<String, Double> baseline,
                                       AgentCapsState agentState) {
        Map<String, Double> primaryState = run.activations;
        double  saturationRatio = computeSaturation(primaryState);
        boolean highSat         = saturationRatio > topology.weightUpdate().saturationWarningThreshold();

        List<CapsAttractor> attractors      = new ArrayList<>();
        Map<String, Double> attractorSource = run.peaks != null ? run.peaks : primaryState;
        for (var entry : topology.nodes().entrySet()) {
            CapsNode node = entry.getValue();
            if (node.type() != NodeType.OUTPUT) {continue;}
            double situational = attractorSource.getOrDefault(node.id(), 0.0)
                                 - baseline.getOrDefault(node.id(), 0.0);
            if (situational > config.attractorStrengthMargin()) {
                attractors.add(new CapsAttractor(node.category(), node.id(), Math.min(1.0, situational),
                                                 highSat, agentState.generation()));
            }
        }

        return new SettlingResult(primaryState, run.iterations,
                                  run.convergence, saturationRatio, List.copyOf(attractors));
    }

    private double computeSaturation(Map<String, Double> activations) {
        long mediating = topology.nodes().values().stream()
                                 .filter(n -> n.type() == NodeType.MEDIATING).count();
        if (mediating == 0) {return 0;}
        long saturated = topology.nodes().values().stream()
                                 .filter(n -> n.type() == NodeType.MEDIATING)
                                 .filter(n -> Math.abs(activations.getOrDefault(n.id(), 0.0)) > config.saturationActivationThreshold())
                                 .count();
        return (double) saturated / mediating;
    }

    private static double windowMaxVariance(List<Map<String, Double>> states, CapsTopology topo) {
        double maxVar = 0.0;
        for (var entry : topo.nodes().entrySet()) {
            if (entry.getValue().type() == NodeType.INPUT) continue;
            String nodeId = entry.getKey();
            double sum = 0, sumSq = 0;
            int n = states.size();
            for (var s : states) {
                double v = s.getOrDefault(nodeId, 0.0);
                sum += v;
                sumSq += v * v;
            }
            double mean = sum / n;
            double var = Math.max(0, sumSq / n - mean * mean);
            maxVar = Math.max(maxVar, var);
        }
        return maxVar;
    }

    private static Map<String, Double> averageStates(List<Map<String, Double>> states, CapsTopology topo) {
        Map<String, Double> averaged = new HashMap<>();
        int n = states.size();
        for (var entry : topo.nodes().entrySet()) {
            String nodeId = entry.getKey();
            if (entry.getValue().type() == NodeType.INPUT) {
                averaged.put(nodeId, states.getLast().getOrDefault(nodeId, 0.0));
            } else {
                double sum = 0;
                for (var s : states) sum += s.getOrDefault(nodeId, 0.0);
                averaged.put(nodeId, sum / n);
            }
        }
        return averaged;
    }

    private static double maxOutputAmplitude(List<Map<String, Double>> states, CapsTopology topo) {
        double maxAmp = 0.0;
        for (var entry : topo.nodes().entrySet()) {
            if (entry.getValue().type() != NodeType.OUTPUT) {continue;}
            String nodeId = entry.getKey();
            double min    = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            for (var s : states) {
                double v = s.getOrDefault(nodeId, 0.0);
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
            maxAmp = Math.max(maxAmp, max - min);
        }
        return maxAmp;
    }

    private static Map<String, Double> peakOutputActivations(List<Map<String, Double>> states, CapsTopology topo) {
        Map<String, Double> peaks = new HashMap<>();
        for (var entry : topo.nodes().entrySet()) {
            if (entry.getValue().type() != NodeType.OUTPUT) {continue;}
            String nodeId = entry.getKey();
            double max    = -Double.MAX_VALUE;
            for (var s : states) {
                max = Math.max(max, s.getOrDefault(nodeId, 0.0));
            }
            peaks.put(nodeId, max);
        }
        return peaks;
    }


}
