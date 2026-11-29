package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * The exact posterior over role assignments: one log-weight per enumerated assignment, plus a count of hard
 * constraints each assignment violates. Marginals and pairwise marginals are sums over the joint, so learning
 * one player's role moves everyone else's.
 */
final class RoleJoint {

    private final int n;
    private final long[] masks;
    private final double[] logSoft;
    private final int[] hard;
    private final double[] priorMarginals;
    private double[] cachedWeights;

    RoleJoint(HypothesisSpace space) {
        this.n = space.players();
        this.masks = space.masks();
        this.logSoft = new double[masks.length];
        this.hard = new int[masks.length];
        this.priorMarginals = marginals();
    }

    int size() {
        return masks.length;
    }

    int players() {
        return n;
    }

    double[] priorMarginals() {
        return priorMarginals.clone();
    }

    /** Whether at least one live assignment survives {@code e}. */
    boolean admits(Evidence e) {
        for (int i = 0; i < masks.length; i++) {
            if (hard[i] == 0 && e.consistent(masks[i])) {
                return true;
            }
        }
        return false;
    }

    /** Whether a live assignment survives removing {@code remove} (factors applied earlier) and adding {@code add}. */
    boolean admits(List<Evidence> remove, List<Evidence> add) {
        for (int i = 0; i < masks.length; i++) {
            if (hardAfter(i, remove, add) == 0) {
                return true;
            }
        }
        return false;
    }

    private int hardAfter(int i, List<Evidence> remove, List<Evidence> add) {
        int h = hard[i];
        for (Evidence e : remove) {
            if (!e.consistent(masks[i])) {
                h--;
            }
        }
        for (Evidence e : add) {
            if (!e.consistent(masks[i])) {
                h++;
            }
        }
        return h;
    }

    /** Divide {@code remove} (applied earlier) out of the joint and multiply {@code add} in. */
    void update(List<Evidence> remove, List<Evidence> add) {
        if (!admits(remove, add)) {
            throw new IllegalStateException("evidence is inconsistent with every remaining role assignment");
        }
        for (int i = 0; i < masks.length; i++) {
            long m = masks[i];
            for (Evidence e : remove) {
                if (!e.consistent(m)) {
                    hard[i]--;
                } else {
                    logSoft[i] -= e.logLikelihood(m);
                }
            }
            for (Evidence e : add) {
                if (!e.consistent(m)) {
                    hard[i]++;
                } else {
                    logSoft[i] += e.logLikelihood(m);
                }
            }
        }
        cachedWeights = null;
    }

    void apply(Evidence e) {
        int survivors = 0;
        for (int i = 0; i < masks.length; i++) {
            if (hard[i] == 0 && e.consistent(masks[i])) {
                survivors++;
            }
        }
        if (survivors == 0) {
            throw new IllegalStateException("evidence is inconsistent with every remaining role assignment");
        }
        for (int i = 0; i < masks.length; i++) {
            long m = masks[i];
            if (!e.consistent(m)) {
                hard[i]++;
            } else {
                logSoft[i] += e.logLikelihood(m);
            }
        }
        cachedWeights = null;
    }

