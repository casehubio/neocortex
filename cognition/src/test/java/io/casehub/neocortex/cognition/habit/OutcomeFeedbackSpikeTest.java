package io.casehub.neocortex.cognition.habit;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class OutcomeFeedbackSpikeTest {

    private static final double DEFAULT_EMA_RETENTION = 0.5;
    private static final double DEFAULT_AROUSAL_ONSET = 0.3;
    private static final double DEFAULT_AROUSAL_WIDTH = 0.3;

    @Test
    void formationSpeedModulation_boostedStrengthScaling() {
        double cautionFloor = 0.5;
        double emaRetention = DEFAULT_EMA_RETENTION;
        int passes = 20;
        double settledStrength = 0.6;
        double boostCap = 0.5;
        int reinforcementScale = 20;

        System.out.println("Boosted-strength scaling (cautionFloor=" + cautionFloor + "):");
        System.out.printf("%-6s %-12s %-12s %-12s %-12s%n", "Pass", "Good(1.0)", "Mid(0.5)", "Bad(0.0)", "Terrible(0.1)");

        double sGood = 0, sMid = 0, sBad = 0, sTerrible = 0;
        for (int i = 1; i <= passes; i++) {
            double boost = Math.min(boostCap, Math.log1p(i) / Math.log1p(reinforcementScale));
            double boosted = Math.min(1.0, settledStrength * (1 + boost));
            sGood     = emaUpdate(sGood,     boosted * outcomeModulation(1.0, cautionFloor), emaRetention);
            sMid      = emaUpdate(sMid,      boosted * outcomeModulation(0.5, cautionFloor), emaRetention);
            sBad      = emaUpdate(sBad,      boosted * outcomeModulation(0.0, cautionFloor), emaRetention);
            sTerrible = emaUpdate(sTerrible, boosted * outcomeModulation(0.1, cautionFloor), emaRetention);
            System.out.printf("%-6d %-12.4f %-12.4f %-12.4f %-12.4f%n", i, sGood, sMid, sBad, sTerrible);
        }
        assertTrue(sGood > sMid, "good > mid");
        assertTrue(sMid > sBad, "mid > bad");
        assertTrue(sTerrible > sBad, "terrible(0.1) > bad(0.0) — higher ema means better outcomes");
        assertTrue(sBad < sGood * 0.8, "bad should be meaningfully lower than good");
    }

    @Test
    void formationSpeedModulation_cautionFloorSweep() {
        double emaRetention = DEFAULT_EMA_RETENTION;
        int passes = 15;
        double settledStrength = 0.6;
        double boostCap = 0.5;
        int reinforcementScale = 20;

        System.out.println("Caution floor sweep (after 15 passes, bad outcomes ema=0.0):");
        System.out.printf("%-8s %-12s %-12s %-12s %-12s%n", "Floor", "Good Str", "Bad Str", "Ratio", "Rel delta");
        for (double floor : new double[]{0.3, 0.4, 0.5, 0.6, 0.7, 0.8}) {
            double sGood = 0, sBad = 0;
            for (int i = 1; i <= passes; i++) {
                double boost = Math.min(boostCap, Math.log1p(i) / Math.log1p(reinforcementScale));
                double boosted = Math.min(1.0, settledStrength * (1 + boost));
                sGood = emaUpdate(sGood, boosted * outcomeModulation(1.0, floor), emaRetention);
                sBad  = emaUpdate(sBad,  boosted * outcomeModulation(0.0, floor), emaRetention);
            }
            System.out.printf("%-8.1f %-12.4f %-12.4f %-12.4f %-12.4f%n", floor, sGood, sBad, sBad / sGood, sGood - sBad);
        }
    }

    @Test
    void formationSpeedModulation_retentionOnlyIsWeak() {
        double modulationRange = 0.3;
        double settledStrength = 0.6;
        System.out.println("BASELINE: retention-only modulation (for comparison):");
        System.out.printf("%-6s %-12s %-12s%n", "Pass", "Good(ret=0.5)", "Bad(ret=0.8)");
        double sGood = 0, sBad = 0;
        for (int i = 1; i <= 25; i++) {
            sGood = emaUpdate(sGood, settledStrength, effectiveRetention(1.0, modulationRange));
            sBad  = emaUpdate(sBad,  settledStrength, effectiveRetention(0.0, modulationRange));
            System.out.printf("%-6d %-12.4f %-12.4f%n", i, sGood, sBad);
        }
        double diff = Math.abs(sGood - sBad) / sGood;
        System.out.printf("Final difference: %.2f%% — retention-only is too weak%n", diff * 100);
        assertTrue(diff < 0.01, "retention modulation alone converges to same value");
    }

    @Test
    void arousalThresholdModulation_badOutcomesLowerOnset() {
        double maxOnsetReduction = 0.15;
        System.out.println("Arousal onset modulation:");
        System.out.printf("%-12s %-12s %-20s%n", "OutcomeEma", "Eff.Onset", "Band at arousal=0.2");
        for (double ema : new double[]{1.0, 0.8, 0.5, 0.2, 0.0}) {
            double effOnset = effectiveArousalOnset(ema, maxOnsetReduction);
            double gate = arousalGate(0.2, effOnset, DEFAULT_AROUSAL_WIDTH);
            String band = gate > 0.7 ? "automatic" : gate > 0.3 ? "pull-toward" : "tendency";
            System.out.printf("%-12.1f %-12.4f %-20s (gate=%.4f)%n", ema, effOnset, band, gate);
        }
        double goodOnset = effectiveArousalOnset(1.0, maxOnsetReduction);
        double badOnset  = effectiveArousalOnset(0.0, maxOnsetReduction);
        assertEquals(DEFAULT_AROUSAL_ONSET, goodOnset, 1e-9);
        assertTrue(badOnset < goodOnset);
        assertTrue(badOnset >= DEFAULT_AROUSAL_ONSET - maxOnsetReduction);
    }

    @Test
    void arousalThresholdModulation_reliabilityComparison() {
        String fingerprint = "physical_threat:0.80|powerlessness:0.30";
        Map<String, Double> currentVector = Map.of("physical_threat", 0.8, "powerlessness", 0.3);
        int sourceCount = 15;
        double strength = 0.75;
        double maxOnsetReduction = 0.15;
        System.out.println("Habit reliability under different outcome histories:");
        System.out.printf("%-12s %-12s %-12s %-12s%n", "OutcomeEma", "ArousalD=0", "ArousalD=.2", "ArousalD=.4");
        for (double ema : new double[]{1.0, 0.7, 0.4, 0.1}) {
            double onset = effectiveArousalOnset(ema, maxOnsetReduction);
            HabitConfig cfg = new HabitConfig(true, 10, onset, DEFAULT_AROUSAL_WIDTH, 0.7, 0.3, 0.15);
            double r0 = HabitReliabilityComputer.compute(currentVector, fingerprint, sourceCount, strength, new ArousalContext(0, 0), cfg);
            double r2 = HabitReliabilityComputer.compute(currentVector, fingerprint, sourceCount, strength, new ArousalContext(0.2, 0), cfg);
            double r4 = HabitReliabilityComputer.compute(currentVector, fingerprint, sourceCount, strength, new ArousalContext(0.4, 0), cfg);
            System.out.printf("%-12.1f %-12.4f %-12.4f %-12.4f%n", ema, r0, r2, r4);
        }
    }

    @Test
    void combinedEffect_formationAndArousal() {
        double cautionFloor = 0.5;
        double maxOnsetReduction = 0.15;
        double emaRetention = DEFAULT_EMA_RETENTION;
        int passes = 15;
        double settledStrength = 0.6;
        double boostCap = 0.5;
        int reinforcementScale = 20;
        Map<String, Double> currentVector = Map.of("physical_threat", 0.8);
        String fingerprint = "physical_threat:0.80";
        int sourceCount = 15;
        System.out.println("Combined effect: formation speed (boosted scaling) + arousal threshold");
        System.out.printf("%-10s %-10s %-12s %-12s %-12s%n", "Outcome", "Strength", "Reliability", "Band", "Notes");
        for (double ema : new double[]{1.0, 0.7, 0.5, 0.3, 0.0}) {
            double strength = 0;
            for (int i = 1; i <= passes; i++) {
                double boost = Math.min(boostCap, Math.log1p(i) / Math.log1p(reinforcementScale));
                double boosted = Math.min(1.0, settledStrength * (1 + boost));
                strength = emaUpdate(strength, boosted * outcomeModulation(ema, cautionFloor), emaRetention);
            }
            double onset = effectiveArousalOnset(ema, maxOnsetReduction);
            HabitConfig config = new HabitConfig(true, 10, onset, DEFAULT_AROUSAL_WIDTH, 0.7, 0.3, 0.15);
            double reliability = HabitReliabilityComputer.compute(currentVector, fingerprint, sourceCount, strength, new ArousalContext(0.15, 0), config);
            String band = reliability > 0.7 ? "automatic" : reliability > 0.3 ? "pull-toward" : "tendency";
            String notes = ema == 1.0 ? "stable" : ema == 0.7 ? "mostly good" : ema == 0.5 ? "mixed" : ema == 0.3 ? "mostly bad" : "volatile";
            System.out.printf("%-10.1f %-10.4f %-12.4f %-12s %-12s%n", ema, strength, reliability, band, notes);
        }
    }

    @Test
    void outcomeEmaUpdate_convergenceProfile() {
        double outcomeRetention = 0.8;
        System.out.println("Outcome EMA convergence (retention=0.8):");
        System.out.printf("%-6s %-12s %-12s %-12s%n", "Pass", "AllGood", "AllBad", "Mixed(.6/.4)");
        double emaGood = 1.0, emaBad = 1.0, emaMixed = 1.0;
        for (int i = 1; i <= 20; i++) {
            emaGood  = emaGood  * outcomeRetention + 1.0 * (1 - outcomeRetention);
            emaBad   = emaBad   * outcomeRetention + 0.1 * (1 - outcomeRetention);
            double mixedRate = (i % 5 < 3) ? 0.8 : 0.2;
            emaMixed = emaMixed * outcomeRetention + mixedRate * (1 - outcomeRetention);
            System.out.printf("%-6d %-12.4f %-12.4f %-12.4f%n", i, emaGood, emaBad, emaMixed);
        }
        assertTrue(emaGood > 0.95);
        assertTrue(emaBad < 0.3);
    }

    private static double outcomeModulation(double outcomeEma, double cautionFloor) {
        return cautionFloor + outcomeEma * (1 - cautionFloor);
    }
    private static double effectiveRetention(double outcomeEma, double modulationRange) {
        return DEFAULT_EMA_RETENTION + (1 - outcomeEma) * modulationRange;
    }
    private static double emaUpdate(double current, double incoming, double retention) {
        return current * retention + incoming * (1 - retention);
    }
    private static double effectiveArousalOnset(double outcomeEma, double maxReduction) {
        return DEFAULT_AROUSAL_ONSET - (1 - outcomeEma) * maxReduction;
    }
    private static double arousalGate(double arousalDelta, double onset, double width) {
        return 1.0 - HabitReliabilityComputer.smoothstep((arousalDelta - onset) / width);
    }
}
