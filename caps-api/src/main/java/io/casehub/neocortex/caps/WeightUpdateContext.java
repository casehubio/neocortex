package io.casehub.neocortex.caps;

import java.util.Map;
import java.util.Objects;

/**
 * One learning episode for the CAPS network.
 *
 * <p>Learning is error-driven and per target node (Rescorla &amp; Wagner 1972, in its delta-rule
 * form): for every node that has a teaching value in {@link #targets()}, the weights of its
 * incoming connections from sources that were active move so that the node's activation
 * approaches that value. Nodes without a teaching value are not changed. A teaching value says
 * what actually occurred at that node in this episode &mdash; for example "the inhibition system
 * was engaged at 0.8" or "this regulation strategy worked to degree 0.3" &mdash; never a general
 * good/bad score.
 *
 * <p>When {@link #targets()} is empty the episode is described only by how it turned out
 * ({@link #outcomeValence()}), and the engine derives the teaching values with
 * {@link TeachingSignals#fromOutcome(double)}.
 *
 * <p>{@code capacityMultiplier} scales the learning rate by the agent's associative capacity
 * ({@link io.casehub.neocortex.cognitive.CognitiveCapacityConfig#associativeReachOrDefault()}).
 *
 * @param inputActivations activation of every node that was active in the episode: the
 *                         situation inputs and, where the caller has them, the settled
 *                         activations of mediating nodes (pass {@code SettlingResult.activations()})
 * @param outcomeIntensity how strong the outcome was; scales the learning rate
 * @param outcomeValence   how the episode turned out in [-1, 1]; used only when {@code targets} is empty
 * @param salienceMultiplier scales the learning rate by how salient the episode was
 * @param reinforcementSchedule name of a schedule modifier defined in the topology
 * @param capacityMultiplier cognitive capacity scaling factor in [0,1]; 1.0 means uncapped
 * @param targets          teaching value per node id, in that node's activation range
 */
public record WeightUpdateContext(
        Map<String, Double> inputActivations,
        double outcomeIntensity,
        double outcomeValence,
        double salienceMultiplier,
        String reinforcementSchedule,
        double capacityMultiplier,
        Map<String, Double> targets
) {
    public WeightUpdateContext {
        Objects.requireNonNull(inputActivations);
        Objects.requireNonNull(reinforcementSchedule);
        Objects.requireNonNull(targets);
        if (capacityMultiplier < 0.0 || capacityMultiplier > 1.0) {
            throw new IllegalArgumentException("capacityMultiplier must be in [0,1], got " + capacityMultiplier);
        }
        inputActivations = Map.copyOf(inputActivations);
        targets = Map.copyOf(targets);
    }

    /** Outcome-only episode: teaching values are derived from {@code outcomeValence}. */
    public WeightUpdateContext(Map<String, Double> inputActivations,
                               double outcomeIntensity, double outcomeValence,
                               double salienceMultiplier, String reinforcementSchedule,
                               double capacityMultiplier) {
        this(inputActivations, outcomeIntensity, outcomeValence,
             salienceMultiplier, reinforcementSchedule, capacityMultiplier, Map.of());
    }

    /** Outcome-only episode with {@code capacityMultiplier} 1.0 (uncapped). */
    public WeightUpdateContext(Map<String, Double> inputActivations,
                               double outcomeIntensity, double outcomeValence,
                               double salienceMultiplier, String reinforcementSchedule) {
        this(inputActivations, outcomeIntensity, outcomeValence,
             salienceMultiplier, reinforcementSchedule, 1.0, Map.of());
    }

    /** Episode with explicit teaching values per node. */
    public static WeightUpdateContext forTargets(Map<String, Double> activations,
                                                 Map<String, Double> targets,
                                                 double outcomeIntensity,
                                                 double salienceMultiplier,
                                                 String reinforcementSchedule,
                                                 double capacityMultiplier) {
        return new WeightUpdateContext(activations, outcomeIntensity, 0.0,
                                       salienceMultiplier, reinforcementSchedule, capacityMultiplier, targets);
    }
}
