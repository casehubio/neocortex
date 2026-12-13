package io.casehub.neocortex.cognition.habit;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HabitReliabilityComputer {

    private HabitReliabilityComputer() {}

    public static Map<String, Double> parseFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) {return Collections.emptyMap();}
        var result = new LinkedHashMap<String, Double>();
        for (String part : fingerprint.split("\\|")) {
            int colon = part.lastIndexOf(':');
            if (colon > 0 && colon < part.length() - 1) {
                try {
                    result.put(part.substring(0, colon), Double.parseDouble(part.substring(colon + 1)));
                } catch (NumberFormatException ignored) {}
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
        double dot = 0, normA = 0, normB = 0;
        for (var e : a.entrySet()) {
            normA += e.getValue() * e.getValue();
            Double bv = b.get(e.getKey());
            if (bv != null) dot += e.getValue() * bv;
        }
        for (double v : b.values()) normB += v * v;
        return (normA == 0 || normB == 0) ? 0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public static double smoothstep(double x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        return x * x * (3 - 2 * x);
    }

    public static double compute(Map<String, Double> currentVector, String storedFingerprint,
                                 int sourceCount, double strength,
                                 ArousalContext arousal, HabitConfig config) {
        return compute(currentVector, storedFingerprint, sourceCount, strength, arousal, config, 1.0);
    }

    public static double compute(Map<String, Double> currentVector, String storedFingerprint,
                                 int sourceCount, double strength,
                                 ArousalContext arousal, HabitConfig config,
                                 double contextOutcomeEma) {
        Map<String, Double> fingerprint = parseFingerprint(storedFingerprint);
        if (fingerprint.isEmpty()) {return 0.0;}

        double contextMatch    = cosineSimilarity(currentVector, fingerprint);
        double experienceDepth = Math.min(1.0, sourceCount / (double) config.habitThreshold());
        double effectiveOnset = config.arousalOnset()
                                - (1 - contextOutcomeEma) * config.maxOnsetReduction();
        // PROVENANCE(habitReliability.arousalGate): unsourced — more felt arousal, less reliance on habit; register
        // entry in docs/research/provenance-register.yaml.
        double arousalGate = 1.0 - smoothstep((arousal.delta() - effectiveOnset) / config.arousalWidth());

        return contextMatch * experienceDepth * strength * arousalGate;
    }

}
