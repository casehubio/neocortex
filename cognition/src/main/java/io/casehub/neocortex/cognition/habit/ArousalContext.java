package io.casehub.neocortex.cognition.habit;

public record ArousalContext(double currentArousal, double baselineArousal) {
    public double delta() {
        return currentArousal - baselineArousal;
    }
}
