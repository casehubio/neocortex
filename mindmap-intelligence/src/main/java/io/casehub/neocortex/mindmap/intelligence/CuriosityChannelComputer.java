package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognition.drive.CuriosityChannel;

import java.util.List;

/**
 * Derives four-channel curiosity state from the gap distribution and personality.
 *
 * <ul>
 *   <li><b>Focus (Berlyne 1960):</b> specific curiosity is directed at one piece of missing
 *       information, diversive curiosity is a broad search for stimulation. Focus is
 *       {@code SPECIFIC} when one gap dominates — the strongest gap is at least
 *       {@value #DOMINANCE_RATIO}× the next — and {@code DIVERSIVE} when the strongest gaps
 *       are of similar size. The ratio does not depend on how many gaps there are; the old
 *       rule (normalised entropy of the top five, threshold 0.6) was DIVERSIVE for any five
 *       gaps above the 0.1 floor, however unequal.</li>
 *   <li><b>Gap proximity (Loewenstein 1994):</b> how partial the knowledge behind the
 *       dominant gap is — its partial-knowledge entropy (peaks when about half is known) —
 *       times its share of the top two intensities, {@code H1 · I1/(I1+I2)}. High when one
 *       half-known gap stands out, diluted when attention is split between gaps.</li>
 *   <li><b>Comprehension (Silvia 2006, coping potential):</b> intensity-weighted mean of how
 *       much of each top gap's structure is already known. Novelty one can make sense of is
 *       interesting; novelty one cannot is confusing.</li>
 *   <li><b>Hedonic tone (Litman 2005):</b> personality sets the baseline (openness towards
 *       I-type, neuroticism towards D-type); a dominant gap that is felt as a need — on the
 *       way to a goal, or a tip-of-the-tongue state (Litman, Hutchins &amp; Russon 2005) —
 *       pushes towards D-type deprivation.</li>
 * </ul>
 *
 * <p>{@value #DOMINANCE_RATIO}, the top-5 comprehension window and the deprivation gain
 * {@value #DEPRIVATION_GAIN} are design heuristics.
 */
public class CuriosityChannelComputer {

    static final double DOMINANCE_RATIO = 2.0;
    static final double DEPRIVATION_GAIN = 0.3;
    private static final int COMPREHENSION_WINDOW = 5;
    private static final double BLENDED_LOW = 0.3;
    private static final double BLENDED_HIGH = 0.7;

    /**
     * Compute four-channel curiosity state from gap scores.
     *
     * @param gaps             information gap scores from InformationGapDetector (sorted by intensity descending)
     * @param deprivationBias  personality-derived D-type bias in [0,1] where 0=pure I-type, 1=pure D-type
     * @return four-channel curiosity state, or null if no gaps
     */
    public CuriosityChannel compute(List<InformationGapScore> gaps, double deprivationBias) {
        if (gaps == null || gaps.isEmpty()) return null;

        var sorted = gaps.stream()
                .sorted((a, b) -> Double.compare(b.gapIntensity(), a.gapIntensity()))
                .toList();
        InformationGapScore top = sorted.get(0);
        double i1 = top.gapIntensity();
        double i2 = sorted.size() > 1 ? sorted.get(1).gapIntensity() : 0.0;

        CuriosityChannel.FocusType focus = sorted.size() == 1 || i2 <= 0.0 || i1 >= DOMINANCE_RATIO * i2
                ? CuriosityChannel.FocusType.SPECIFIC
                : CuriosityChannel.FocusType.DIVERSIVE;

        double share = i1 + i2 > 0.0 ? i1 / (i1 + i2) : 1.0;
        double gapProximity = clamp(Math.min(1.0, top.entropy()) * share);

        double comprehension = deriveComprehension(sorted.stream().limit(COMPREHENSION_WINDOW).toList());

        double felt = top.gapType() == InformationGapScore.GapType.TIP_OF_TONGUE
                ? 1.0 : top.goalRelevance();
        double effectiveDeprivation = clamp(deprivationBias + DEPRIVATION_GAIN * i1 * felt);
        CuriosityChannel.HedonicType hedonic = deriveHedonic(effectiveDeprivation);

        return new CuriosityChannel(hedonic, comprehension, focus, gapProximity);
    }

    private CuriosityChannel.HedonicType deriveHedonic(double deprivation) {
        if (deprivation <= BLENDED_LOW) return CuriosityChannel.HedonicType.I_TYPE;
        if (deprivation >= BLENDED_HIGH) return CuriosityChannel.HedonicType.D_TYPE;
        return CuriosityChannel.HedonicType.BLENDED;
    }

    private double deriveComprehension(List<InformationGapScore> gaps) {
        double weight = 0.0;
        double sum = 0.0;
        for (var g : gaps) {
            weight += g.gapIntensity();
            sum += g.gapIntensity() * g.completeness();
        }
        return weight > 0.0 ? clamp(sum / weight) : 0.5;
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
