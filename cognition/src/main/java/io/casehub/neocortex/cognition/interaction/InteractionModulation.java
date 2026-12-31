package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;

/**
 * How the state an exchange meets changes its appraisal. Two steps, around habituation:
 *
 * <ol>
 *   <li>{@link #shiftAppraisal} — before habituation. Low patience changes the appraisal itself,
 *       not only its strength: the act is seen as less conducive, more someone else's doing and
 *       more pressing. Boredom lowers relevance. When the appraisal carries its check vector, the
 *       emotions are re-derived from the shifted checks and any negative emotion the shift
 *       strengthens or creates is merged in.</li>
 *   <li>{@link #amplify} — after habituation. The anger family is raised by accumulated
 *       irritation and, under provocation, by depletion, sharing one bounded extra gain and
 *       scaled relative to each emotion's own intensity, so a faint emotion stays faint; when a
 *       provoking act meets standing irritation, irritation itself is expressed as anger, its
 *       share of the act's provocation ({@code p·E}), as a floor on the anger the act produces
 *       (whatever other anger-family emotion the appraisal holds). Sensitisation acts on the
 *       response through the weakened habituation decrement. Interest and joy are damped by
 *       boredom.</li>
 * </ol>
 */
public final class InteractionModulation {

    /** Sensitisation scale of the bounded state {@code σ = 1 − exp(−rate·S)} read by the sensitising weight. */
    static final double SENSITISATION_RATE = 0.5;
    /** Interest and joy lost at full boredom. */
    static final double BOREDOM_DAMPING = 0.5;
    /** Relevance lost at full boredom. */
    static final double BOREDOM_RELEVANCE_DROP = 0.4;
    /** Smallest provocation and irritation at which irritation is voiced as anger when appraisal gave none. */
    static final double INJECT_PROVOCATION = 0.1;
    static final double INJECT_IRRITATION = 0.15;

    private InteractionModulation() {}

    public static AppraisalResult shiftAppraisal(AppraisalResult result, InteractionDynamics.Assessment a,
                                                 InteractionDynamicsConfig config, String subjectId) {
        return shiftAppraisal(result, a, config, subjectId, java.time.Instant.now());
    }

    /** As the four-argument form, with {@code now} as the onset of the remapped emotions. */
    public static AppraisalResult shiftAppraisal(AppraisalResult result, InteractionDynamics.Assessment a,
                                                 InteractionDynamicsConfig config, String subjectId,
                                                 java.time.Instant now) {
        var dims = result.secDimensions();
        if (dims.isEmpty()) {return result;}
        double u = a.impatience();
        double boredom = a.boredom();
        if (u < 1e-6 && boredom < 1e-6) {return result;}
        var shifted = new HashMap<String, Double>(dims);
        if (u > 0) {
            double c = dims.getOrDefault(SecDimensions.CONDUCIVENESS, 0.0);
            shifted.put(SecDimensions.CONDUCIVENESS, clamp(c - config.impatienceConducivenessShift() * u, -1, 1));
            double oa = dims.getOrDefault(SecDimensions.OTHER_AGENCY, 0.5);
            shifted.put(SecDimensions.OTHER_AGENCY, clamp(Math.max(oa, 0.5 + 0.5 * u), 0, 1));
            double urg = dims.getOrDefault(SecDimensions.URGENCY, 0.0);
            shifted.put(SecDimensions.URGENCY, clamp(urg + config.impatienceUrgencyShift() * u, 0, 1));
        }
        if (boredom > 0 && dims.containsKey(SecDimensions.RELEVANCE)) {
            shifted.put(SecDimensions.RELEVANCE,
                        clamp(dims.get(SecDimensions.RELEVANCE) * (1.0 - BOREDOM_RELEVANCE_DROP * boredom), 0, 1));
        }
        var remapped = EmotionMapper.mapEmotions(List.of(new SecResult("interaction-dynamics", shifted)), subjectId, now);
        var byType = new EnumMap<EmotionType, CognitiveEmotion>(EmotionType.class);
        for (var e : result.emotions()) {byType.merge(e.type(), e, (x, y) -> x.intensity() >= y.intensity() ? x : y);}
        for (var e : remapped) {
            if (!InteractionDynamics.ANGER_FAMILY.contains(e.type()) && e.type() != EmotionType.DISTRESS) {continue;}
            var existing = byType.get(e.type());
            if (existing == null || existing.intensity() < e.intensity()) {byType.put(e.type(), e);}
        }
        return new AppraisalResult(new ArrayList<>(byType.values()), result.actionTendencies(),
                                   result.updatedHabituation(), result.narrative(), shifted);
    }

