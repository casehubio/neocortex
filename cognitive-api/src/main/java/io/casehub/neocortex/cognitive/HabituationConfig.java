package io.casehub.neocortex.cognitive;

/**
 * Per-agent habituation parameters. (A per-domain modulation map was removed on 2026-12-12, B7: it was derived from
 * goal keywords, read by nothing, and had no source.)
 */
public record HabituationConfig(
        double habituationRate,
        double noveltyThreshold,
        double repetitionTolerance) {

    public static HabituationConfig defaults() {
        return new HabituationConfig(0.2, 0.3, 5.0);
    }
}
