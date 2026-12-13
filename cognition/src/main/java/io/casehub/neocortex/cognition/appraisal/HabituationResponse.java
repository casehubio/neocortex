package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;

import java.time.Duration;
import java.util.List;

/**
 * How much of its force a felt emotion keeps when the same event comes again.
 *
 * <p>Each earlier occurrence that still counts takes a fixed share of the emotion:
 * {@code remaining = (1 − share)^repetitions}. The share is one constant for emotions whose pleasure is negative and
 * another for emotions whose pleasure is positive, multiplied by the agent's habituation rate relative to the
 * neutral rate. Occurrences stop counting as time passes ({@link #effectiveRepetitions}).
 *
 * <p><b>Provenance: published finding</b> (the form and both constants), under the linking assumptions below.
 * Yartsev, John &amp; Ayduk (2026), <i>Pers Soc Psychol Bull</i> 52(9):2966–2980, doi 10.1177/01461672251348486; full
 * text and supplement read 2026-12-13. The same picture was shown ten times in a row and the feeling rated after each
 * showing (Study 1: 104 people; Study 2: 239). Ratings fell by 0.45 and 0.25 points per showing for negative
 * pictures and 0.63 and 0.37 for positive ones, on a 0–30 scale. Five candidate laws were calibrated on one study
 * and tested on the other; only a fixed share per repetition with one constant per valence predicted all four
 * slopes within two standard errors. The constants are the geometric means of the two studies' shares: negative
 * 0.017 (0.0197 and 0.0144), positive 0.04 (0.0366 and 0.0432). Linking assumptions: one showing is one
 * occurrence; rating / 30 is intensity; ten seconds between showings. Protocol, candidates and results:
 * {@code docs/research/2026-12-13-habituation-experiment-protocol.md}.
 *
 * <p><b>Removed 2026-12-13:</b> the factor {@code (1 − intensity)}, under which a strong emotion lost a smaller share
 * and an emotion at full intensity lost nothing. Proof: published evidence against it on the matching measure, with
 * nothing found for it there. With the factor no single rate fits both studies (protocol section 13, R2), and in
 * the supplement of Study 1 the strongest first reactions fell most (exploratory analysis; R4). Its earlier basis
 * — Rankin et al. (2009), characteristic 5, full text read — concerns the strength of a <i>stimulus</i> in reflex
 * habituation, a different measure.
 *
 * <p><b>Not settled here:</b> how the share depends on personality (the rate's derivation is unchanged and labelled
 * in {@code CognitiveDerivationEngine}); the recovery half-life; and events spaced a minute apart, where people's
 * rated unpleasantness did not fall over thirty occurrences (Mutschler et al. 2016, <i>PLoS ONE</i> 11(8):e0161181,
 * full text read) and this law leaves about 61%.
 */
public final class HabituationResponse {

    // PROVENANCE(habituation.share.negative): published finding — share of a negative emotion lost per repetition
    //   at the neutral rate; see the class Javadoc and protocol section 13, R5 (studies: 0.0197 and 0.0144).
    public static final double NEGATIVE_SHARE_PER_REPETITION = 0.017;
    // PROVENANCE(habituation.share.positive): published finding — share of a positive emotion lost per repetition
    //   at the neutral rate; see the class Javadoc and protocol section 13, R5 (studies: 0.0366 and 0.0432).
    public static final double POSITIVE_SHARE_PER_REPETITION = 0.04;
    // PROVENANCE(habituation.neutralRate): engineering choice — the rate at which the constants apply unchanged; equal to HabituationConfig.defaults().habituationRate()
    public static final double NEUTRAL_RATE = 0.2;

    // PROVENANCE(habituation.recoveryHalfLife): unsourced — spontaneous recovery is published (Rankin et al. 2009, characteristic 2, full text read); no value for rated emotion was found. Browser search 2026-12-13 (habituation note, section D). 30 minutes is a design value.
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
     * Share of an emotion of this type lost at each repetition that still counts, in [0, 1]: the constant for the
     * sign of the emotion's pleasure ({@code AlmaPadTable.project(type, 1.0).pleasure()}, the classification
     * {@link ReactivityGain} uses), times {@code rate / NEUTRAL_RATE}. The four prospect outcomes (relief,
     * fears-confirmed, satisfaction, disappointment) are classed by sign like every other emotion.
     *
     * @param rate the agent's habituation rate, read as a multiple of the neutral rate
     */
    public static double sharePerRepetition(EmotionType type, double rate) {
        double pleasure = AlmaPadTable.project(type, 1.0).pleasure();
        // PROVENANCE(habituation.share.zeroPleasure): engineering choice — an emotion whose pleasure is zero (there
        //   is none today; HabituationResponseTest fails when one is added) takes the negative constant, the smaller
        //   of the two, so an unclassified emotion is not faded faster than any finding supports.
        double constant = pleasure > 0.0 ? POSITIVE_SHARE_PER_REPETITION : NEGATIVE_SHARE_PER_REPETITION;
        double share = constant * rate / NEUTRAL_RATE;
        return Double.isFinite(share) ? Math.max(0.0, Math.min(1.0, share)) : 0.0;
    }

    /**
     * Fraction of the un-habituated response that remains: {@code (1 − share)^repetitions}.
     *
     * @param type        the emotion; its pleasure sign selects the share
     * @param repetitions earlier presentations that still count
     * @param rate        the agent's habituation rate, read as a multiple of the neutral rate
     */
    public static double remainingFraction(EmotionType type, double repetitions, double rate) {
        if (repetitions <= 0) {return 1.0;}
        double share = sharePerRepetition(type, rate);
        if (share == 0.0) {return 1.0;}
        return Math.pow(1.0 - share, repetitions);
    }

    /** The appraisal with each emotion reduced by its own habituation. */
    public static AppraisalResult apply(AppraisalResult result, double repetitions, double rate) {
        if (repetitions <= 0 || result.emotions().isEmpty()) {return result;}
        List<CognitiveEmotion> reduced = result.emotions().stream().map(e -> {
            double f = remainingFraction(e.type(), repetitions, rate);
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
