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

    public static List<CognitiveEmotion> mapEmotions(List<SecResult> results, String subjectId) {
        return mapEmotions(results, subjectId, Instant.now());
    }

    /** As {@link #mapEmotions(List, String)}, with {@code now} as the onset of every emotion produced. */
    public static List<CognitiveEmotion> mapEmotions(List<SecResult> results, String subjectId, Instant now) {
        var dims     = mergeDimensions(results);
        var emotions = new ArrayList<CognitiveEmotion>();

        double relevance       = dims.getOrDefault(SecDimensions.RELEVANCE, 0.0);
        double novelty         = dims.getOrDefault(SecDimensions.NOVELTY, 0.0);
        double urgency         = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
        double conduciveness   = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
        double controllability = dims.getOrDefault(SecDimensions.CONTROLLABILITY, 0.5);
        double internalStd     = dims.getOrDefault(SecDimensions.INTERNAL_STANDARDS, 1.0);
        double externalStd     = dims.getOrDefault(SecDimensions.EXTERNAL_STANDARDS, 1.0);

        // Causal agency, when the appraisal supplies it. Attribution emotions (OCC: pride,
        // gratitude, admiration, anger, reproach) are about who did it; without an attribution
        // the older standards-only conditions apply.
        Double selfAgency  = dims.get(SecDimensions.SELF_AGENCY);
        Double otherAgency = dims.get(SecDimensions.OTHER_AGENCY);
        boolean selfCaused      = selfAgency == null || selfAgency > 0.5;
        boolean otherCaused     = otherAgency == null || otherAgency > 0.5;
        boolean notOtherCaused  = otherAgency != null && otherAgency <= 0.3;

        if (relevance < 0.2) {return emotions;}

        double arousalBoost = urgency * 0.4 + novelty * 0.3;
        boolean selfBlame = internalStd < 0.5;

        double fearThreshold = urgency > 0.7 ? 0.6 : 0.4;
        if (conduciveness < -VALENCE_THRESHOLD && controllability < fearThreshold) {
            double intensity = clampIntensity(relevance * Math.abs(conduciveness));
            emotions.add(emotion(EmotionType.FEAR, intensity, subjectId, now, arousalBoost));
        }
        // ANGER = other-directed blame. Suppress when self-blame (low internal-standards)
        // — self-caused negative outcomes with high controllability route to REMORSE/SHAME below
        if (conduciveness < -VALENCE_THRESHOLD && controllability > 0.5 && !selfBlame && !notOtherCaused) {
            double intensity = clampIntensity(relevance * Math.abs(conduciveness));
            emotions.add(emotion(EmotionType.ANGER, intensity, subjectId, now, arousalBoost));
        }
        if (conduciveness < -VALENCE_THRESHOLD && !containsType(emotions, EmotionType.FEAR)
            && !containsType(emotions, EmotionType.ANGER)) {
            double intensity = clampIntensity(relevance * Math.abs(conduciveness));
            emotions.add(emotion(EmotionType.DISTRESS, intensity, subjectId, now, arousalBoost));
        }

        // Joy mirrors distress: the same size of conduciveness on the other side of zero
        // (VALENCE_THRESHOLD). It was > 0.3 against distress's < -0.2.
        if (conduciveness > VALENCE_THRESHOLD) {
            double intensity = clampIntensity(relevance * conduciveness);
            emotions.add(emotion(EmotionType.JOY, intensity, subjectId, now, arousalBoost));
        }

        // Hope mirrors fear: a prospect that is desirable, as fear's is undesirable (OCC). It fired
        // on any novel event that was not obstructive (conduciveness >= 0), so a merely new and
        // neutral event gave pleasure where its obstructive mirror gave nothing.
        if (novelty > 0.4 && conduciveness > VALENCE_THRESHOLD) {
            double intensity = clampIntensity(relevance * novelty);
            emotions.add(emotion(EmotionType.HOPE, intensity, subjectId, now, arousalBoost));
        }

        if (novelty > 0.5 && conduciveness >= 0 && relevance > 0.3) {
            double intensity = clampIntensity(relevance * novelty * 0.8);
            emotions.add(emotion(EmotionType.INTEREST, intensity, subjectId, now, arousalBoost));
        }

        if (internalStd < 0.5 && controllability > 0.5) {
            double intensity = clampIntensity(relevance * (1.0 - internalStd));
            emotions.add(emotion(EmotionType.REMORSE, intensity, subjectId, now, arousalBoost));
        } else if (internalStd < 0.5) {
            double intensity = clampIntensity(relevance * (1.0 - internalStd));
            emotions.add(emotion(EmotionType.SHAME, intensity, subjectId, now, arousalBoost));
        }

        if (externalStd < 0.5 && !notOtherCaused) {
            double intensity = clampIntensity(relevance * (1.0 - externalStd));
            emotions.add(emotion(EmotionType.REPROACH, intensity, subjectId, now, arousalBoost));
        }

        // Pride is about one's own praiseworthy doing, not about good news in general.
        if (internalStd > 0.6 && conduciveness > 0.6 && selfCaused) {
            double intensity = clampIntensity(relevance * internalStd * conduciveness);
            emotions.add(emotion(EmotionType.PRIDE, intensity, subjectId, now, arousalBoost));
        }

        if (conduciveness > 0.6 && urgency > 0.3) {
            double intensity = clampIntensity(relevance * conduciveness * urgency);
            emotions.add(emotion(EmotionType.RELIEF, intensity, subjectId, now, arousalBoost));
        }

        // Gratitude needs a benefactor. Without an attribution, low control stands in for
        // "it came from outside me"; with one, another person must have caused it.
        // Gratitude mirrors anger: someone else's doing, good for me, with the same conduciveness
        // and attribution thresholds as anger's other-accountability (it needed > 0.6 and other
        // agency > 0.5, so a mild favour gave no gratitude while a mild slight gave anger).
        if (conduciveness > VALENCE_THRESHOLD
            && (otherAgency != null ? !notOtherCaused : controllability < 0.4)) {
            double intensity = clampIntensity(relevance * conduciveness);
            emotions.add(emotion(EmotionType.GRATITUDE, intensity, subjectId, now, arousalBoost));
        }

        // Admiration is pride's counterpart for another's doing (OCC attribution emotions). The
        // standards checks are one-sided (1.0 = nothing violated): they can show blame, the
        // size of a violation, but not praise. So, as for pride, a clearly good outcome of the
        // other's act is the evidence of a praiseworthy act, and its size scales the intensity.
        // Before, intensity was relevance x external standards: 0.55 for any mildly good event
        // someone caused, against 0.22 for each negative emotion of the mirror event, which
        // held mood positive under equal and opposite events.
        if (externalStd > 0.7 && conduciveness > 0.6 && otherCaused) {
            double intensity = clampIntensity(relevance * externalStd * conduciveness);
            emotions.add(emotion(EmotionType.ADMIRATION, intensity, subjectId, now, arousalBoost));
        }

        if (conduciveness > 0.6 && novelty < 0.3) {
            double intensity = clampIntensity(relevance * conduciveness);
            emotions.add(emotion(EmotionType.SATISFACTION, intensity, subjectId, now, arousalBoost));
        }

        // Disappointment is a negative emotion: never on neutral or mildly positive events.
        if (conduciveness < 0.0 && relevance > 0.5) {
            double intensity = clampIntensity(relevance * Math.abs(conduciveness));
            emotions.add(emotion(EmotionType.DISAPPOINTMENT, intensity, subjectId, now, arousalBoost));
        }

        return emotions;
    }

    public static List<ActionTendency> mapTendencies(List<SecResult> results) {
        var dims       = mergeDimensions(results);
        var tendencies = new ArrayList<ActionTendency>();

        double conduciveness   = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
        double controllability = dims.getOrDefault(SecDimensions.CONTROLLABILITY, 0.5);
        double novelty         = dims.getOrDefault(SecDimensions.NOVELTY, 0.0);
        double urgency         = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
        double internalStd     = dims.getOrDefault(SecDimensions.INTERNAL_STANDARDS, 1.0);
        boolean selfBlame      = internalStd < 0.5;

        if (conduciveness > 0.3) {
            tendencies.add(new ActionTendency(ActionReadiness.APPROACH, clampIntensity(conduciveness), ""));
        } else if (conduciveness < -0.3 && controllability < 0.4) {
            tendencies.add(new ActionTendency(ActionReadiness.AVOIDANCE, clampIntensity(Math.abs(conduciveness)), ""));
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
        } else if (novelty < 0.2) {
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

    private static boolean containsType(List<CognitiveEmotion> emotions, EmotionType type) {
        return emotions.stream().anyMatch(e -> e.type() == type);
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
