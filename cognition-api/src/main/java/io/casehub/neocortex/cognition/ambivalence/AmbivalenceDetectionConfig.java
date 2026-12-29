package io.casehub.neocortex.cognition.ambivalence;

public record AmbivalenceDetectionConfig(
    boolean enabled,
    double minimumSignalThreshold,
    double decayRate,
    double resolutionThreshold,
    double renderingThreshold,
    int maxRendered
) {
    public static AmbivalenceDetectionConfig defaults() {
        return new AmbivalenceDetectionConfig(false, 0.3, 0.1, 0.15, 0.3, 3);
    }
}
