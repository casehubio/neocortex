package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Prospect-based emotions (Ortony, Clore &amp; Collins 1988). Relief, fears-confirmed,
 * satisfaction and disappointment are not reactions to an event alone: each is a reaction to an
 * event that confirms or disconfirms what the agent was already fearing or hoping for.
 *
 * <table>
 *   <caption>OCC prospect outcomes</caption>
 *   <tr><th>held before</th><th>outcome good</th><th>outcome bad</th></tr>
 *   <tr><td>fear</td><td>relief</td><td>fears confirmed</td></tr>
 *   <tr><td>hope</td><td>satisfaction</td><td>disappointment</td></tr>
 * </table>
 *
 * The appraisal of a single event cannot know what was held before, so these four are settled
 * here, from the agent's previous appraisal. Intensity follows the strength of the prospect
 * that was held and how much the outcome matters. The thresholds are design values.
 */
public final class ProspectEmotions {

    /** A prospect weaker than this is not held strongly enough to be confirmed or disconfirmed. */
    static final double HELD = 0.2;
    static final double GOOD = 0.2;
    static final double BAD  = -0.2;

    /** What the agent was fearing and hoping for going into this event, each in [0, 1]. */
    public record Prior(double fear, double hope) {
        public static final Prior NONE = new Prior(0.0, 0.0);

        public static Prior from(AppraisalResult previous) {
            if (previous == null) {return NONE;}
            double fear = 0.0, hope = 0.0;
            for (var e : previous.emotions()) {
                if (e.type() == EmotionType.FEAR) {fear = Math.max(fear, e.intensity());}
                if (e.type() == EmotionType.HOPE) {hope = Math.max(hope, e.intensity());}
            }
            return new Prior(fear, hope);
        }
    }

    private ProspectEmotions() {}

    /**
     * Replaces whatever the event-only appraisal guessed for the four prospect emotions with
     * what the prior prospect warrants.
     */
    public static AppraisalResult resolve(AppraisalResult result, Prior prior) {
        return resolve(result, prior, Instant.now());
    }

    /** As {@link #resolve(AppraisalResult, Prior)}, with {@code now} as the onset of any prospect emotion added. */
    public static AppraisalResult resolve(AppraisalResult result, Prior prior, Instant now) {
        var dims = result.secDimensions();
        if (dims.isEmpty()) {return result;}
        double conduciveness = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
        double relevance     = dims.getOrDefault(SecDimensions.RELEVANCE, 0.0);
        double urgency       = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
        double novelty       = dims.getOrDefault(SecDimensions.NOVELTY, 0.0);
        double arousalBoost  = urgency * 0.4 + novelty * 0.3;

        var emotions = new ArrayList<CognitiveEmotion>();
        String subjectId = null;
        for (var e : result.emotions()) {
            subjectId = e.subjectId();
            switch (e.type()) {
                case RELIEF, FEARS_CONFIRMED, SATISFACTION, DISAPPOINTMENT -> { /* settled below */ }
                default -> emotions.add(e);
            }
        }
        if (subjectId == null || relevance < 0.2) {
            return emotions.size() == result.emotions().size() ? result : withEmotions(result, emotions);
        }

        if (prior.fear() > HELD) {
            if (conduciveness > GOOD) {
                add(emotions, EmotionType.RELIEF, prior.fear() * relevance, subjectId, now, arousalBoost);
            } else if (conduciveness < BAD) {
                add(emotions, EmotionType.FEARS_CONFIRMED,
                    prior.fear() * relevance * Math.abs(conduciveness), subjectId, now, arousalBoost);
            }
        }
        if (prior.hope() > HELD) {
            if (conduciveness > GOOD) {
                add(emotions, EmotionType.SATISFACTION,
                    prior.hope() * relevance * conduciveness, subjectId, now, arousalBoost);
            } else if (conduciveness < BAD) {
                add(emotions, EmotionType.DISAPPOINTMENT,
                    prior.hope() * relevance * Math.abs(conduciveness), subjectId, now, arousalBoost);
            }
        }
        return withEmotions(result, emotions);
    }

    private static void add(List<CognitiveEmotion> emotions, EmotionType type, double intensity,
                            String subjectId, Instant now, double arousalBoost) {
        double i = Math.max(0.0, Math.min(1.0, intensity));
        if (i < 0.05) {return;}
        emotions.add(EmotionMapper.emotion(type, i, subjectId, now, arousalBoost));
    }

    private static AppraisalResult withEmotions(AppraisalResult result, List<CognitiveEmotion> emotions) {
        return new AppraisalResult(emotions, result.actionTendencies(), result.updatedHabituation(),
                                   result.narrative(), result.secDimensions());
    }
}
