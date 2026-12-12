package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EmotionMapper {

    private EmotionMapper() {}

    /**
     * Conduciveness beyond which an event is clearly good or bad, the same on both sides of zero
     * so that each positive emotion fires on the mirror of its negative counterpart's condition
     * (joy/distress, hope/fear, gratitude/anger). The value is the one distress, fear and anger
     * already used; design choice.
     */
    static final double VALENCE_THRESHOLD = 0.2;

    /**
     * Half-width of the ramp that replaces each hard threshold of this mapper (fix of first real-model run
     * finding 4). A condition {@code x > t} becomes a weight that is 0 at {@code t − w}, ½ at {@code t},
     * 1 at {@code t + w}, and a smoothstep between (the form the CAPS settler's distortion gate uses), and
     * every intensity is multiplied by the weights of its conditions. Outside every ramp the weights are
     * exactly 0 or 1 and the mapping is unchanged to the bit; a value exactly on a threshold gives a
     * half-weight emotion instead of none; a 0.01 change in any input moves any intensity by at most
     * about 0.17 instead of up to its whole size. Where two emotions are told apart by one check (anger
     * against distress at controllability 0.5, remorse against shame) they blend across the ramp.
     *
     * <p>Design choice, from the evidence: the real model's values lie on a 0.05 grid (99.3%), its
     * between-trial difference is about 0.05 per dimension (mean |diff| 0.04–0.07 over 190 repeat pairs),
     * and 10% of its conduciveness values sat exactly on ±0.20. A half-width of 0.10 is two grid steps
     * and about two trial differences, so a one-step jitter on a threshold moves an emotion by roughly a
     * third of its size rather than switching it on or off. The existing threshold values keep their
     * meaning as the ramp centres.
     */
    static final double RAMP_HALF_WIDTH = 0.10;

    /**
     * Half-width of the ramp on {@link SecDimensions#STILL_TO_COME} around its midpoint 0.5: at or below
     * 0.3 the outcome counts as having happened (distress, no fear), at or above 0.7 as still ahead (fear),
     * both scaled between. Wider than {@link #RAMP_HALF_WIDTH} because the midpoint is not a calibrated
     * threshold but "cannot tell"; design choice.
     */
    static final double PROSPECT_RAMP_HALF_WIDTH = 0.20;

    /** Values within this of a ramp edge count as on the edge (they are on the 0.05 grid); design choice. */
    private static final double EDGE_EPSILON = 1e-9;

    /** An emotion whose ramp-weighted intensity is below this is not emitted. The old intensity floor. */
    static final double EMIT_FLOOR = 0.01;

    /**
     * Weight of the condition {@code x > threshold}: 0 at or below {@code threshold − halfWidth}, 1 at or
     * above {@code threshold + halfWidth}, smoothstep between.
     */
    static double above(double x, double threshold, double halfWidth) {
        double d = x - threshold;
        if (d >= halfWidth - EDGE_EPSILON) {return 1.0;}
        if (d <= -halfWidth + EDGE_EPSILON) {return 0.0;}
        double t = (d + halfWidth) / (2.0 * halfWidth);
        return t * t * (3.0 - 2.0 * t);
    }

    static double above(double x, double threshold) {
        return above(x, threshold, RAMP_HALF_WIDTH);
    }

    /** Weight of the condition {@code x < threshold}: {@code 1 − above}. */
    static double below(double x, double threshold) {
        return 1.0 - above(x, threshold, RAMP_HALF_WIDTH);
    }

    /** {@code lo} at weight 0, {@code hi} at weight 1 (exactly), linear between. */
    private static double blend(double lo, double hi, double w) {
        if (w <= 0.0) {return lo;}
        if (w >= 1.0) {return hi;}
        return lo + (hi - lo) * w;
    }

    public static List<CognitiveEmotion> mapEmotions(List<SecResult> results, String subjectId) {
        return mapEmotions(results, subjectId, Instant.now());
    }

    /**
     * As {@link #mapEmotions(List, String)}, with {@code now} as the onset of every emotion produced.
     *
     * <p>Thresholds, each now the centre of a ramp of half-width {@link #RAMP_HALF_WIDTH} (design choices
     * unless stated): relevance 0.2 (any emotion); conduciveness ±{@link #VALENCE_THRESHOLD} (fear, anger,
     * distress, joy, hope, gratitude), 0 (interest, disappointment), 0.6 (pride, relief, admiration,
     * satisfaction); controllability 0.4 or 0.6 (fear; the limit moves from 0.4 to 0.6 across urgency 0.7),
     * 0.5 (anger; remorse against shame), 0.4 (gratitude without an attribution); internal standards 0.5
     * (self-blame: remorse/shame, and no anger), 0.6 (pride); external standards 0.5 (reproach), 0.7
     * (admiration); self-agency 0.5 (pride); other-agency 0.3 (anger, reproach, gratitude: someone caused
     * it), 0.5 (admiration); novelty 0.4 (hope), 0.5 (interest), 0.3 (satisfaction); urgency 0.3 (relief);
     * relevance 0.3 (interest), 0.5 (disappointment). And {@link SecDimensions#STILL_TO_COME} 0.5 with
     * half-width {@link #PROSPECT_RAMP_HALF_WIDTH} (fear and hope).
     *
     * <p><b>Prospect and outcome.</b> Fear and hope are prospect-based emotions (OCC: Ortony, Clore &amp;
     * Collins 1988 — displeasure or pleasure about the prospect of an event); the reaction to an
     * undesirable event that has occurred is distress. When the appraisal says whether the outcome is still
     * to come, fear and hope are weighted by it, and the share of a bad, low-control event that has already
     * happened is distress (published model for the distinction; the ramp is a design choice). When it does
     * not say, fear and hope fire as before the check existed (prospect weight 1): an appraisal strategy that
     * does not supply the check behaves exactly as it did.
     */
    public static List<CognitiveEmotion> mapEmotions(List<SecResult> results, String subjectId, Instant now) {
        var dims     = mergeDimensions(results);
        var emotions = new ArrayList<CognitiveEmotion>();

        // Neutral handling of an absent check, stated per check (A6): relevance, novelty and urgency only
        // ever open an emotion when above a threshold, so absent reads as 0.0 = "opens nothing";
        // conduciveness and controllability absent take the old defaults with strict comparisons (below);
        // the standards absent read as 1.0 = "no violation".
        double relevance       = dims.getOrDefault(SecDimensions.RELEVANCE, 0.0);
        double novelty         = dims.getOrDefault(SecDimensions.NOVELTY, 0.0);
        double urgency         = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
        double conduciveness   = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
        double controllability = dims.getOrDefault(SecDimensions.CONTROLLABILITY, 0.5);
        double internalStd     = dims.getOrDefault(SecDimensions.INTERNAL_STANDARDS, 1.0);
        double externalStd     = dims.getOrDefault(SecDimensions.EXTERNAL_STANDARDS, 1.0);
        Double stillToCome     = dims.get(SecDimensions.STILL_TO_COME);
        // A missing check takes the old default with the old strict comparison: the defaults
        // (controllability 0.5, conduciveness 0) sit exactly on thresholds, and a ramp there would
        // blend emotions for every appraisal that leaves the check out. Only a value the appraisal
        // actually gave is ramped.
        boolean hasControl = dims.containsKey(SecDimensions.CONTROLLABILITY);
        boolean hasValence = dims.containsKey(SecDimensions.CONDUCIVENESS);

        // Causal agency, when the appraisal supplies it. Attribution emotions (OCC: pride,
        // gratitude, admiration, anger, reproach) are about who did it; without an attribution
        // the older standards-only conditions apply.
        Double selfAgency  = dims.get(SecDimensions.SELF_AGENCY);
        Double otherAgency = dims.get(SecDimensions.OTHER_AGENCY);
        double selfCaused     = selfAgency == null ? 1.0 : above(selfAgency, 0.5);
        double otherCaused    = otherAgency == null ? 1.0 : above(otherAgency, 0.5);
        // "someone caused it": not (other-agency <= 0.3)
        double someoneCaused  = otherAgency == null ? 1.0 : above(otherAgency, 0.3);

        double relevant = above(relevance, 0.2);
        if (relevant == 0.0) {return emotions;}

        double arousalBoost = urgency * 0.4 + novelty * 0.3;
        double selfBlame    = below(internalStd, 0.5);
        double bad          = below(conduciveness, -VALENCE_THRESHOLD);
        double good         = above(conduciveness, VALENCE_THRESHOLD);
        double prospect     = stillToCome == null ? 1.0
                              : above(Math.max(0.0, Math.min(1.0, stillToCome)), 0.5, PROSPECT_RAMP_HALF_WIDTH);

        double fearLimit = blend(0.4, 0.6, above(urgency, 0.7));
        double lowControl = hasControl ? 1.0 - above(controllability, fearLimit) : (controllability < fearLimit ? 1.0 : 0.0);
        double highControl = hasControl ? above(controllability, 0.5) : 0.0; // default 0.5 is not > 0.5
        double fearShare  = lowControl * prospect;
        // ANGER = other-directed blame. Suppress when self-blame (low internal-standards)
        // — self-caused negative outcomes with high controllability route to REMORSE/SHAME below
        double angerShare = highControl * (1.0 - selfBlame) * someoneCaused;
        double negativeBase = relevance * Math.abs(conduciveness);
        add(emotions, EmotionType.FEAR, negativeBase, relevant * bad * fearShare, subjectId, now, arousalBoost);
        add(emotions, EmotionType.ANGER, negativeBase, relevant * bad * angerShare, subjectId, now, arousalBoost);
        // Distress: the share of a bad event that is neither fear nor anger — including the share of a
        // low-control loss that has already happened.
        add(emotions, EmotionType.DISTRESS, negativeBase,
            relevant * bad * (1.0 - fearShare) * (1.0 - angerShare), subjectId, now, arousalBoost);

        // Joy mirrors distress: the same size of conduciveness on the other side of zero
        // (VALENCE_THRESHOLD). It was > 0.3 against distress's < -0.2.
        add(emotions, EmotionType.JOY, relevance * conduciveness, relevant * good, subjectId, now, arousalBoost);

        // Hope mirrors fear: a prospect that is desirable, as fear's is undesirable (OCC). It fired
        // on any novel event that was not obstructive (conduciveness >= 0), so a merely new and
        // neutral event gave pleasure where its obstructive mirror gave nothing.
        add(emotions, EmotionType.HOPE, relevance * novelty,
            relevant * above(novelty, 0.4) * good * prospect, subjectId, now, arousalBoost);

        add(emotions, EmotionType.INTEREST, relevance * novelty * 0.8,
            relevant * above(novelty, 0.5) * (hasValence ? above(conduciveness, 0.0) : 1.0) * above(relevance, 0.3),
            subjectId, now, arousalBoost);

        double violatedSelf = below(internalStd, 0.5);
        double controllable = highControl;
        double selfBase = relevance * (1.0 - internalStd);
        add(emotions, EmotionType.REMORSE, selfBase, relevant * violatedSelf * controllable, subjectId, now, arousalBoost);
        add(emotions, EmotionType.SHAME, selfBase, relevant * violatedSelf * (1.0 - controllable), subjectId, now, arousalBoost);

        add(emotions, EmotionType.REPROACH, relevance * (1.0 - externalStd),
            relevant * below(externalStd, 0.5) * someoneCaused, subjectId, now, arousalBoost);

        // Pride is about one's own praiseworthy doing, not about good news in general.
        double clearlyGood = above(conduciveness, 0.6);
        add(emotions, EmotionType.PRIDE, relevance * internalStd * conduciveness,
            relevant * above(internalStd, 0.6) * clearlyGood * selfCaused, subjectId, now, arousalBoost);

        add(emotions, EmotionType.RELIEF, relevance * conduciveness * urgency,
            relevant * clearlyGood * above(urgency, 0.3), subjectId, now, arousalBoost);

        // Gratitude needs a benefactor. Without an attribution, low control stands in for
        // "it came from outside me"; with one, another person must have caused it.
        // Gratitude mirrors anger: someone else's doing, good for me, with the same conduciveness
        // and attribution thresholds as anger's other-accountability (it needed > 0.6 and other
        // agency > 0.5, so a mild favour gave no gratitude while a mild slight gave anger).
        double benefactor = otherAgency != null ? someoneCaused
                            : hasControl ? below(controllability, 0.4) : 0.0; // default 0.5 is not < 0.4
        add(emotions, EmotionType.GRATITUDE, relevance * conduciveness, relevant * good * benefactor,
            subjectId, now, arousalBoost);

        // Admiration is pride's counterpart for another's doing (OCC attribution emotions). The
        // standards checks are one-sided (1.0 = nothing violated): they can show blame, the
        // size of a violation, but not praise. So, as for pride, a clearly good outcome of the
        // other's act is the evidence of a praiseworthy act, and its size scales the intensity.
        // Before, intensity was relevance x external standards: 0.55 for any mildly good event
        // someone caused, against 0.22 for each negative emotion of the mirror event, which
        // held mood positive under equal and opposite events.
        add(emotions, EmotionType.ADMIRATION, relevance * externalStd * conduciveness,
            relevant * above(externalStd, 0.7) * clearlyGood * otherCaused, subjectId, now, arousalBoost);

        add(emotions, EmotionType.SATISFACTION, relevance * conduciveness,
            relevant * clearlyGood * below(novelty, 0.3), subjectId, now, arousalBoost);

        // Disappointment is a negative emotion: never on neutral or mildly positive events.
        add(emotions, EmotionType.DISAPPOINTMENT, relevance * Math.abs(conduciveness),
            relevant * (hasValence ? below(conduciveness, 0.0) : 0.0) * above(relevance, 0.5), subjectId, now, arousalBoost);

        return emotions;
    }

    /**
     * Adds an emotion of intensity {@code base × weight}. At weight 1 (every condition met outside its
     * ramp) the intensity is the old {@code clampIntensity(base)}, bit for bit; at weight 0 nothing is
     * added; between, the product, emitted when at least {@link #EMIT_FLOOR}.
     */
    private static void add(List<CognitiveEmotion> emotions, EmotionType type, double base, double weight,
                            String subjectId, Instant now, double arousalBoost) {
        if (weight <= 0.0) {return;}
        double intensity;
        if (weight >= 1.0) {
            intensity = clampIntensity(base);
        } else {
            intensity = Math.min(1.0, base * weight);
            if (!(intensity >= EMIT_FLOOR)) {return;}
        }
        emotions.add(emotion(type, intensity, subjectId, now, arousalBoost));
    }

    public static List<ActionTendency> mapTendencies(List<SecResult> results) {
        var dims       = mergeDimensions(results);
        var tendencies = new ArrayList<ActionTendency>();

        double conduciveness   = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
        double controllability = dims.getOrDefault(SecDimensions.CONTROLLABILITY, 0.5);
        // An absent novelty is absent (A6): it neither attends nor interrupts. Read as 0.0 it meant "fully
        // familiar" and fired an interruption tendency for every appraisal that left the check out.
        Double givenNovelty    = dims.get(SecDimensions.NOVELTY);
        double novelty         = givenNovelty != null ? givenNovelty : 0.0;
        double urgency         = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
        double internalStd     = dims.getOrDefault(SecDimensions.INTERNAL_STANDARDS, 1.0);
        boolean selfBlame      = internalStd < 0.5;

        if (conduciveness > 0.3) {
            tendencies.add(new ActionTendency(ActionReadiness.APPROACH, clampIntensity(conduciveness), ""));
        } else if (conduciveness < -0.3 && controllability < 0.4) {
            // Avoidance is readiness to get away from something still to come; a loss that has already
            // happened leaves nothing to escape. Weighted by the prospect check when it is given; there
            // is no sadness-family readiness in the vocabulary, so the past share adds none.
            Double stillToCome = dims.get(SecDimensions.STILL_TO_COME);
            double prospect = stillToCome == null ? 1.0
                              : above(Math.max(0.0, Math.min(1.0, stillToCome)), 0.5, PROSPECT_RAMP_HALF_WIDTH);
            if (prospect >= 1.0) {
                tendencies.add(new ActionTendency(ActionReadiness.AVOIDANCE, clampIntensity(Math.abs(conduciveness)), ""));
            } else if (prospect > 0.0 && Math.abs(conduciveness) * prospect >= EMIT_FLOOR) {
                tendencies.add(new ActionTendency(ActionReadiness.AVOIDANCE,
                                                  Math.min(1.0, Math.abs(conduciveness) * prospect), ""));
            }
        } else if (conduciveness < -0.3 && selfBlame) {
            // Self-blame: wanting to hide/withdraw, not to fight
            tendencies.add(new ActionTendency(ActionReadiness.AVOIDANCE, clampIntensity(Math.abs(conduciveness)), ""));
            if (controllability > 0.5) {
                tendencies.add(new ActionTendency(ActionReadiness.SUBMISSION, clampIntensity(controllability * (1.0 - internalStd)), ""));
            }
        } else if (conduciveness < -0.3 && controllability > 0.5) {
            tendencies.add(new ActionTendency(ActionReadiness.ANTAGONISM, clampIntensity(Math.abs(conduciveness)), ""));
        }

        // DOMINANCE = need for control. Suppress under self-blame — moral failure doesn't
        // produce control-seeking, it produces avoidance/submission
        if (urgency > 0.6 && conduciveness < -0.2 && !selfBlame) {
            tendencies.add(new ActionTendency(ActionReadiness.DOMINANCE, clampIntensity(urgency), ""));
        }

        // ATTENDING fires on novelty (new information) OR urgency (threat demands focus)
        // — Öhman (1986): threat-relevant stimuli capture attention pre-attentively
        double attendingIntensity = Math.max(novelty > 0.5 ? novelty : 0.0,
                                             urgency > 0.6 ? urgency * 0.9 : 0.0);
        if (attendingIntensity > 0.0) {
            tendencies.add(new ActionTendency(ActionReadiness.ATTENDING, clampIntensity(attendingIntensity), ""));
        } else if (givenNovelty != null && novelty < 0.2) {
            tendencies.add(new ActionTendency(ActionReadiness.INTERRUPTION, clampIntensity((1.0 - novelty) * 0.3), ""));
        }

        return tendencies;
    }

    public static Map<String, Double> mergeDimensions(List<SecResult> results) {
        var merged = new HashMap<String, Double>();
        for (var result : results) {
            merged.putAll(result.dimensions());
        }
        return merged;
    }

    static CognitiveEmotion emotion(EmotionType type, double intensity,
                                            String subjectId, Instant onset,
                                            double arousalBoost) {
        var basePad = AlmaPadTable.project(type, intensity);
        var pad = arousalBoost > 0
                ? new PadProjection(basePad.pleasure(),
                        Math.min(1.0, basePad.arousal() + arousalBoost * intensity),
                        basePad.dominance())
                : basePad;
        return new CognitiveEmotion(type, intensity, subjectId, onset,
                EmotionSource.INTRINSIC, pad);
    }

    private static double clampIntensity(double value) {
        return Math.max(0.01, Math.min(1.0, value));
    }
}
