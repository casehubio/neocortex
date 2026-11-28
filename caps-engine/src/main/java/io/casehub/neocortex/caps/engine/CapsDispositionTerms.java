package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.DispositionVocabulary;
import io.casehub.neocortex.cognitive.index.DispositionVocabulary.Axis;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The canonicalisation step for disposition terms used by {@link DispositionWeightMapper}: both
 * the YAML weight modifiers and the resting-activation rules are looked up by canonical term.
 *
 * <p>Terms, synonyms and midpoints are owned by cognitive-index's {@link DispositionVocabulary}
 * (eidos {@code ConscientiousnessTerm} and {@code ThomasKilmannTerm}, plus legacy host values), so
 * CAPS and personality derivation read the same vocabulary. This class only adapts the string axis
 * names used by the topology YAML and reports unknown terms on its own logger, once per term; an
 * unknown term is treated as unset, i.e. neutral.
 *
 * <p>Ordered axes have a neutral midpoint that leaves the network unchanged: {@code principled},
 * {@code measured}, {@code semi-autonomous}, and for conflict mode {@code compromising}, which
 * Thomas &amp; Kilmann place at intermediate assertiveness and cooperativeness (Thomas 1992).
 * Social orientation is nominal: every term has an effect and only "unset" is neutral. On autonomy,
 * {@code dependent} is accepted only as a legacy synonym for {@code directed}; {@code independent}
 * is a social-orientation term and is not an autonomy term.
 */
public final class CapsDispositionTerms {

    private static final Logger LOG = Logger.getLogger(CapsDispositionTerms.class.getName());

    public static final String SOCIAL_ORIENT = "socialOrient";
    public static final String RULE_FOLLOWING = "ruleFollowing";
    public static final String RISK_APPETITE = "riskAppetite";
    public static final String AUTONOMY = "autonomy";
    public static final String CONFLICT_MODE = "conflictMode";

    public static final List<String> AXES = List.of(SOCIAL_ORIENT, RULE_FOLLOWING, RISK_APPETITE, AUTONOMY, CONFLICT_MODE);

    static {
        for (String a : List.of(SOCIAL_ORIENT, RULE_FOLLOWING, RISK_APPETITE, AUTONOMY, CONFLICT_MODE)) {
            axis(a); // field names must match DispositionVocabulary.Axis
        }
    }

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private CapsDispositionTerms() {}

    static Axis axis(String field) {
        for (Axis a : Axis.values()) {
            if (a.field().equals(field)) {return a;}
        }
        throw new IllegalArgumentException("Unknown disposition axis: " + field);
    }

    public static List<String> canonicalTerms(String axis) {
        return DispositionVocabulary.canonicalTerms(axis(axis));
    }

    public static Optional<String> midpoint(String axis) {
        return DispositionVocabulary.midpoint(axis(axis));
    }

    /** Canonical form of {@code raw} on {@code axis}; empty when blank or unknown. */
    public static Optional<String> canonical(String axis, String raw) {
        return DispositionVocabulary.canonical(axis(axis), raw);
    }

    static String raw(DispositionAxes d, String axis) {
        return axis(axis).valueOf(d);
    }

    /** Every axis canonicalised; unset and unknown terms become {@code null} (unknown terms are logged). */
    public static DispositionAxes canonicalise(DispositionAxes d) {
        if (d == null) {return new DispositionAxes(null, null, null, null, null);}
        return DispositionVocabulary.canonicalise(d, (axis, term) -> {
            if (WARNED.add(axis.field() + "=" + term)) {
                LOG.warning("Unknown CAPS disposition term " + axis.field() + "='" + term
                            + "'; treated as neutral. Canonical terms: " + DispositionVocabulary.canonicalTerms(axis));
            }
        });
    }
}
