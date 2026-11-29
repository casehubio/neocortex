package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Set;

/**
 * How strongly an appraised event becomes felt emotion, by personality: the appraisal resolves the
 * situation into stimulus-evaluation numbers and the emotion mapper into intensities; this scales those
 * intensities by the agent's derived {@link AppraisalWeights#negativeReactivity()} (emotions whose ALMA
 * pleasure is negative) and {@link AppraisalWeights#positiveReactivity()} (pleasure positive). It is
 * mechanical and independent of the appraisal strategy; it does not rely on a model reading personality.
 *
 * <p>Form: {@code i' = 1 − (1 − i)^g}. A gain above 1 raises an intensity by a share of its headroom, as
 * {@code InteractionModulation.raise} does for the anger gain, so a response approaches 1 but never reaches
 * it; a gain below 1 lowers it; {@code g = 1} returns the result itself (bit-for-bit neutral). The emotion's
 * PAD projection is scaled with its intensity, so the mood push (the intensity-weighted centre, §3 of the
 * rationale) and regulation effort follow. Basis: published finding for the direction (Larsen &amp; Ketelaar
 * 1991; Carver &amp; White 1994, see {@code CognitiveDerivationEngine.deriveAppraisalWeights}); the form is a
 * design choice.
 *
 * <p>Relief, fears-confirmed, satisfaction and disappointment are left alone: {@link ProspectEmotions} settles
 * them from the previous appraisal's fear or hope, which already carries the gain, so scaling them again would
 * count the trait twice. Neutral-pleasure emotions are not scaled.
 */
public final class ReactivityGain {

    private ReactivityGain() {}

    static final Set<EmotionType> PROSPECT_OUTCOMES =
            EnumSet.of(EmotionType.RELIEF, EmotionType.FEARS_CONFIRMED, EmotionType.SATISFACTION, EmotionType.DISAPPOINTMENT);

    /** The result with its emotions scaled by the agent's reactivity; {@code result} itself when nothing changes. */
    public static AppraisalResult apply(AppraisalResult result, @Nullable AppraisalWeights weights) {
        if (result == null || weights == null) {return result;}
        double neg = weights.negativeReactivity();
        double pos = weights.positiveReactivity();
        if (neg == 1.0 && pos == 1.0) {return result;}
        var out = new ArrayList<CognitiveEmotion>(result.emotions().size());
        boolean changed = false;
        for (var e : result.emotions()) {
            double g = gainFor(e.type(), neg, pos);
            if (g == 1.0 || !(e.intensity() > 0.0)) {
                out.add(e);
                continue;
            }
            double scaled = scale(e.intensity(), g);
            out.add(withIntensity(e, scaled));
            changed = true;
        }
        if (!changed) {return result;}
        return new AppraisalResult(out, result.actionTendencies(), result.updatedHabituation(),
                                   result.narrative(), result.secDimensions());
    }

    /** {@code 1 − (1 − i)^g} for {@code i} in [0, 1]; identity at {@code g = 1}. */
    static double scale(double intensity, double gain) {
        double i = Math.max(0.0, Math.min(1.0, intensity));
        if (gain == 1.0) {return i;}
        double s = 1.0 - Math.pow(1.0 - i, gain);
        return Double.isFinite(s) ? Math.max(0.0, Math.min(1.0, s)) : i;
    }

    static double gainFor(EmotionType type, double neg, double pos) {
        if (PROSPECT_OUTCOMES.contains(type)) {return 1.0;}
        double pleasure = AlmaPadTable.project(type, 1.0).pleasure();
        if (pleasure < 0.0) {return neg;}
        if (pleasure > 0.0) {return pos;}
        return 1.0;
    }

    private static CognitiveEmotion withIntensity(CognitiveEmotion e, double intensity) {
        double f = e.intensity() > 0 ? intensity / e.intensity() : 1.0;
        var pad = e.pad();
        var scaledPad = pad != null
                        ? new PadProjection(clamp(pad.pleasure() * f), clamp(pad.arousal() * f), clamp(pad.dominance() * f))
                        : null;
        return new CognitiveEmotion(e.type(), intensity, e.subjectId(), e.onset(), e.source(), scaledPad);
    }

    private static double clamp(double v) {
        return Double.isFinite(v) ? Math.max(-1.0, Math.min(1.0, v)) : 0.0;
    }
}
