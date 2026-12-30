package io.casehub.neocortex.cognition.coping;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * How the coping step is steered: to one way of coping, or to a family of them among which it chooses.
 *
 * @param strategies  the ways of coping open to the character, never empty; more than one means that the
 *                    choice among them is left to the coping step
 * @param confidence  0 to 1
 * @param familyLabel the family they belong to, or null when the steer did not come from one
 */
public record CopingPrediction(
    List<CopingStrategy> strategies,
    double confidence,
    @Nullable String familyLabel
) {
    public CopingPrediction {
        strategies = List.copyOf(strategies);
        if (strategies.isEmpty()) {throw new IllegalArgumentException("a prediction names at least one strategy");}
    }

    public static CopingPrediction of(CopingStrategy strategy, double confidence) {
        return new CopingPrediction(List.of(strategy), confidence, null);
    }
}
