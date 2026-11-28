package io.casehub.neocortex.cognition.regulation;

import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.TreeMap;

/**
 * Soft choice among the regulation strategies the CAPS network offers, in proportion to their
 * learned strength.
 *
 * <p>Each strategy is chosen with probability {@code exp(v / T) / Σ exp(v_j / T)}, where {@code v}
 * is its strength in the current situation (settled activation above the agent's no-input
 * activation) and {@code T} the temperature. This is softmax (Boltzmann) action selection
 * (Sutton &amp; Barto 1998, §2.3; published model); the temperature is a design choice.
 *
 * <p>Why a soft choice. Regulation teaches the strategy that was used toward the effectiveness it
 * had (§4.4 of the rationale), so learning can only lower a strategy that was tried and did not
 * work; a strategy that is never tried is never learned about. With the leader always taken, a
 * strategy that worked better than every tried one could never be found. Choosing in proportion
 * to strength keeps a clear leader chosen nearly always and lets a strategy fall out of use once
 * its strength drops below the others, so the alternatives are tried.
 *
 * <p>Determinism: the draw is a hash of the agent, the tenant and a counter supplied by the
 * caller (the generation of the agent's stored CAPS state, which advances with every learning
 * step), never a random number generator or the clock, so a run replays exactly.
 */
public final class RegulationChoice {

    private RegulationChoice() {}

    /**
     * The probability of each strategy, in a fixed (sorted) order. Non-finite strengths are left out.
     */
    public static Map<String, Double> probabilities(Map<String, Double> strengths, double temperature) {
        var sorted = new TreeMap<String, Double>();
        strengths.forEach((k, v) -> {if (v != null && Double.isFinite(v)) {sorted.put(k, v);}});
        if (sorted.isEmpty()) {return Map.of();}
        double max = sorted.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        double sum = 0.0;
        var weights = new TreeMap<String, Double>();
        for (var e : sorted.entrySet()) {
            double w = Math.exp((e.getValue() - max) / temperature);
            weights.put(e.getKey(), w);
            sum += w;
        }
        final double total = sum;
        weights.replaceAll((k, w) -> w / total);
        return weights;
    }

    /** The strategy the draw {@code u} in [0, 1) selects, or null when there is none. */
    public static @Nullable String choose(Map<String, Double> strengths, double temperature, double u) {
        var p = probabilities(strengths, temperature);
        String last = null;
        double cumulative = 0.0;
        for (var e : p.entrySet()) {
            cumulative += e.getValue();
            last = e.getKey();
            if (u < cumulative) {return last;}
        }
        return last;
    }

    /** A draw in [0, 1) that depends only on the agent, the tenant and the counter. */
    public static double draw(String agentId, String tenantId, long counter) {
        long seed = (agentId + '\u0000' + tenantId).hashCode();
        long h = mix(mix(seed) ^ (counter * 0x9E3779B97F4A7C15L));
        return (h >>> 11) * 0x1.0p-53;
    }

    /** SplitMix64 finaliser: a fixed bijection that spreads the bits of its argument. */
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
