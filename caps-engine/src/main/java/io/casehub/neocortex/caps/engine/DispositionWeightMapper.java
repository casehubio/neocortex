package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsConnection;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.DispositionModifier;
import io.casehub.neocortex.caps.NodeState;
import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.cognitive.index.CopingDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Personality → CAPS weight initialization — Read & Miller (2002) stable social information processing.
 *
 * <p>Modifier keys under {@code disposition_modifiers} are resolved in this order:
 * <ol>
 *   <li>{@code <from>_to_<to>} — scales one connection by id</li>
 *   <li>{@code <tag>_connections} / {@code <tag>_pathways} — scales every connection carrying the tag</li>
 *   <li>{@code <nodeId>_gain} — scales every connection whose target is the node, i.e. how strongly the node
 *       responds to its inputs, without moving its zero point (zero input still gives zero output)</li>
 *   <li>{@code <nodeId>_threshold} — scales the node's activation threshold (see caveat on the handler)</li>
 *   <li>{@code <nodeId>} — scales the connections feeding an OUTPUT node or leaving an INPUT node</li>
 * </ol>
 */
public class DispositionWeightMapper {

    private static final Logger LOG = Logger.getLogger(DispositionWeightMapper.class.getName());
    private static final double DEFAULT_ACTIVATION_THRESHOLD = 0.5;

    private final CapsTopology topology;
    private final Map<String, Set<String>> tagIndex;

    public DispositionWeightMapper(CapsTopology topology) {
        this.topology = topology;
        this.tagIndex = buildTagIndex(topology);
    }

    public AgentCapsState initializeWeights(String tenantId, String agentId,
                                            DispositionAxes disposition) {
        return initializeWeights(tenantId, agentId, disposition, null);
    }

    public AgentCapsState initializeWeights(String tenantId, String agentId,
                                            DispositionAxes disposition,
                                            CopingDefaults copingDefaults) {
        Map<String, ConnectionWeight> weights    = new HashMap<>();
        Map<String, NodeState>        nodeStates = new HashMap<>();

        for (CapsConnection conn : topology.connections()) {
            weights.put(conn.id(), new ConnectionWeight(
                    conn.defaultWeight(),
                    CapsWeightUpdateConfig.defaults().provenancePrecision(conn.provenance())));
        }

        Map<String, String> axes = Map.of(
                "socialOrient", disposition.socialOrient(),
                "ruleFollowing", disposition.ruleFollowing(),
                "riskAppetite", disposition.riskAppetite(),
                "autonomy", disposition.autonomy(),
                "conflictMode", disposition.conflictMode());

        for (var axisEntry : axes.entrySet()) {
            DispositionModifier mod = topology.dispositionModifiers()
                                              .get(axisEntry.getKey());
            if (mod == null) {continue;}

            Map<String, Double> modifiers = mod.valueModifiers()
                                               .getOrDefault(axisEntry.getValue(), Map.of());

            for (var modEntry : modifiers.entrySet()) {
                applyModifier(modEntry.getKey(), modEntry.getValue(),
                              weights, nodeStates);
            }
        }

        var conflicting = detectApproachAvoidanceConflict(disposition);
        if (!conflicting.isEmpty()) {
            LOG.info(() -> "Disposition coherence conflict for " + agentId
                           + ": approach-avoidance tension in " + conflicting
                           + " — skipping output resting activations for conflicting axes");
        }
        setRestingActivations(disposition, nodeStates, conflicting);

        if (copingDefaults != null) {
            setCopingRestingActivations(copingDefaults, nodeStates);
        }

        return new AgentCapsState(agentId, tenantId, 0,
                                  Map.copyOf(weights), Map.copyOf(nodeStates));
    }

