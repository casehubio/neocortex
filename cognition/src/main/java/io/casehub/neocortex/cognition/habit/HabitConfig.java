package io.casehub.neocortex.cognition.habit;

public record HabitConfig(
        boolean enabled,
        int habitThreshold,
        double arousalOnset,
        double arousalWidth,
        double automaticBand,
        double pullBand,
        double fingerprintRetention
) {
    public static HabitConfig defaults() {
        return new HabitConfig(false, 10, 0.3, 0.3, 0.7, 0.3, 0.85);
    }
}
