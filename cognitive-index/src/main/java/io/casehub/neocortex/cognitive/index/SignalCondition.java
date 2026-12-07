package io.casehub.neocortex.cognitive.index;

public record SignalCondition(Double min, Double max) {
    public boolean isSatisfied(double value) {
        if (min != null && value < min) return false;
        if (max != null && value > max) return false;
        return true;
    }
}
