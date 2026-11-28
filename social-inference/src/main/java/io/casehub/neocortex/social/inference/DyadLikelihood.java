package io.casehub.neocortex.social.inference;

/**
 * Relative probability of a directed act by an actor toward a target, for each pair of roles.
 * Only ratios between cells matter. Field names: actor role first, target role second
 * ({@code ft} = faithful actor, traitor target).
 */
public record DyadLikelihood(double ff, double ft, double tf, double tt) {
    public DyadLikelihood {
        for (double v : new double[]{ff, ft, tf, tt}) {
            if (!(v > 0.0) || Double.isInfinite(v)) {
                throw new IllegalArgumentException("likelihood cells must be positive and finite: " + v);
            }
        }
    }

    double value(boolean actorTraitor, boolean targetTraitor) {
        if (actorTraitor) {
            return targetTraitor ? tt : tf;
        }
        return targetTraitor ? ft : ff;
    }
}
