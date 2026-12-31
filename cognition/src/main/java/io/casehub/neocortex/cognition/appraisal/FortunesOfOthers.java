package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.core.CognitiveValues;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * What a character feels about something that happened to somebody else: happy-for, pity, resentment, gloating.
 *
 * <p>One rule gives all four. With {@code F} how good or bad the event is for the other person
 * ({@link OtherFortune}), {@code s} the signed trust the character holds for them (-1 to 1; 0 for a stranger),
 * {@code d = max(0, -s)} and {@code b} the stranger's share:
 * <pre>
 *   fellow-feeling  p = b(1 - d) + (1 - b) max(0, s)     good event: happy-for  F p     bad event: pity     |F| p
 *   counter-feeling q = d                                good event: resentment F q     bad event: gloating |F| q
 * </pre>
 * Both may be felt at once. A stranger brings weak fellow-feeling and no counter-feeling; distrust dampens the first
 * and adds the second. The evidence, the benchmark findings and the experiment (three of its six predictions
 * wrong) are in {@code docs/specs/issue-1472-fortunes-of-others/2026-12-31-fortunes-of-others-design.md}.
 *
 * <p>{@code F} is not multiplied by how much the event matters to the character: a model already rates that lower
 * for people the character cares little about, so the relationship would count twice.
 */
public final class FortunesOfOthers {

    /** The four feelings whose subject is the person an event befell. */
    public static final Set<EmotionType> TYPES =
            EnumSet.of(EmotionType.HAPPY_FOR, EmotionType.PITY, EmotionType.RESENTMENT, EmotionType.GLOATING);

    // PROVENANCE(fortunes.strangerShare): published finding — the value and its source are in cognitive-values.yaml
    private static final double STRANGER_SHARE = CognitiveValues.shipped().value("fortunes.strangerShare");

    private FortunesOfOthers() {}

    // PROVENANCE(fortunes.shares): own experiment — E1 of the design document; scripted arithmetic, no model
    /** Fellow-feeling for a person held at this signed trust, in [0, 1]. */
    static double fellowFeeling(double signedTrust) {
        return STRANGER_SHARE * (1.0 - counterFeeling(signedTrust)) + (1.0 - STRANGER_SHARE) * Math.max(0.0, signedTrust);
    }

    // PROVENANCE(fortunes.trustForLiking): unsourced — signed trust stands in for how far the person is liked
    /** Counter-feeling toward a person held at this signed trust, in [0, 1]. */
    static double counterFeeling(double signedTrust) {
        return Math.max(0.0, -signedTrust);
    }

    /**
     * The feelings, strongest rule first: fellow-feeling, then counter-feeling. Each has {@code personId} as its
     * subject. One below the mapper's emission floor is left out.
     *
     * @param signedTrust what the character holds for the person, -1 to 1; 0 when it holds nothing
     * @param pityWeight  the agent's {@code relationshipWeight}, 1 when neutral
     */
    public static List<CognitiveEmotion> feelings(OtherFortune fortune, String personId, double signedTrust,
                                                  double pityWeight, Instant now) {
        boolean good = fortune.value() > 0;
        double size = Math.abs(fortune.value());
        // PROVENANCE(fortunes.pityWeight): first principles — moved here with pity from HeuristicGoalAppraisal
        double fellow = size * fellowFeeling(signedTrust) * (good ? 1.0 : pityWeight);
        double counter = size * counterFeeling(signedTrust);
        var out = new ArrayList<CognitiveEmotion>(2);
        add(out, good ? EmotionType.HAPPY_FOR : EmotionType.PITY, fellow, personId, now, EmotionSource.EMPATHIC);
        add(out, good ? EmotionType.RESENTMENT : EmotionType.GLOATING, counter, personId, now, EmotionSource.INTRINSIC);
        return out;
    }

    // PROVENANCE(fortunes.subject): first principles — the person an event befell is not the one who told of it
    /** Whether this is one of the four feelings, and about somebody other than {@code partnerId}. */
    public static boolean aboutSomeoneElse(CognitiveEmotion emotion, String partnerId) {
        return TYPES.contains(emotion.type()) && !emotion.subjectId().equals(partnerId);
    }

    private static void add(List<CognitiveEmotion> out, EmotionType type, double intensity, String personId,
                            Instant now, EmotionSource source) {
        double i = Math.min(1.0, intensity);
        if (!(i >= EmotionMapper.EMIT_FLOOR)) {return;}
        out.add(new CognitiveEmotion(type, i, personId, now, source, AlmaPadTable.project(type, i)));
    }
}
