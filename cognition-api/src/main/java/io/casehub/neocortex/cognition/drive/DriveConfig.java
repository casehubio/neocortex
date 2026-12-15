package io.casehub.neocortex.cognition.drive;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Configuration for drive composition and modulation.
 * <p>
 * Controls how raw drive intensities are modulated by mood and
 * personality, and how the composite drive score is computed.
 * The modulation model follows Self-Determination Theory's distinction
 * between intrinsic drives (curiosity, competence, autonomy) and
 * social drives (affiliation).
 * <p>
 * Parameter interactions: moodPleasureModulation is applied at full
 * strength to AFFILIATION and COMPETENCE drives, and at
 * secondaryPleasureModulationFactor strength to CURIOSITY and AUTONOMY.
 * moodArousalModulation applies uniformly to all drives.
 * personalityModulationStrength scales disposition-based adjustments.
 * The axisWeights determine composite drive score relative contributions.
 *
 * @see Deci, E.L. & Ryan, R.M. (2000). The "what" and "why" of goal
 * pursuits: Human needs and the self-determination of behavior.
 * Psychological Inquiry, 11(4), 227-268.
 */
public record DriveConfig(
        Map<DriveAxis, Double> axisWeights,
        double changeThreshold,
        double moodPleasureModulation,
        double moodArousalModulation,
        double personalityModulationStrength,
        double maxIntensity,
        double minIntensity,
        double affiliationDecayThreshold,
        Duration affiliationStaleDuration,
        double autonomyConfidenceFloor,
        double narrativeModulationStrength,
        double subThoughtModulationStrength,

        /**
         * Scaling factor for mood pleasure modulation on drives that are
         * not directly pleasure-linked (CURIOSITY, AUTONOMY).
         *
         * AFFILIATION and COMPETENCE receive the full moodPleasureModulation
         * because positive affect directly facilitates social engagement and
         * perceived competence. Other drives receive a dampened version.
         *
         * Higher = non-social drives are equally affected by mood pleasure
         * (approaching 1.0 means same as social drives); lower = mood
         * pleasure barely affects non-social drives.
         * Related: moodPleasureModulation.
         *
         * Range: [0.0, 1.0]. Default 0.5 — half the pleasure modulation
         * strength, preventing mood from dominating non-social drives.
         */
        double secondaryPleasureModulationFactor,

        /**
         * How fast a drive level comes down when its newly composed value is lower than the last one. Only
         * falls are smoothed: a rise is taken at once.
         *
         * smoothed = new + (previous - new) * (1 - α)^(Δt / smoothingInterval)
         *
         * Δt is the time since the level being smoothed against was evaluated. α is the share of the gap
         * closed in one {@code smoothingInterval}: at one tick per interval this is
         * {@code α * new + (1-α) * previous}. With no time passed nothing fades. 1.0 = no smoothing.
         *
         * Range: [0.0, 1.0]. Default 0.3.
         *
         * PROVENANCE(drive.smoothing.inTime): first principles. The fall is counted in time, not in ticks:
         * how often a host ticks is not a fact about the character
         * (docs/research/2026-12-13-motive-system-protocol.md section 29).
         * PROVENANCE(drive.smoothing.alpha): unsourced. Not searched.
         * PROVENANCE(drive.smoothing.riseNotSmoothed): unsourced. Not searched. The earlier note gave
         * "threat activation is instant" as the reason, with no source.
         */
        double smoothingAlpha,

        /**
         * The interval for which {@code smoothingAlpha} is the share of a fall completed. Together they set
         * the time a met want takes to fade: at the defaults a falling level keeps half its excess after
         * 1.94 minutes.
         *
         * Default one minute.
         *
         * PROVENANCE(drive.smoothing.interval): unsourced. Not searched. One minute is the value at which
         * counting in time changes no recorded result: the long-run audit and the first real-model run
         * ticked about once a minute under the earlier per-tick law. One hour was tried first and made
         * drives in such hosts sixty times slower to subside
         * (docs/research/2026-12-13-motive-system-protocol.md section 30).
         */
        Duration smoothingInterval
) {
    public DriveConfig {
        Objects.requireNonNull(axisWeights, "axisWeights required");
        Objects.requireNonNull(affiliationStaleDuration, "affiliationStaleDuration required");
        axisWeights = Map.copyOf(axisWeights);
        if (changeThreshold < 0.0 || changeThreshold > 1.0) {
            throw new IllegalArgumentException("changeThreshold must be in [0.0, 1.0]");
        }
        if (maxIntensity < minIntensity) {throw new IllegalArgumentException("maxIntensity must be >= minIntensity");}
        if (minIntensity < 0.0) {throw new IllegalArgumentException("minIntensity must be >= 0.0");}
        if (maxIntensity > 1.0) {throw new IllegalArgumentException("maxIntensity must be <= 1.0");}
        if (smoothingAlpha < 0.0 || smoothingAlpha > 1.0) {throw new IllegalArgumentException("smoothingAlpha must be in [0.0, 1.0]");}
        Objects.requireNonNull(smoothingInterval, "smoothingInterval required");
        if (smoothingInterval.isZero() || smoothingInterval.isNegative()) {
            throw new IllegalArgumentException("smoothingInterval must be positive");
        }
    }

    /** The default {@link #smoothingInterval()}. */
    public static final Duration DEFAULT_SMOOTHING_INTERVAL = Duration.ofMinutes(1);

    /** As the canonical constructor, with {@link #DEFAULT_SMOOTHING_INTERVAL}. */
    public DriveConfig(Map<DriveAxis, Double> axisWeights, double changeThreshold, double moodPleasureModulation,
                       double moodArousalModulation, double personalityModulationStrength, double maxIntensity,
                       double minIntensity, double affiliationDecayThreshold, Duration affiliationStaleDuration,
                       double autonomyConfidenceFloor, double narrativeModulationStrength,
                       double subThoughtModulationStrength, double secondaryPleasureModulationFactor,
                       double smoothingAlpha) {
        this(axisWeights, changeThreshold, moodPleasureModulation, moodArousalModulation,
                personalityModulationStrength, maxIntensity, minIntensity, affiliationDecayThreshold,
                affiliationStaleDuration, autonomyConfidenceFloor, narrativeModulationStrength,
                subThoughtModulationStrength, secondaryPleasureModulationFactor, smoothingAlpha,
                DEFAULT_SMOOTHING_INTERVAL);
    }

    public static DriveConfig defaults() {
        return new DriveConfig(
                Map.of(DriveAxis.CURIOSITY, 1.0, DriveAxis.COMPETENCE, 1.0,
                       DriveAxis.AFFILIATION, 1.0, DriveAxis.AUTONOMY, 1.0),
                0.05, 0.3, 0.2, 0.25, 1.0, 0.0,
                0.5, Duration.ofHours(24), 0.6, 0.25, 0.6,
                0.5, 0.3);
    }
}
