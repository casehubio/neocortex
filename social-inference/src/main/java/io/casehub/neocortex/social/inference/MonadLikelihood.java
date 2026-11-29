package io.casehub.neocortex.social.inference;

/** Relative probability of an act by a player, for each role of that player. */
public record MonadLikelihood(double f, double t) {
    public MonadLikelihood {
        if (!(f > 0.0) || !(t > 0.0) || Double.isInfinite(f) || Double.isInfinite(t)) {
            throw new IllegalArgumentException("likelihood cells must be positive and finite");
        }
    }

    /** A row fitted from logged games; see {@link DyadLikelihood#fromCounts}. */
    public static MonadLikelihood fromCounts(long fActs, long fChances, long tActs, long tChances) {
        return new MonadLikelihood(DyadLikelihood.rate(fActs, fChances), DyadLikelihood.rate(tActs, tChances));
    }

    double value(boolean traitor) {
        return traitor ? t : f;
    }
}
