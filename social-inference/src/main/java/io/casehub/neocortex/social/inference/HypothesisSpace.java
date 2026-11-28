package io.casehub.neocortex.social.inference;

/**
 * All role assignments consistent with the constraints: exactly {@code k} traitors among {@code n} players,
 * with some players fixed as traitors and some fixed as faithful. Each assignment is a bit mask over player
 * indices (bit set = traitor). Enumeration is exact; its size is C(free, k - fixedTraitors).
 */
final class HypothesisSpace {

    private final int n;
    private final long[] masks;

    HypothesisSpace(int n, int k, long fixedTraitors, long fixedFaithful, int maxHypotheses) {
        if ((fixedTraitors & fixedFaithful) != 0) {
            throw new IllegalArgumentException("a player cannot be fixed as both roles");
        }
        this.n = n;
        int r = k - Long.bitCount(fixedTraitors);
        if (r < 0) {
            throw new IllegalArgumentException("more known traitors than traitors in the game");
        }
        long all = n == 64 ? -1L : (1L << n) - 1;
        long free = all & ~fixedTraitors & ~fixedFaithful;
        int[] freeIdx = new int[Long.bitCount(free)];
        int c = 0;
        for (int i = 0; i < n; i++) {
            if ((free & (1L << i)) != 0) {
                freeIdx[c++] = i;
            }
        }
        if (r > freeIdx.length) {
            throw new IllegalArgumentException("too few candidates for the remaining traitors");
        }
        double count = binomial(freeIdx.length, r);
        if (count > maxHypotheses) {
            throw new IllegalArgumentException("C(" + freeIdx.length + "," + r + ") = " + (long) count
                    + " assignments exceeds the enumeration limit " + maxHypotheses);
        }
        masks = new long[(int) count];
        int[] pick = new int[r];
        for (int i = 0; i < r; i++) {
            pick[i] = i;
        }
        int m = 0;
        while (true) {
            long mask = fixedTraitors;
            for (int i = 0; i < r; i++) {
                mask |= 1L << freeIdx[pick[i]];
            }
            masks[m++] = mask;
            int i = r - 1;
            while (i >= 0 && pick[i] == freeIdx.length - r + i) {
                i--;
            }
            if (i < 0) {
                break;
            }
            pick[i]++;
            for (int j = i + 1; j < r; j++) {
                pick[j] = pick[j - 1] + 1;
            }
        }
    }

    static double binomial(int n, int k) {
        double c = 1;
        for (int i = 0; i < k; i++) {
            c = c * (n - i) / (i + 1);
        }
        return Math.rint(c);
    }

    int players() {
        return n;
    }

    long[] masks() {
        return masks;
    }
}
