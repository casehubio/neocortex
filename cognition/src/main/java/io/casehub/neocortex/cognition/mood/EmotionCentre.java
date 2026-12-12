package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The point in PAD space that an appraisal's emotions push mood toward: the intensity-weighted
 * mean of their PAD projections. The appraisal-to-mood bridge sends it as the mood signal of
 * an appraised event, and a regulation outcome sends the change in it that the regulation made,
 * so the two are on one scale.
 */
public final class EmotionCentre {

    private EmotionCentre() {}

    /** The intensity-weighted mean PAD of {@code emotions}, or null when they carry no intensity. */
    public static double @Nullable [] of(List<CognitiveEmotion> emotions) {
        double total = 0.0, p = 0.0, a = 0.0, d = 0.0;
        for (var e : pooled(emotions)) {
            if (e.pad() == null || !(e.intensity() > 0)) {continue;}
            total += e.intensity();
            p += e.intensity() * e.pad().pleasure();
            a += e.intensity() * e.pad().arousal();
            d += e.intensity() * e.pad().dominance();
        }
        if (total <= 0) {return null;}
        return new double[]{p / total, a / total, d / total};
    }

    /**
     * The appraisal-to-mood signal of {@code emotions}: the same intensity-weighted centre as {@link #of}, in the
     * arithmetic the appraisal bridges use (stream sums), or null when the list is empty or carries no intensity.
     * Members of one partition are pooled first ({@link #pooled}).
     * Used by {@code AppraisalTickParticipant} and {@code CognitionCore} as the {@code DirectShift} of an
     * appraised event.
     */
    public static double @Nullable [] signal(List<CognitiveEmotion> emotions) {
        if (emotions.isEmpty()) {return null;}
        emotions = pooled(emotions);
        double total = emotions.stream().mapToDouble(CognitiveEmotion::intensity).sum();
        if (total <= 0) {return null;}
        return new double[]{
                emotions.stream().mapToDouble(e -> e.intensity() * e.pad().pleasure()).sum() / total,
                emotions.stream().mapToDouble(e -> e.intensity() * e.pad().arousal()).sum() / total,
                emotions.stream().mapToDouble(e -> e.intensity() * e.pad().dominance()).sum() / total};
    }

    /**
     * The emotion mapper splits one response between the members of a partition when a check sits on a ramp
     * (rationale §2.11): an obstructive event's response between fear, anger and distress, a self-blamed
     * one's between remorse and shame. The centre weights each emotion by its own intensity, so two halves of
     * one response pushed mood about half as far as the whole (S10 FINDING 21: the scripted betrayal, its
     * controllability exactly on the fear limit, moved pleasure by −0.237 against −0.289 for the same
     * response felt as distress alone). The documented purpose of the weighting is that the number of emotions
     * does not change the signal's size (rationale §2.2); a ramp split changes the number. So the members of a
     * partition present in one appraisal are pooled into one emotion before the centre is taken: its
     * intensity is the sum of theirs (at most 1), its PAD the sum of their PADs (each already scaled by its
     * intensity), so a split response lies between its whole members. A list with at most one member of each
     * partition is returned as it is (the same list), so every appraisal off the ramps gives the same signal
     * to the bit. The partitions are read off {@code EmotionMapper} (the shares that sum to one response);
     * pooling them is a design choice.
     */
    static List<CognitiveEmotion> pooled(List<CognitiveEmotion> emotions) {
        int obstructive = 0, selfBlame = 0;
        for (var e : emotions) {
            if (OBSTRUCTIVE.contains(e.type())) {obstructive++;}
            if (SELF_BLAME.contains(e.type())) {selfBlame++;}
        }
        if (obstructive < 2 && selfBlame < 2) {return emotions;}
        var out = new ArrayList<CognitiveEmotion>(emotions.size());
        int obstructiveAt = -1, selfBlameAt = -1;
        for (var e : emotions) {
            var partition = OBSTRUCTIVE.contains(e.type()) && obstructive >= 2 ? OBSTRUCTIVE
                            : SELF_BLAME.contains(e.type()) && selfBlame >= 2 ? SELF_BLAME : null;
            if (partition == null || e.pad() == null || !(e.intensity() > 0)) {out.add(e); continue;}
            int at = partition == OBSTRUCTIVE ? obstructiveAt : selfBlameAt;
            if (at < 0) {
                out.add(e);
                if (partition == OBSTRUCTIVE) {obstructiveAt = out.size() - 1;} else {selfBlameAt = out.size() - 1;}
                continue;
            }
            var held = out.get(at);
            var type = e.intensity() > held.intensity() ? e.type() : held.type();
            out.set(at, new CognitiveEmotion(type, Math.min(1.0, held.intensity() + e.intensity()), held.subjectId(),
                    held.onset(), held.source(),
                    new PadProjection(held.pad().pleasure() + e.pad().pleasure(), held.pad().arousal() + e.pad().arousal(),
                                      held.pad().dominance() + e.pad().dominance())));
        }
        return out;
    }

