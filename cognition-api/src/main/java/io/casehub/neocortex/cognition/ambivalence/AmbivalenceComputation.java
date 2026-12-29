package io.casehub.neocortex.cognition.ambivalence;

public final class AmbivalenceComputation {

    public static double intensity(Double pleasure, Double arousal, Double dominance) {
        double p = pleasure != null ? pleasure : 0;
        double a = arousal != null ? arousal : 0;
        double d = dominance != null ? dominance : 0;
        return Math.sqrt(p * p + a * a + d * d);
    }

    public static double griffinAmbivalence(double approachIntensity,
                                             double avoidanceIntensity) {
        return (approachIntensity + avoidanceIntensity) / 2.0
               - Math.abs(approachIntensity - avoidanceIntensity);
    }

    private AmbivalenceComputation() {}
}
