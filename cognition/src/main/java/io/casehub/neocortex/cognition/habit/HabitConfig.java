package io.casehub.neocortex.cognition.habit;

public record HabitConfig(
        boolean enabled,
        int habitThreshold,
        double arousalOnset,
        double arousalWidth,
        double automaticBand,
        double pullBand
) {
    public static HabitConfig defaults() {
        return new HabitConfig(false, 10, 0.3, 0.3, 0.7, 0.3);
    }

    public HabitConfig withOverrides(io.casehub.neocortex.cognitive.index.HabitDefaults overrides) {
        if (overrides == null) {return this;}
        return new HabitConfig(
                enabled,
                overrides.habitThreshold() != null ? overrides.habitThreshold() : habitThreshold,
                overrides.arousalOnset() != null ? overrides.arousalOnset() : arousalOnset,
                overrides.arousalWidth() != null ? overrides.arousalWidth() : arousalWidth,
                automaticBand,
                pullBand
        );
    }

}
