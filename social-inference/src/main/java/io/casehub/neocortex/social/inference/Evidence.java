package io.casehub.neocortex.social.inference;

/**
 * One factor of the joint: a log-likelihood per role assignment, and optionally a hard constraint that
 * eliminates assignments. Implementations are immutable and deterministic, so a factor can be divided back
 * out of the joint to measure what it contributed.
 */
interface Evidence {

    /** False when this evidence makes the assignment impossible. */
    default boolean consistent(long mask) {
        return true;
    }

    /** The player this evidence settles outright, or -1 if it settles no one (soft evidence). */
    default int settles() {
        return -1;
    }

    /** Log-likelihood of the evidence under the assignment (only asked when consistent). */
    double logLikelihood(long mask);

    static boolean bit(long mask, int i) {
        return (mask & (1L << i)) != 0;
    }

    /**
     * A directed act by player {@code a} toward {@code t}.
     *
     * <p>The log-likelihood splits into a target part, {@code log L(F, tRole)}, and an actor part,
     * {@code delta = log L(aRole, tRole) - log L(F, tRole)} (zero when the actor is faithful). Suspicion and truth
     * bias scale the actor part per assignment: by {@code up} where it incriminates the actor ({@code delta > 0}),
     * by {@code down} where it exculpates. The whole factor is then raised to {@code alpha} (confirmation, primacy)
     * and to the testimony weight for the teller's role in the assignment.
     */
    record Dyad(int a, int t, DyadLikelihood table, double up, double down, double alpha,
                int teller, double tellerFaithfulW, double tellerTraitorW) implements Evidence {
        @Override
        public double logLikelihood(long mask) {
            boolean tT = bit(mask, t);
            double base = Math.log(table.value(false, tT));
            double delta = bit(mask, a) ? Math.log(table.value(true, tT)) - base : 0.0;
            double w = teller < 0 ? 1.0 : (bit(mask, teller) ? tellerTraitorW : tellerFaithfulW);
            return alpha * w * (base + (delta > 0 ? up : down) * delta);
        }
    }

    /** An act by one player; same decomposition as {@link Dyad} with no target. */
    record Monad(int a, MonadLikelihood table, double up, double down, double alpha,
                 int teller, double tellerFaithfulW, double tellerTraitorW) implements Evidence {
        @Override
        public double logLikelihood(long mask) {
            double base = Math.log(table.f());
            double delta = bit(mask, a) ? Math.log(table.t()) - base : 0.0;
            double w = teller < 0 ? 1.0 : (bit(mask, teller) ? tellerTraitorW : tellerFaithfulW);
            return alpha * w * (base + (delta > 0 ? up : down) * delta);
        }
    }

    /** Player {@code p} is known to hold {@code traitor ? TRAITOR : FAITHFUL}. */
    record HardRole(int p, boolean traitor) implements Evidence {
        @Override
        public int settles() {
            return p;
        }

        @Override
        public boolean consistent(long mask) {
            return bit(mask, p) == traitor;
        }

        @Override
        public double logLikelihood(long mask) {
            return 0.0;
        }
    }

    /**
     * A night murder. Hard part: the victim was not a traitor. Soft part: the traitors chose the victim from
     * the living faithful, with weight {@code 1 + beta} for those who had accused or voted against a traitor.
     */
    record Murder(int victim, long aliveBefore, long[] accusedBy, double beta) implements Evidence {
        @Override
        public int settles() {
            return victim;
        }

        @Override
        public boolean consistent(long mask) {
            return !bit(mask, victim);
        }

        @Override
        public double logLikelihood(long mask) {
            double sum = 0.0;
            long rest = aliveBefore & ~mask;
            while (rest != 0) {
                int u = Long.numberOfTrailingZeros(rest);
                rest &= rest - 1;
                sum += weight(u, mask);
            }
            return sum > 0.0 ? Math.log(weight(victim, mask) / sum) : 0.0;
        }

        private double weight(int u, long mask) {
            return 1.0 + ((accusedBy[u] & mask) != 0 ? beta : 0.0);
        }
    }
}