    private void applyModifier(String name, double multiplier,
                                Map<String, ConnectionWeight> weights,
                                Map<String, NodeState> nodeStates) {
        if (name.contains("_to_")) {
            String[] parts = name.split("_to_", 2);
            String connId = parts[0] + "__" + parts[1];
            if (weights.containsKey(connId)) {
                multiplyWeight(connId, multiplier, weights);
                return;
            }
        }

        if (name.endsWith("_connections") || name.endsWith("_pathways")) {
            String tag = name.replaceAll("_(connections|pathways)$", "")
                .toLowerCase();
            Set<String> connIds = tagIndex.getOrDefault(tag, Set.of());
            if (!connIds.isEmpty()) {
                for (String connId : connIds) {
                    multiplyWeight(connId, multiplier, weights);
                }
                return;
            }
        }

        if (name.endsWith("_gain")) {
            String nodeId = name.substring(0, name.length() - "_gain".length());
            if (topology.nodes().containsKey(nodeId)) {
                for (CapsConnection conn : topology.connections()) {
                    if (conn.to().equals(nodeId)) {
                        multiplyWeight(conn.id(), multiplier, weights);
                    }
                }
                return;
            }
        }

        // NOTE: a larger threshold makes the node LESS responsive (and base * multiplier is applied even
        // when no threshold was set). Do not use "_threshold" to express heightened sensitivity; use "_gain".
        if (name.endsWith("_threshold")) {
            String nodeId = name.replace("_threshold", "");
            if (topology.nodes().containsKey(nodeId)) {
                NodeState current = nodeStates.getOrDefault(nodeId, NodeState.DEFAULT);
                double base = current.activationThreshold() == 0.0
                        ? DEFAULT_ACTIVATION_THRESHOLD : current.activationThreshold();
                nodeStates.put(nodeId, new NodeState(
                    base * multiplier,
                    current.restingActivation()));
                return;
            }
        }

        if (name.startsWith("_")) return;

        if (topology.nodes().containsKey(name)) {
            CapsNode node = topology.nodes().get(name);
            for (CapsConnection conn : topology.connections()) {
                if (node.type() == NodeType.OUTPUT && conn.to().equals(name)) {
                    multiplyWeight(conn.id(), multiplier, weights);
                } else if (node.type() == NodeType.INPUT && conn.from().equals(name)) {
                    multiplyWeight(conn.id(), multiplier, weights);
                }
            }
            return;
        }

        LOG.warning("Unresolvable disposition modifier: " + name +
            " (multiplier=" + multiplier + "). Expected for topology extensions.");
    }

    private static boolean isAny(String value, String... terms) {
        if (value == null) {return false;}
        for (String term : terms) {
            if (term.equalsIgnoreCase(value)) {return true;}
        }
        return false;
    }

    private static boolean isHighAutonomy(String v) {
        return isAny(v, "autonomous", "high", "independent");
    }

    private static boolean isLowAutonomy(String v) {
        return isAny(v, "directed", "low", "dependent");
    }

    private static boolean isCollaborative(String v) {
        return isAny(v, "collaborative", "cooperative");
    }

    private static boolean isConservative(String v) {
        return isAny(v, "conservative", "cautious");
    }

    private static boolean isBold(String v) {
        return isAny(v, "bold");
    }

    private static boolean isStrict(String v) {
        return isAny(v, "strict");
    }

    private static boolean isFlexible(String v) {
        return isAny(v, "flexible");
    }

    private static boolean isCompeting(String v) {
        return isAny(v, "competing", "competitive");
    }

    private static boolean isAvoiding(String v) {
        return isAny(v, "avoiding", "avoidant");
    }

    private static boolean isCollaborating(String v) {
        return isAny(v, "collaborating", "cooperative");
    }

    private void multiplyWeight(String connId, double multiplier,
                                 Map<String, ConnectionWeight> weights) {
        ConnectionWeight cw = weights.get(connId);
        if (cw == null) return;
        weights.put(connId, new ConnectionWeight(
            cw.excitatory() * multiplier, cw.precision()));
    }


    // Detect approach-avoidance conflict: competitive/bold signal approach while avoidant signals withdrawal.
// When these co-occur, resting activations seed both approach and avoidance attractors, making
// settling unstable — small input perturbations flip the dominant attractor. (#831)
    static Set<String> detectApproachAvoidanceConflict(DispositionAxes disposition) {
        var     conflicts = new HashSet<String>();
        boolean avoidant  = isAvoiding(disposition.conflictMode());
        if (!avoidant) {return conflicts;}

        if (isBold(disposition.riskAppetite())) {
            conflicts.add("riskAppetite");
            conflicts.add("conflictMode");
        }
        return conflicts;
    }

