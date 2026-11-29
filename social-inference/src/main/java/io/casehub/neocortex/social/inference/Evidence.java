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

    /** Whether explanations should lift this factor whole (hard part and soft part) for every player. */
    default boolean liftWhole() {
        return false;
    }

    /**
     * One night. The traitors aim at one living faithful player, never at one whose real shield they know of
     * ({@code sigma[u] == 1} and some knower of the shield, {@code traitorsKnow[u]}, is a traitor; a public shield
     * has every bit set). The choice weight is {@code 1 + beta} for a player who has accused or voted against a
     * traitor. A shielded target survives and no one dies.
     *
     * <ul>
     *   <li>{@code victim >= 0}: the victim was faithful and not known to be shielded; L = w_v / sum over candidates.</li>
     *   <li>{@code attempted >= 0}: no one died and the traitors' own record says whom they aimed at;
     *       L = w_t / sum, t a candidate.</li>
     *   <li>otherwise, no one died: K = sum over candidates of w_u·sigma_u / sum, where sigma_u is the probability that
     *       u held a shield; L = a + (1 − a)·K if the rules allow abstention, else K (zero K is impossible).
     *       {@code unexplained}: no surviving assignment admits K &gt; 0 without abstention, so the shield was one the
     *       observer does not know of; held independently of role, it carries no evidence (L = 1).</li>
     * </ul>
     * With no shields in play the murder case is exactly the earlier victim-choice factor.
     */
    record Night(int victim, int attempted, long aliveBefore, long[] accusedBy, double beta, double[] sigma,
                 long[] traitorsKnow, boolean mayAbstain, double abstain, boolean unexplained) implements Evidence {
        @Override
        public int settles() {
            return victim >= 0 ? victim : attempted;
        }

        @Override
        public boolean liftWhole() {
            return victim < 0 && attempted < 0;
        }

        private long candidates(long mask) {
            long knownShields = 0;
            for (int u = 0; u < sigma.length; u++) {
                if (sigma[u] == 1.0 && (traitorsKnow[u] & mask) != 0) {
                    knownShields |= 1L << u;
                }
            }
            return aliveBefore & ~mask & ~knownShields;
        }

        private double explained(long mask) {
            long c = candidates(mask);
            double sum = 0.0;
            double hit = 0.0;
            long rest = c;
            while (rest != 0) {
                int u = Long.numberOfTrailingZeros(rest);
                rest &= rest - 1;
                double w = weight(u, mask);
                sum += w;
                hit += w * sigma[u];
            }
            return sum > 0.0 ? hit / sum : 0.0;
        }

        @Override
        public boolean consistent(long mask) {
            if (victim >= 0) {
                return !bit(mask, victim) && sigma[victim] < 1.0;
            }
            if (attempted >= 0) {
                return bit(candidates(mask), attempted);
            }
            return unexplained || mayAbstain || explained(mask) > 0.0;
        }

        @Override
        public double logLikelihood(long mask) {
            if (victim >= 0 || attempted >= 0) {
                int t = victim >= 0 ? victim : attempted;
                double sum = 0.0;
                long rest = candidates(mask);
                while (rest != 0) {
                    int u = Long.numberOfTrailingZeros(rest);
                    rest &= rest - 1;
                    sum += weight(u, mask);
                }
                return sum > 0.0 ? Math.log(weight(t, mask) / sum) : 0.0;
            }
            if (unexplained) {
                return 0.0;
            }
            double k = explained(mask);
            return Math.log(mayAbstain ? abstain + (1.0 - abstain) * k : k);
        }

        private double weight(int u, long mask) {
            return 1.0 + ((accusedBy[u] & mask) != 0 ? beta : 0.0);
        }
    }
}
