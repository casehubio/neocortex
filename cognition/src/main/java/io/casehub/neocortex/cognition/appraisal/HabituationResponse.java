package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.PadProjection;

import java.time.Duration;
import java.util.List;

/**
 * Response decrement to a repeated stimulus (Thompson &amp; Spencer 1966; Rankin et al. 2009).
 *
 * <p>Three of the defining properties of habituation are modelled:
 * <ul>
 *   <li>the response falls off exponentially with repetition;</li>
 *   <li>weak responses habituate faster and strong ones little or not at all, so the same
 *       mild annoyance fades while a real threat keeps its force;</li>
 *   <li>the response recovers when the stimulus is withheld (spontaneous recovery).</li>
 * </ul>
 * The per-repetition rate comes from the agent's derived habituation rate. The recovery
 * half-life is a design value; the literature gives the phenomenon, not a constant.
 */
public final class HabituationResponse {

    /** Time for half of the accumulated habituation to wear off when the stimulus stops. */
    public static final Duration RECOVERY_HALF_LIFE = Duration.ofMinutes(30);

    private HabituationResponse() {}

    /**
     * Repetitions that still count after a gap of {@code sinceLastSeen}.
     */
    public static double effectiveRepetitions(int priorCount, Duration sinceLastSeen) {
        if (priorCount <= 0) {return 0.0;}
        if (sinceLastSeen == null || sinceLastSeen.isNegative() || sinceLastSeen.isZero()) {return priorCount;}
        double halfLives = (double) sinceLastSeen.toMillis() / RECOVERY_HALF_LIFE.toMillis();
        return priorCount * Math.pow(0.5, halfLives);
    }

    /**
     * Fraction of the un-habituated response that remains.
     *
     * @param intensity   the response's own strength in [0, 1]; a response at 1 does not habituate
     * @param repetitions earlier presentations that still count
     * @param rate        the agent's habituation rate in [0, 1]
     */
    public static double remainingFraction(double intensity, double repetitions, double rate) {
        double r = Math.max(0.0, Math.min(1.0, rate));
        double i = Math.max(0.0, Math.min(1.0, intensity));
        if (repetitions <= 0 || r == 0.0) {return 1.0;}
        return Math.pow(1.0 - r * (1.0 - i), repetitions);
    }

    /** The appraisal with each emotion reduced by its own habituation. */
    public static AppraisalResult apply(AppraisalResult result, double repetitions, double rate) {
        if (repetitions <= 0 || result.emotions().isEmpty()) {return result;}
        List<CognitiveEmotion> reduced = result.emotions().stream().map(e -> {
            double f = remainingFraction(e.intensity(), repetitions, rate);
            var pad = e.pad();
            var scaledPad = pad != null
                            ? new PadProjection(pad.pleasure() * f, pad.arousal() * f, pad.dominance() * f)
                            : null;
            return new CognitiveEmotion(e.type(), e.intensity() * f, e.subjectId(), e.onset(), e.source(), scaledPad);
        }).toList();
        return new AppraisalResult(reduced, result.actionTendencies(), result.updatedHabituation(),
                                   result.narrative(), result.secDimensions());
    }
}