    // Resting activations as persistent personality baseline — Read et al. (2010):
// "baseline activation of specific motives" differentiates personality;
// Gray (1982) BIS/BAS sensitivity maps disposition to approach/avoidance systems
    private void setRestingActivations(DispositionAxes disposition,
                                       Map<String, NodeState> nodeStates,
                                       Set<String> conflicting) {
        // MEDIATING nodes — tonic sensitivity (Gray 1982), always applied
        if (isCollaborative(disposition.socialOrient())) {
            addResting(nodeStates, "other_reliability", 0.3);
            addResting(nodeStates, "self_worth", 0.2);
        }
        if (isBold(disposition.riskAppetite())) {
            addResting(nodeStates, "BAS_activation", 0.3);
        } else if (isConservative(disposition.riskAppetite())) {
            addResting(nodeStates, "BIS_activation", 0.3);
        }
        if (isStrict(disposition.ruleFollowing())) {
            addResting(nodeStates, "reinforcement_expectation", 0.2);
        } else if (isFlexible(disposition.ruleFollowing())) {
            addResting(nodeStates, "self_efficacy", 0.15);
        }
        if (isHighAutonomy(disposition.autonomy())) {
            addResting(nodeStates, "self_efficacy", 0.2);
        } else if (isLowAutonomy(disposition.autonomy())) {
            addResting(nodeStates, "other_reliability", 0.15);
        }
        if (isCompeting(disposition.conflictMode())) {
            addResting(nodeStates, "threat_sensitivity", 0.15);
        } else if (isAvoiding(disposition.conflictMode())) {
            addResting(nodeStates, "escape_assessment", 0.2);
        }

        // OUTPUT nodes — behavioral attractor baselines (Read et al. 2010)
        // Skipped for conflicting axes to prevent unstable settling (#831)
        if (!conflicting.contains("socialOrient")) {
            if (isCollaborative(disposition.socialOrient())) {
                addResting(nodeStates, "cautious_approach", 0.2);
                addResting(nodeStates, "trust", 0.15);
                addResting(nodeStates, "proximity_seek", 0.15);
                addResting(nodeStates, "fawn", 0.1);
            }
        }
        if (!conflicting.contains("riskAppetite")) {
            if (isBold(disposition.riskAppetite())) {
                addResting(nodeStates, "approach", 0.15);
                addResting(nodeStates, "risk_take", 0.15);
                addResting(nodeStates, "explore", 0.1);
            } else if (isConservative(disposition.riskAppetite())) {
                addResting(nodeStates, "withdraw", 0.15);
                addResting(nodeStates, "cautious_approach", 0.15);
                addResting(nodeStates, "consolidate", 0.1);
            }
        }
        if (!conflicting.contains("conflictMode")) {
            if (isCompeting(disposition.conflictMode())) {
                addResting(nodeStates, "fight", 0.15);
                addResting(nodeStates, "assert", 0.1);
            } else if (isAvoiding(disposition.conflictMode())) {
                addResting(nodeStates, "flight", 0.15);
                addResting(nodeStates, "withdraw", 0.1);
            }
        }
        if (isHighAutonomy(disposition.autonomy())) {
            addResting(nodeStates, "self_direct", 0.15);
            addResting(nodeStates, "rebel", 0.1);
        } else if (isLowAutonomy(disposition.autonomy())) {
            addResting(nodeStates, "depend", 0.15);
            addResting(nodeStates, "comply", 0.1);
        }

        // OUTPUT nodes — regulation attractor baselines (#806, #906, Gross 1998, Zaki & Williams 2013)
        if (!conflicting.contains("conflictMode")) {
            if (isAvoiding(disposition.conflictMode())) {
                addResting(nodeStates, "situation_selection", 0.3);
                addResting(nodeStates, "social_withdrawal", 0.2);
            } else if ("compromising".equals(disposition.conflictMode())) {
                addResting(nodeStates, "cognitive_change", 0.3);
            } else if (isCollaborating(disposition.conflictMode())) {
                addResting(nodeStates, "co_regulation", 0.25);
                addResting(nodeStates, "social_sharing", 0.15);
            } else if (isCompeting(disposition.conflictMode())) {
                addResting(nodeStates, "response_modulation", 0.25);
                addResting(nodeStates, "deliberate_provocation", 0.15);
                addResting(nodeStates, "situation_modification", 0.10);
                addResting(nodeStates, "situation_selection", -0.15);
            } else if ("accommodating".equals(disposition.conflictMode())) {
                addResting(nodeStates, "cognitive_change", 0.25);
                addResting(nodeStates, "social_sharing", 0.15);
            } else if ("protective".equals(disposition.conflictMode())) {
                addResting(nodeStates, "co_regulation", 0.25);
                addResting(nodeStates, "situation_modification", 0.15);
            }
        }
        if (!conflicting.contains("riskAppetite")) {
            if (isConservative(disposition.riskAppetite())) {
                addResting(nodeStates, "situation_selection", 0.2);
                addResting(nodeStates, "attentional_deployment", 0.15);
            } else if (isBold(disposition.riskAppetite())) {
                addResting(nodeStates, "situation_modification", 0.3);
                addResting(nodeStates, "cognitive_change", 0.15);
            }
        }
        if (!conflicting.contains("socialOrient")) {
            if (isCollaborative(disposition.socialOrient())) {
                addResting(nodeStates, "social_support_seeking", 0.25);
                addResting(nodeStates, "co_regulation", 0.15);
            } else if ("independent".equals(disposition.socialOrient())) {
                addResting(nodeStates, "response_modulation", 0.2);
                addResting(nodeStates, "attentional_deployment", 0.15);
            }
        }
        if (isStrict(disposition.ruleFollowing())) {
            addResting(nodeStates, "response_modulation", 0.15);
        }
    }