    /**
     * Largest extra gain the amplifiers together may add to the anger family: the gain is
     * at most {@code 1 + AMPLIFICATION_HEADROOM}. Design choice (one, so that with the raise form
     * an emotion of intensity {@code i} becomes at most {@code 1 - (1 - i)^2}: a 0.56 reproach at
     * most 0.81, a 0.1 one at most 0.19).
     */
    static final double AMPLIFICATION_HEADROOM = 1.0;

    /**
     * Gain on the anger family from accumulated irritation and (under provocation) depletion.
     *
     * <p>The two do not multiply. Each contributes an extra gain no larger than its configured
     * maximum, and the extras share one headroom: {@code extra = H·(1 − Π(1 − e_k/H))} with
     * {@code H = AMPLIFICATION_HEADROOM}. One source alone gives its own extra; both together
     * approach {@code H} without passing it. Multiplying them (an earlier form) let moderate
     * states compound to a gain near six. The composition rule is a design choice.
     *
     * <p>Sensitisation is not a source here. Until 2026-11-29 it was a third one, and under
     * sustained provocation it filled the shared headroom on its own (its share
     * {@code 1 − exp(−0.5·S)} was 0.92 by the tenth insult a minute apart, and S carries no
     * personality), so a higher irritation, the state that carries the agent's Hostility,
     * Emotional Lability and reappraisal capacity, changed the gain by almost nothing (0.0014
     * against 0.0199 unsensitised for irritation 0.75 against 0.85, {@code IrritationPassThroughTest}).
     * A share of a common headroom cannot both stay large while irritation is low and give way to
     * irritation later without making the anger fall as irritation rises over part of the range
     * (any such weighting was non-monotone). S and irritation are leaky sums of the same partner's
     * provocations, so the sensitisation term also counted that history a second time. Each state
     * now acts once on the felt response: sensitisation through the weakened habituation decrement
     * ({@link InteractionDynamics#provocation}; the decremental side of dual-process theory, Groves
     * &amp; Thompson 1970), irritation through this gain or the floor in {@link #amplify},
     * whichever is larger. Basis: published finding for the direction (trait anger acts under
     * provocation, Bettencourt et al. 2006; high trait anger, more state anger across provocations,
     * Deffenbacher et al. 1996; both abstracts); counting each state once is a first-principles
     * design choice, no new constant.
     */
    public static double angerGain(InteractionDynamics.Assessment a, InteractionDynamics.Provocation p,
                                   InteractionDynamicsConfig config) {
        double irr = config.irritationAngerGain() * a.effectiveIrritation();
        double dep = config.depletionAngerGain() * a.depletion() * p.provocation();
        double g = 1.0 + sharedExtra(irr, dep);
        return Double.isFinite(g) ? g : 1.0;
    }

    /** Combines extra gains so that together they approach, but never pass, {@link #AMPLIFICATION_HEADROOM}. */
    static double sharedExtra(double... extras) {
        double h = AMPLIFICATION_HEADROOM;
        double untouched = 1.0;
        for (double e : extras) {
            double share = Double.isFinite(e) ? Math.max(0.0, Math.min(1.0, e / h)) : 0.0;
            untouched *= 1.0 - share;
        }
        return h * (1.0 - untouched);
    }

