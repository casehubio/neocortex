package io.casehub.neocortex.cognitive;

/**
 * Per-agent tuning for search budget activation functions.
 * <p>
 * Each of the four search budget parameters (breadth, laterality, depth,
 * convergence) has a parameterised logistic activation function
 * {@code 1/(1+exp(-k*(x-x0)))} where k controls steepness and x0 the
 * midpoint. This generalises CapsSettler's bare logistic (equivalent to
 * k=1, x0=0) following Mischel & Shoda (1995).
 * <p>
 * Default steepness k=6.0 calibrated from CapsSettler logistic range.
 * Default midpoint x0=0.5 from {@code AppraisalThresholds.driveActivationThreshold}.
 * Depth uses lower k=3.0 for near-linear mid-range — Conscientiousness-driven
 * systematic search is more linearly graded with effort.
 *
 * @param lateralityThreatFloor threat intensity above which laterality clamps
 *                              to 0 (Frijda, 1986 approach/avoidance)
 * @param pathologicalThreshold anxiousness + habituation failure sum above which
 *                              convergence collapses to 0 (Davis & Nolen-Hoeksema, 1998)
 * @param channelModulation     nullable curiosity channel modulation magnitudes;
 *                              null disables channel-based search budget modulation
 * @see io.casehub.neocortex.cognitive.HabituationConfig
 */
public record SearchBudgetConfig(
        double breadthSteepness,
        double breadthMidpoint,
        double lateralitySteepness,
        double lateralityMidpoint,
        double lateralityThreatFloor,
        double depthSteepness,
        double depthMidpoint,
        double convergenceSteepness,
        double convergenceMidpoint,
        double pathologicalThreshold,
        ChannelModulationConfig channelModulation) {

    public SearchBudgetConfig {
        validateSteepness("breadthSteepness", breadthSteepness);
        validateSteepness("lateralitySteepness", lateralitySteepness);
        validateSteepness("depthSteepness", depthSteepness);
        validateSteepness("convergenceSteepness", convergenceSteepness);
        validateUnit("breadthMidpoint", breadthMidpoint);
        validateUnit("lateralityMidpoint", lateralityMidpoint);
        validateUnit("depthMidpoint", depthMidpoint);
        validateUnit("convergenceMidpoint", convergenceMidpoint);
        validateUnit("lateralityThreatFloor", lateralityThreatFloor);
        if (pathologicalThreshold < 0.0) {
            throw new IllegalArgumentException("pathologicalThreshold must be >= 0, got " + pathologicalThreshold);
        }
    }

    public static SearchBudgetConfig defaults() {
        return new SearchBudgetConfig(6.0, 0.5, 6.0, 0.5, 0.7, 3.0, 0.5, 6.0, 0.5, 1.4, null);
    }

    private static void validateSteepness(String name, double value) {
        if (value <= 0.0) {throw new IllegalArgumentException(name + " must be > 0, got " + value);}
    }

    private static void validateUnit(String name, double value) {
        if (value < 0.0 || value > 1.0) {throw new IllegalArgumentException(name + " must be in [0,1], got " + value);}
    }
}
