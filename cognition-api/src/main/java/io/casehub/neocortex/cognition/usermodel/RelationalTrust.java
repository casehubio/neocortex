package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * How far an agent trusts one other person, on the evidence of the exchanges it has had with them.
 * One value per (agent, other), held by the user model and saved with it.
 *
 * <p><b>Update.</b> Only an exchange the agent observed changes trust ({@link #after}); with no
 * exchange trust does not move. A good exchange of size {@code m} closes a share of the distance to
 * full trust, {@code Δ = FORMATION_GAIN × trustFormationRate × m × (1 − wariness) × (1 − trust)}; a
 * bad one removes a share of what is held, {@code Δ = LOSS_GAIN × conflict × m × trust}, where
 * {@code conflict} is the agent's derived {@link ConflictInterpretation} multiplier
 * ({@link #conflictMultiplier}). Bad exchanges move trust more than good exchanges of the same size,
 * the asymmetry principle (Slovic 1993; published finding for the direction, the ratio is a design
 * choice). Because the loss is a share of what is held, the same harmful act from someone trusted
 * costs more than from someone already distrusted. Near zero trust the asymmetry reverses (below
 * 0.14 at a formation rate of 0.5): there is little left to lose.
 *
 * <p><b>Repair.</b> A bad exchange also leaves wariness, {@code w ← w + (1 − w) × m × trust before},
 * which slows every later gain; each good exchange heals a share of it,
 * {@code w ← w × (1 − WARINESS_HEALING × m)}. So trust lost to a betrayal comes back more slowly than
 * it was first built, and one good act does not restore it (design choice; no repo source gives a
 * repair rate). A bad exchange from someone trusted above the neutral prior is a betrayal: the trust
 * held before it is kept as {@link #betrayedFrom} until trust is back at that level.
 *
 * <p>Only one value: the three bases of trust in Mayer, Davis &amp; Schoorman (1995) — ability,
 * benevolence, integrity — are not separated, because the events the pipeline observes carry one
 * appraised valence and no information about which basis an act bears on; one value is what that
 * evidence supports (design choice).
 *
 * @param value       trust in [0, 1]; {@link #NEUTRAL_PRIOR} is the view of someone with no evidence
 * @param wariness    in [0, 1]: how much of a good exchange is discounted after a bad one
 * @param events      number of good or bad exchanges this trust rests on
 * @param lastEvent   when the last of them was observed, on the pipeline clock
 * @param betrayedFrom trust held before the last betrayal, while trust is still below it; else null
 */
public record RelationalTrust(double value, double wariness, int events, @Nullable Instant lastEvent,
                              @Nullable Double betrayedFrom) {

    /** Trust in someone the agent has no evidence about: neither trusted nor distrusted. Design choice. */
    public static final double NEUTRAL_PRIOR = 0.5;
    /**
     * Share of the distance to full trust one good exchange of size 1 closes at trust formation rate 1.
     * Design choice, set against the scripted relationship arc of the longitudinal harness (S10): a
     * neutral agent's trust in someone uniformly friendly passes 0.6 within a few exchanges, so while a
     * relationship is new it is familiarity, not trust, that holds the stage back.
     */
    public static final double FORMATION_GAIN = 0.16;
    /**
     * Share of held trust one bad exchange of size 1 removes for a neutral conflict interpretation.
     * Design choice; larger than {@link #FORMATION_GAIN} (Slovic 1993: trust is easier to destroy than
     * to create — published finding for the direction only).
     */
    public static final double LOSS_GAIN = 0.5;
    /** Share of wariness one good exchange of size 1 heals. Design choice. */
    public static final double WARINESS_HEALING = 0.3;
    /** Size given to an exchange whose signal carries only good / bad / neutral. Design choice. */
    public static final double DEFAULT_EVENT_SIZE = 0.5;

    public RelationalTrust {
        if (!(value >= 0.0 && value <= 1.0)) {throw new IllegalArgumentException("value must be in [0,1], got " + value);}
        if (!(wariness >= 0.0 && wariness <= 1.0)) {
            throw new IllegalArgumentException("wariness must be in [0,1], got " + wariness);
        }
        if (events < 0) {throw new IllegalArgumentException("events must be >= 0, got " + events);}
    }

    /** The view of someone the agent has had no good or bad exchange with. */
    public static RelationalTrust prior() {
        return new RelationalTrust(NEUTRAL_PRIOR, 0.0, 0, null, null);
    }

    /** Trust on the [-1, 1] scale of {@code RelationalSchema.trust}: {@code 2 × value − 1}. */
    public double signed() {
        return 2.0 * value - 1.0;
    }

    /** False while trust is below what it was before the last betrayal. */
    public boolean recovered() {
        return betrayedFrom == null;
    }

    /**
     * Trust after one observed exchange.
     *
     * @param quality            whether the exchange went well or badly for the agent; neutral changes nothing
     * @param size               how good or bad it was, in [0, 1] (clamped)
     * @param trustFormationRate the agent's derived trust formation rate, in [0, 1]
     * @param conflict           the agent's derived conflict interpretation
     * @param at                 when it was observed, on the pipeline clock
     */
    public RelationalTrust after(QualitySignal quality, double size, double trustFormationRate,
                                 ConflictInterpretation conflict, Instant at) {
        return after(quality, size, trustFormationRate, conflict, at, false);
    }

    /**
     * Trust after one observed exchange, saying whether the exchange's size was appraised with the
     * relationship in view.
     *
     * <p><b>History applied once.</b> When {@code relationshipAppraised} is true, the appraisal that gave
     * {@code size} already read the relationship (how far the other is trusted, whether a betrayal has
     * been recovered from), so a good act from someone distrusted arrives already appraised as smaller.
     * Discounting its gain by wariness as well would apply the same history to the same act twice. Then
     * the gain is {@code FORMATION_GAIN × trustFormationRate × size × (1 − trust)}, with no wariness
     * factor; wariness still heals as before, the betrayal is still remembered ({@link #betrayedFrom}),
     * and the loss side is unchanged. When false (scripted or relationship-blind appraisal, and every
     * signal that carries no appraised size) wariness applies as in
     * {@link #after(QualitySignal, double, double, ConflictInterpretation, Instant)}, so repair stays
     * slower than formation.
     *
     * <p>Evidence (one small model, one recorded post-betrayal state; report
     * {@code 2026-11-29-where-personality-and-relationship-act.md}, Q2): the model's reading of the
     * relationship cut the repair act's appraised size ×0.56, wariness cut the gain ×0.525 more, a
     * compound ×0.29 against the single discount intended. That a prior evaluation of a person biases how
     * a new act from them is read is a published finding (direction only; Bradbury &amp; Fincham 1990;
     * Rempel, Ross &amp; Holmes 2001); which path carries it, and that it is one path, are design choices.
     *
     * @param relationshipAppraised whether {@code size} comes from an appraisal that read the relationship
     */
    public RelationalTrust after(QualitySignal quality, double size, double trustFormationRate,
                                 ConflictInterpretation conflict, Instant at, boolean relationshipAppraised) {
        Objects.requireNonNull(quality, "quality");
        Objects.requireNonNull(at, "at");
        if (quality == QualitySignal.NEUTRAL) {return this;}
        double m = clamp01(Double.isFinite(size) ? Math.abs(size) : DEFAULT_EVENT_SIZE);
        double rate = clamp01(Double.isFinite(trustFormationRate) ? trustFormationRate : NEUTRAL_PRIOR);
        if (quality == QualitySignal.POSITIVE) {
            double discount = relationshipAppraised ? 1.0 : 1.0 - wariness;
            double next = clamp01(value + FORMATION_GAIN * rate * m * discount * (1.0 - value));
            double w = clamp01(wariness * (1.0 - WARINESS_HEALING * m));
            Double from = betrayedFrom != null && next < betrayedFrom ? betrayedFrom : null;
            return new RelationalTrust(next, w, events + 1, at, from);
        }
        double loss = clamp01(LOSS_GAIN * conflictMultiplier(conflict) * m);
        double next = clamp01(value * (1.0 - loss));
        double w = clamp01(wariness + (1.0 - wariness) * m * value);
        Double from = betrayedFrom;
        if (value > NEUTRAL_PRIOR) {from = from == null ? value : Math.max(from, value);}
        return new RelationalTrust(next, w, events + 1, at, from);
    }

    /**
     * How strongly a bad exchange counts against someone, by the agent's conflict interpretation: one
     * who reads conflict as something to repair discounts it, one who disengages weighs it more. The
     * values are the ones the user model's familiarity and the relational-schema phase already use
     * (design choices, not from a source).
     */
    public static double conflictMultiplier(ConflictInterpretation conflict) {
        return switch (conflict == null ? ConflictInterpretation.NEUTRAL : conflict) {
            case REPAIR -> 0.6;
            case INFORMATION -> 0.9;
            case NEUTRAL -> 1.0;
            case DISENGAGE -> 1.4;
        };
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