    /** Normalised posterior weight per assignment. */
    double[] weights() {
        if (cachedWeights == null) {
            double max = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < masks.length; i++) {
                if (hard[i] == 0 && logSoft[i] > max) {
                    max = logSoft[i];
                }
            }
            double[] w = new double[masks.length];
            double z = 0.0;
            for (int i = 0; i < masks.length; i++) {
                if (hard[i] == 0) {
                    w[i] = Math.exp(logSoft[i] - max);
                    z += w[i];
                }
            }
            for (int i = 0; i < w.length; i++) {
                w[i] /= z;
            }
            cachedWeights = w;
        }
        return cachedWeights;
    }

    /** P(player i is a traitor). Exactly 0 or 1 when no live assignment disagrees. */
    double[] marginals() {
        double[] w = weights();
        double[] p = new double[n];
        int[] liveWith = new int[n];
        int live = 0;
        for (int h = 0; h < masks.length; h++) {
            if (hard[h] != 0) {
                continue;
            }
            live++;
            long m = masks[h];
            while (m != 0) {
                int i = Long.numberOfTrailingZeros(m);
                m &= m - 1;
                p[i] += w[h];
                liveWith[i]++;
            }
        }
        for (int i = 0; i < n; i++) {
            p[i] = liveWith[i] == 0 ? 0.0 : liveWith[i] == live ? 1.0 : Math.min(1.0, Math.max(0.0, p[i]));
        }
        return p;
    }

    /** P(i and j both traitors). */
    double[][] pairwise() {
        double[] w = weights();
        double[][] p = new double[n][n];
        int[] bits = new int[64];
        for (int h = 0; h < masks.length; h++) {
            if (w[h] == 0.0) {
                continue;
            }
            int c = 0;
            long m = masks[h];
            while (m != 0) {
                bits[c++] = Long.numberOfTrailingZeros(m);
                m &= m - 1;
            }
            for (int x = 0; x < c; x++) {
                for (int y = 0; y < c; y++) {
                    p[bits[x]][bits[y]] += w[h];
                }
            }
        }
        return p;
    }

    /**
     * Predictive likelihood ratio of {@code e} for each player under the current posterior:
     * E[L | i traitor] / E[L | i faithful]. NaN where the player's role is already certain.
     */
    double[] predictiveLikelihoodRatios(Evidence e) {
        double[] w = weights();
        double[] l = new double[masks.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int h = 0; h < masks.length; h++) {
            if (w[h] > 0.0) {
                l[h] = e.logLikelihood(masks[h]);
                max = Math.max(max, l[h]);
            }
        }
        double[] wIn = new double[n];
        double[] lIn = new double[n];
        double lAll = 0.0;
        for (int h = 0; h < masks.length; h++) {
            if (w[h] == 0.0) {
                continue;
            }
            double wl = w[h] * Math.exp(l[h] - max);
            lAll += wl;
            long m = masks[h];
            while (m != 0) {
                int i = Long.numberOfTrailingZeros(m);
                m &= m - 1;
                wIn[i] += w[h];
                lIn[i] += wl;
            }
        }
        double[] lr = new double[n];
        for (int i = 0; i < n; i++) {
            if (wIn[i] < 1e-12 || wIn[i] > 1 - 1e-12) {
                lr[i] = Double.NaN;
            } else {
                double eT = lIn[i] / wIn[i];
                double eF = (lAll - lIn[i]) / (1.0 - wIn[i]);
                lr[i] = eT / eF;
            }
        }
        return lr;
    }

    /**
     * Log posterior odds that player {@code p} is a traitor with {@code e} divided back out of the joint.
     * A hard factor is undone for assignments it alone eliminated.
     */
    double logOddsWithout(Evidence e, int p) {
        double[] lw = new double[masks.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int h = 0; h < masks.length; h++) {
            long m = masks[h];
            double v;
            if (hard[h] == 0) {
                v = logSoft[h] - e.logLikelihood(m);
            } else if (hard[h] == 1 && !e.consistent(m)) {
                v = logSoft[h];
            } else {
                v = Double.NEGATIVE_INFINITY;
            }
            lw[h] = v;
            max = Math.max(max, v);
        }
        return logOddsFrom(lw, max, p);
    }

    /** Log odds for {@code p} with only the soft part of {@code e} divided out (its hard constraint kept). */
    double logOddsWithoutSoft(Evidence e, int p) {
        double[] lw = new double[masks.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int h = 0; h < masks.length; h++) {
            lw[h] = hard[h] == 0 ? logSoft[h] - e.logLikelihood(masks[h]) : Double.NEGATIVE_INFINITY;
            max = Math.max(max, lw[h]);
        }
        return logOddsFrom(lw, max, p);
    }

    /**
     * Log odds for {@code p} with the hard constraints in {@code undo} lifted (their soft parts kept where the
     * assignment was consistent; restored assignments carry the soft evidence they had).
     */
    double logOddsWithoutHard(List<Evidence> undo, int p) {
        double[] lw = new double[masks.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int h = 0; h < masks.length; h++) {
            long m = masks[h];
            int lifted = 0;
            for (Evidence e : undo) {
                if (!e.consistent(m)) {
                    lifted++;
                }
            }
            lw[h] = hard[h] == lifted ? logSoft[h] : Double.NEGATIVE_INFINITY;
            max = Math.max(max, lw[h]);
        }
        return logOddsFrom(lw, max, p);
    }

    double logOdds(int p) {
        double[] lw = new double[masks.length];
        double max = Double.NEGATIVE_INFINITY;
        for (int h = 0; h < masks.length; h++) {
            lw[h] = hard[h] == 0 ? logSoft[h] : Double.NEGATIVE_INFINITY;
            max = Math.max(max, lw[h]);
        }
        return logOddsFrom(lw, max, p);
    }

    private double logOddsFrom(double[] lw, double max, int p) {
        double in = 0.0;
        double out = 0.0;
        for (int h = 0; h < masks.length; h++) {
            if (lw[h] == Double.NEGATIVE_INFINITY) {
                continue;
            }
            double v = Math.exp(lw[h] - max);
            if ((masks[h] & (1L << p)) != 0) {
                in += v;
            } else {
                out += v;
            }
        }
        if (in == 0.0) {
            return Double.NEGATIVE_INFINITY;
        }
        if (out == 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.log(in) - Math.log(out);
    }
}
