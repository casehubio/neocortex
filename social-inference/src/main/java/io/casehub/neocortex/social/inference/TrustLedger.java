package io.casehub.neocortex.social.inference;

import java.util.ArrayList;
import java.util.List;

/**
 * Directed dyadic trust as seen by one observer: trust[a][b] is how far a appears to have reason to trust b,
 * from b's acts toward a. Co-operation raises it proportionally to the remaining headroom; a hostile act lowers it
 * proportionally to what is there, more steeply, and more steeply again after a run of co-operation (a betrayal).
 */
final class TrustLedger {

    private final TrustParameters p;
    private final double[][] trust;
    private final int[][] coops;
    private final int[][] hostiles;
    private final List<List<List<Integer>>> streak;   // [truster][trustee] -> coop event indices since last hostile act
    private final List<List<List<Integer>>> allCoop;  // [truster][trustee] -> every coop event index
    private final List<int[]> betrayals = new ArrayList<>(); // {betrayer, betrayed, eventIndex}
    private final List<List<Integer>> betrayalSupport = new ArrayList<>();
    private final List<double[]> betrayalTrust = new ArrayList<>();

    TrustLedger(int n, TrustParameters p) {
        this.p = p;
        trust = new double[n][n];
        coops = new int[n][n];
        hostiles = new int[n][n];
        streak = new ArrayList<>();
        allCoop = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            List<List<Integer>> s = new ArrayList<>();
            List<List<Integer>> a = new ArrayList<>();
            for (int j = 0; j < n; j++) {
                trust[i][j] = p.initial();
                s.add(new ArrayList<>());
                a.add(new ArrayList<>());
            }
            streak.add(s);
            allCoop.add(a);
        }
    }

    void cooperate(int truster, int trustee, int eventIndex) {
        if (truster == trustee) {
            return;
        }
        trust[truster][trustee] += p.gainUp() * (1.0 - trust[truster][trustee]);
        coops[truster][trustee]++;
        streak.get(truster).get(trustee).add(eventIndex);
        allCoop.get(truster).get(trustee).add(eventIndex);
    }

    void hostile(int truster, int trustee, int eventIndex) {
        if (truster == trustee) {
            return;
        }
        List<Integer> run = streak.get(truster).get(trustee);
        boolean betrayal = run.size() >= p.betrayalStreak();
        double before = trust[truster][trustee];
        double rate = betrayal ? Math.min(0.95, p.gainDown() * p.betrayalMultiplier()) : p.gainDown();
        trust[truster][trustee] = before - rate * before;
        hostiles[truster][trustee]++;
        if (betrayal) {
            betrayals.add(new int[]{trustee, truster, eventIndex});
            betrayalSupport.add(List.copyOf(run));
            betrayalTrust.add(new double[]{before, trust[truster][trustee]});
        }
        run.clear();
    }

    double trust(int truster, int trustee) {
        return trust[truster][trustee];
    }

    int cooperations(int truster, int trustee) {
        return coops[truster][trustee];
    }

    int hostilities(int truster, int trustee) {
        return hostiles[truster][trustee];
    }

    List<Integer> cooperationEvents(int truster, int trustee) {
        return allCoop.get(truster).get(trustee);
    }

    int betrayalCount() {
        return betrayals.size();
    }

    int[] betrayal(int i) {
        return betrayals.get(i);
    }

    List<Integer> betrayalSupport(int i) {
        return betrayalSupport.get(i);
    }

    double[] betrayalTrust(int i) {
        return betrayalTrust.get(i);
    }
}
