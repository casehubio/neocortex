package io.casehub.neocortex.cognition.appraisal;

/**
 * Thresholds for drive activation and concern salience in the appraisal pipeline.
 *
 * Basis:
 * - driveActivationThreshold (0.5): design choice, the midpoint of [0,1] — a drive must be more
 *   active than not to be foregrounded. Mischel & Shoda (1995) give no threshold value.
 * - concernSalienceThreshold (0.1): design choice. The principle that active concerns make
 *   related stimuli more salient is Klinger's current concerns theory (Klinger 1971; Klinger &
 *   Cox 2004); the low value is ours.
 * - tokenMinLength (3): Filters stop words (a, an, in, of, to) from keyword overlap.
 *   Standard NLP preprocessing; not literature-specific.
 */
public record AppraisalThresholds(
        double driveActivationThreshold,
        double concernSalienceThreshold,
        int tokenMinLength) {

    public static AppraisalThresholds defaults() {
        return new AppraisalThresholds(0.5, 0.1, 3);
    }
}