    private static final java.util.Set<EmotionType> OBSTRUCTIVE =
            java.util.EnumSet.of(EmotionType.FEAR, EmotionType.ANGER, EmotionType.DISTRESS);
    private static final java.util.Set<EmotionType> SELF_BLAME =
            java.util.EnumSet.of(EmotionType.REMORSE, EmotionType.SHAME);

    /**
     * How the centre moves when the strongest emotion of {@code type} is brought from its own
     * intensity to {@code regulatedIntensity} (its PAD scaled with it): the mood change that
     * regulating it makes. Regulating an emotion removes at most what that emotion contributed
     * to the appraisal's mood signal. The earlier signal was the emotion's whole PAD change,
     * which for one emotion among several removed more than the appraisal had added, so a run of
     * regulated insults moved pleasure up. Returns zeros when nothing changes.
     *
     * <p>The contribution is taken with the appraisal's weight total held fixed: the shift is
     * {@code (r·f − I)·pad / T}, where {@code I} and {@code pad} are the emotion's intensity and PAD,
     * {@code r} its regulated intensity (at most {@code I}), {@code f = r / I} and {@code T} the
     * denominator of {@link #of}. Taking the change in the re-weighted mean instead (as before) let
     * removing a milder dominant emotion move the mean toward the harsher ones that remain, so
     * regulation pushed mood further in the regulated emotion's own direction (SignalTraceTest,
     * betrayal tick: REPROACH 0.64 coped to zero moved pleasure −0.067). With the total fixed the shift
     * is opposite in sign to the emotion's PAD on every axis and no larger than its contribution, which
     * is what this method's contract states (plain defect, fixed to the contract). Regulation does not
     * raise an emotion here: a regulated intensity above the felt one is held at the felt one (design
     * choice, same contract). Off the pooling ramps this is exactly the change in the mean with the
     * weights' total unchanged; for a pooled partition the emotion's own contribution is used (design
     * choice).
     */
    public static double[] shiftWhenRegulated(List<CognitiveEmotion> emotions, EmotionType type, double regulatedIntensity) {
        double total = 0.0;
        for (var e : pooled(emotions)) {
            if (e.pad() != null && e.intensity() > 0) {total += e.intensity();}
        }
        if (!(total > 0)) {return new double[3];}
        int index = -1;
        for (int i = 0; i < emotions.size(); i++) {
            var e = emotions.get(i);
            if (e.type() == type && (index < 0 || e.intensity() > emotions.get(index).intensity())) {index = i;}
        }
        if (index < 0) {return new double[3];}
        var target = emotions.get(index);
        var pad = target.pad();
        double felt = target.intensity();
        if (pad == null || !(felt > 0)) {return new double[3];}
        double r = Double.isFinite(regulatedIntensity) ? Math.max(0.0, Math.min(felt, regulatedIntensity)) : felt;
        double f = r / felt;
        double scale = (r * f - felt) / total;
        return new double[]{scale * pad.pleasure(), scale * pad.arousal(), scale * pad.dominance()};
    }
}