    // Coping attractor seeding — Connor-Smith & Flachsbart (2007) personality-coping meta-analysis.
// Centers at 0.5 (population mean), scale factor 0.5 keeps values in [-0.25, 0.25].
    private void setCopingRestingActivations(CopingDefaults coping,
                                             Map<String, NodeState> nodeStates) {
        addResting(nodeStates, "planning", copingBias(coping.planfulTendency()));
        addResting(nodeStates, "positive_reinterpretation", copingBias(coping.reinterpretationTendency()));
        addResting(nodeStates, "avoidance", copingBias(coping.avoidanceTendency()));
        addResting(nodeStates, "seek_instrumental_support", copingBias(coping.supportSeekingTendency()));
        addResting(nodeStates, "seek_emotional_support", copingBias(coping.supportSeekingTendency()));
        addResting(nodeStates, "coping_acceptance", copingBias(coping.acceptanceTendency()));
        addResting(nodeStates, "active_confrontation", copingBias(coping.confrontationTendency()));
        addResting(nodeStates, "mental_disengagement", copingBias(coping.disengagementTendency()));
        addResting(nodeStates, "suppression", copingBias(coping.suppressionTendency()));
    }

    private static double copingBias(double tendency) {
        return (tendency - 0.5) * 0.5;
    }

    private void addResting(Map<String, NodeState> nodeStates,
                            String nodeId, double delta) {
        NodeState current    = nodeStates.getOrDefault(nodeId, NodeState.DEFAULT);
        double    newResting = current.restingActivation() + delta;
        CapsNode  node       = topology.nodes().get(nodeId);
        if (node != null) {
            newResting = switch (node.range()) {
                case BIPOLAR -> Math.max(-0.5, Math.min(0.5, newResting));
                case UNIPOLAR -> Math.max(0.0, Math.min(0.5, newResting));
            };
        } else {
            newResting = Math.max(-0.5, Math.min(0.5, newResting));
        }
        nodeStates.put(nodeId, new NodeState(
                current.activationThreshold(), newResting));
    }

    private static Map<String, Set<String>> buildTagIndex(CapsTopology topology) {
        Map<String, Set<String>> index = new HashMap<>();
        for (CapsConnection conn : topology.connections()) {
            for (String tag : conn.tags()) {
                index.computeIfAbsent(tag.toLowerCase(), k -> new HashSet<>())
                    .add(conn.id());
            }
        }
        return Collections.unmodifiableMap(index);
    }
}
