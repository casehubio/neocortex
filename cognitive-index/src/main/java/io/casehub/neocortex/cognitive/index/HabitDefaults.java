package io.casehub.neocortex.cognitive.index;

/**
 * Per-agent habit formation defaults derived from disposition profile.
 * Null fields fall back to the global HabitConfig.
 */
public record HabitDefaults(
        Integer habitThreshold,
        Double arousalOnset,
        Double arousalWidth
) {
    public HabitDefaults {
        if (habitThreshold != null && habitThreshold <= 0)
            throw new IllegalArgumentException("habitThreshold must be positive, got " + habitThreshold);
        if (arousalOnset != null && (arousalOnset < 0.0 || arousalOnset > 1.0))
            throw new IllegalArgumentException("arousalOnset must be in [0,1], got " + arousalOnset);
        if (arousalWidth != null && (arousalWidth < 0.0 || arousalWidth > 1.0))
            throw new IllegalArgumentException("arousalWidth must be in [0,1], got " + arousalWidth);
    }

    public static HabitDefaults defaults() {
        return new HabitDefaults(null, null, null);
    }
}
