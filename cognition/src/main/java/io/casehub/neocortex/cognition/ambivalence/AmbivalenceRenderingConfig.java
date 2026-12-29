package io.casehub.neocortex.cognition.ambivalence;

public record AmbivalenceRenderingConfig(
    double renderingThreshold,
    int maxRendered
) {
    public static AmbivalenceRenderingConfig defaults() {
        return new AmbivalenceRenderingConfig(0.3, 3);
    }
}
