package io.casehub.neocortex.cognitive.index;

public record HabitDefaults(
        Integer habitThreshold,
        Double arousalOnset,
        Double arousalWidth,
        Double maxOnsetReduction
) {
    public static HabitDefaults empty() {
        return new HabitDefaults(null, null, null, null);
    }
}
