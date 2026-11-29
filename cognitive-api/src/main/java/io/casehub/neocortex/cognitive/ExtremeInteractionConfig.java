package io.casehub.neocortex.cognitive;

/**
 * Per-agent tuning for how personality modulates search budget activation
 * at extreme motivation intensity.
 * <p>
 * Decay values control the rate of exponential decline past the parameter's
 * peak threshold. Zero decay means the parameter is protected (no decline).
 * Amplification rates scale drive modulations past the peak: positive amplifies,
 * negative compresses.
 * <p>
 * Each parameter can have its own peak threshold (after the Yerkes-Dodson law as it is
 * usually read: harder tasks peak at lower arousal; the 1908 study varied shock strength
 * and discrimination difficulty). The exponential decline and all values are design choices. When a per-parameter peak is null,
 * the global {@link SearchBudgetConfig#extremePeak()} is used as fallback.
 *
 * @param depthDecay               exponential decay rate for depth past peak (Yerkes-Dodson)
 * @param breadthDecay             exponential decay rate for breadth past peak (Easterbrook 1959)
 * @param lateralityDecay          exponential decay rate for laterality past peak
 * @param convergenceDecay         exponential decay rate for convergence past peak
 * @param depthAmplification       drive modulation scaling rate for depth
 * @param breadthAmplification     drive modulation scaling rate for breadth
 * @param lateralityAmplification  drive modulation scaling rate for laterality
 * @param convergenceAmplification drive modulation scaling rate for convergence
 * @param depthPeak                per-parameter peak for depth, null = use global
 * @param breadthPeak              per-parameter peak for breadth, null = use global
 * @param lateralityPeak           per-parameter peak for laterality, null = use global
 * @param convergencePeak          per-parameter peak for convergence, null = use global
 * @param amplificationThreshold   intensity threshold where drive modulation scaling
 *                                 activates, null = use resolved per-parameter peak
 */
public record ExtremeInteractionConfig(
        double depthDecay,
        double breadthDecay,
        double lateralityDecay,
        double convergenceDecay,
        double depthAmplification,
        double breadthAmplification,
        double lateralityAmplification,
        double convergenceAmplification,
        Double depthPeak,
        Double breadthPeak,
        Double lateralityPeak,
        Double convergencePeak,
        Double amplificationThreshold) {

    public ExtremeInteractionConfig {
        validateNonNegative("depthDecay", depthDecay);
        validateNonNegative("breadthDecay", breadthDecay);
        validateNonNegative("lateralityDecay", lateralityDecay);
        validateNonNegative("convergenceDecay", convergenceDecay);
        validatePeak("depthPeak", depthPeak);
        validatePeak("breadthPeak", breadthPeak);
        validatePeak("lateralityPeak", lateralityPeak);
        validatePeak("convergencePeak", convergencePeak);
        validatePeak("amplificationThreshold", amplificationThreshold);
    }

    /**
     * Approximates a moderate personality: conscientiousness ~0.5,
     * openness ~0.5, anxiousness ~0.3. Depth protected (decay=0),
     * breadth narrows moderately (1.5), laterality narrows faster (2.0),
     * convergence slightly compressed (0.5). All per-parameter peaks null
     * (fall back to global extremePeak).
     */
    public static ExtremeInteractionConfig defaults() {
        return new ExtremeInteractionConfig(
                0.0, 1.5, 2.0, 0.5,
                0.5, -1.0, -0.8, -1.5,
                null, null, null, null, null);
    }

    public double depthPeakOrDefault(double fallback) {
        return depthPeak != null ? depthPeak : fallback;
    }

    public double breadthPeakOrDefault(double fallback) {
        return breadthPeak != null ? breadthPeak : fallback;
    }

    public double lateralityPeakOrDefault(double fallback) {
        return lateralityPeak != null ? lateralityPeak : fallback;
    }

    public double convergencePeakOrDefault(double fallback) {
        return convergencePeak != null ? convergencePeak : fallback;
    }

    public double amplificationThresholdOrDefault(double fallback) {
        return amplificationThreshold != null ? amplificationThreshold : fallback;
    }


    public ExtremeInteractionConfig withDepthDecay(double v) {
        return new ExtremeInteractionConfig(v, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withBreadthDecay(double v) {
        return new ExtremeInteractionConfig(depthDecay, v, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withLateralityDecay(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, v, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withConvergenceDecay(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, v, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withDepthAmplification(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, v, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withBreadthAmplification(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, v, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withLateralityAmplification(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, v, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withConvergenceAmplification(double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, v, depthPeak, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withDepthPeak(Double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, v, breadthPeak, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withBreadthPeak(Double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, v, lateralityPeak, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withLateralityPeak(Double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, v, convergencePeak, amplificationThreshold);
    }

    public ExtremeInteractionConfig withConvergencePeak(Double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, v, amplificationThreshold);
    }

    public ExtremeInteractionConfig withAmplificationThreshold(Double v) {
        return new ExtremeInteractionConfig(depthDecay, breadthDecay, lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification, lateralityAmplification, convergenceAmplification, depthPeak, breadthPeak, lateralityPeak, convergencePeak, v);
    }


    private static void validateNonNegative(String name, double value) {
        if (value < 0.0) {
            throw new IllegalArgumentException(name + " must be >= 0, got " + value);
        }
    }

    private static void validatePeak(String name, Double value) {
        if (value != null && (value < 0.0 || value > 1.0)) {
            throw new IllegalArgumentException(name + " must be in [0,1], got " + value);
        }
    }
}
