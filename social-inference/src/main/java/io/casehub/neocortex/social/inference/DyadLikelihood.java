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

    /**
     * A row fitted from logged games: for each pair of roles, how often the act happened ({@code acts}) out of
     * the occasions on which it could have ({@code chances}, e.g. actor-target pairs present at a round table).
     * Each cell is the Beta(1/2, 1/2) (Jeffreys) posterior mean of that rate, {@code (acts + 0.5) / (chances + 1)},
     * so a cell with no observations stays finite and positive. Only the ratios between cells matter. This is the
     * place a host supplies its own fitted values: build a {@link LikelihoodTable} from fitted rows and pass it
     * in {@link InferenceParameters}. The fitting procedure is in
     * {@code docs/research/2026-12-01-social-inference-evidence.md}.
     */
    public static DyadLikelihood fromCounts(long ffActs, long ffChances, long ftActs, long ftChances,
                                            long tfActs, long tfChances, long ttActs, long ttChances) {
        return new DyadLikelihood(rate(ffActs, ffChances), rate(ftActs, ftChances),
                rate(tfActs, tfChances), rate(ttActs, ttChances));
    }

    static double rate(long acts, long chances) {
        if (acts < 0 || chances < 0 || acts > chances) {
            throw new IllegalArgumentException("need 0 <= acts <= chances, got " + acts + " of " + chances);
        }
        return (acts + 0.5) / (chances + 1.0);
    }

    double value(boolean actorTraitor, boolean targetTraitor) {
        if (actorTraitor) {
            return targetTraitor ? tt : tf;
        }
        return targetTraitor ? ft : ff;
    }
}