    public static AppraisalResult amplify(AppraisalResult result, InteractionDynamics.Assessment a,
                                          InteractionDynamics.Provocation p, InteractionDynamicsConfig config,
                                          String subjectId, Instant now) {
        double gain = angerGain(a, p, config);
        double damp = 1.0 - BOREDOM_DAMPING * a.boredom();
        var out = new ArrayList<CognitiveEmotion>(result.emotions().size() + 1);
        for (var e : result.emotions()) {
            if (io.casehub.neocortex.cognition.appraisal.FortunesOfOthers.aboutSomeoneElse(e, a.partnerId())) {
                out.add(e);
            } else if (InteractionDynamics.ANGER_FAMILY.contains(e.type())) {
                out.add(scaled(e, raise(e.intensity(), gain)));
            } else if ((e.type() == EmotionType.INTEREST || e.type() == EmotionType.JOY) && damp < 1.0) {
                out.add(scaled(e, e.intensity() * damp));
            } else {
                out.add(e);
            }
        }
        double floor = angerFloor(a, p);
        if (floor > 0) {
            // Standing irritation voiced as anger, no stronger than the act that provoked it: the
            // provocation sets the scale and irritation the share of it, p·E. It is a floor on the
            // anger the act produces, whatever else the appraisal holds: the state process
            // contributes to the response alongside the habituating pathway (dual-process theory,
            // Groves & Thompson 1970), so a stimulus-specific emotion that has habituated does not
            // take the standing anger with it (finding 23). A floor, not a sum: the amplified
            // pathway already carries irritation in its gain, and adding the two would count
            // irritation twice. Design choice. Irritation is not raised by sensitisation here
            // (until 2026-11-29 it was, p·(1 − (1 − E)^(1 + e_S))): both are sums of the same
            // provocations, and the raise mapped every irritation above about 0.7 to 0.93-0.98 of
            // the provocation once sensitisation had built up, compressing the irritation
            // difference between personalities out of the floor (audit, "personality under
            // sustained provocation").
            double intensity = floor;
            int at = -1;
            for (int k = 0; k < out.size(); k++) {
                if (out.get(k).type() == EmotionType.ANGER && (at < 0 || out.get(k).intensity() > out.get(at).intensity())) {
                    at = k;
                }
            }
            if (at < 0) {
                out.add(new CognitiveEmotion(EmotionType.ANGER, intensity, subjectId, now,
                                             EmotionSource.INTRINSIC, AlmaPadTable.project(EmotionType.ANGER, intensity)));
            } else if (out.get(at).intensity() < intensity) {
                var existing = out.get(at);
                out.set(at, new CognitiveEmotion(EmotionType.ANGER, intensity, existing.subjectId(), existing.onset(),
                                                 existing.source(), AlmaPadTable.project(EmotionType.ANGER, intensity)));
            }
        }
        return new AppraisalResult(out, result.actionTendencies(), result.updatedHabituation(),
                                   result.narrative(), result.secDimensions());
    }

    /**
     * The anger floor {@link #amplify} applies: standing irritation voiced as anger, {@code p·E}, when the act
     * provokes and irritation stands above their thresholds and the result exceeds 0.01; otherwise 0.
     */
    public static double angerFloor(InteractionDynamics.Assessment a, InteractionDynamics.Provocation p) {
        if (p.provocation() < INJECT_PROVOCATION || a.effectiveIrritation() < INJECT_IRRITATION) {return 0.0;}
        double intensity = p.provocation() * Math.max(0.0, Math.min(1.0, a.effectiveIrritation()));
        return intensity > 0.01 ? intensity : 0.0;
    }

    /**
     * Raises an intensity by a gain while staying below 1: {@code 1 - (1 - i)^gain}. A gain of 1
     * leaves it unchanged; the result approaches but never reaches the ceiling.
     */
    static double raise(double intensity, double gain) {
        double i = Math.max(0.0, Math.min(1.0, intensity));
        if (gain <= 1.0) {return i;}
        double raised = 1.0 - Math.pow(1.0 - i, gain);
        return Double.isFinite(raised) ? Math.min(0.999, raised) : i;
    }

    private static CognitiveEmotion scaled(CognitiveEmotion e, double intensity) {
        double f = e.intensity() > 0 ? intensity / e.intensity() : 1.0;
        var pad = e.pad();
        var scaledPad = pad != null
                        ? new PadProjection(clamp(pad.pleasure() * f, -1, 1), clamp(pad.arousal() * f, -1, 1),
                                            clamp(pad.dominance() * f, -1, 1))
                        : null;
        return new CognitiveEmotion(e.type(), intensity, e.subjectId(), e.onset(), e.source(), scaledPad);
    }

    private static double clamp(double v, double lo, double hi) {
        return Double.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : 0.0;
    }
}
