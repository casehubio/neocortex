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
        for (var e : emotions) {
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
     * How the centre moves when the strongest emotion of {@code type} is brought from its own
     * intensity to {@code regulatedIntensity} (its PAD scaled with it): the mood change that
     * regulating it makes. Regulating an emotion removes at most what that emotion contributed
     * to the appraisal's mood signal. The earlier signal was the emotion's whole PAD change,
     * which for one emotion among several removed more than the appraisal had added, so a run of
     * regulated insults moved pleasure up. Returns zeros when nothing changes.
     */
    public static double[] shiftWhenRegulated(List<CognitiveEmotion> emotions, EmotionType type, double regulatedIntensity) {
        var before = of(emotions);
        if (before == null) {return new double[3];}
        int index = -1;
        for (int i = 0; i < emotions.size(); i++) {
            var e = emotions.get(i);
            if (e.type() == type && (index < 0 || e.intensity() > emotions.get(index).intensity())) {index = i;}
        }
        if (index < 0) {return new double[3];}
        var target = emotions.get(index);
        double r = Double.isFinite(regulatedIntensity) ? Math.max(0.0, Math.min(1.0, regulatedIntensity)) : target.intensity();
        double f = target.intensity() > 0 ? r / target.intensity() : 0.0;
        var changed = new ArrayList<CognitiveEmotion>(emotions);
        var pad = target.pad();
        changed.set(index, new CognitiveEmotion(target.type(), r, target.subjectId(), target.onset(), target.source(),
                pad == null ? null : new PadProjection(pad.pleasure() * f, pad.arousal() * f, pad.dominance() * f)));
        var after = of(changed);
        if (after == null) {return new double[]{-before[0], -before[1], -before[2]};}
        return new double[]{after[0] - before[0], after[1] - before[1], after[2] - before[2]};
    }
}
