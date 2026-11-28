package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.cognitive.index.DispositionAxes;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The one canonicalisation step for disposition terms used by {@link DispositionWeightMapper}:
 * both the YAML weight modifiers and the resting-activation rules are looked up by canonical term.
 *
 * <p>Canonical terms are eidos' {@code ConscientiousnessTerm} (social orientation, rule following,
 * risk appetite, autonomy) and {@code ThomasKilmannTerm} (conflict mode). Synonyms are the eidos
 * aliases plus legacy host values. An unknown term is logged (once per term) and treated as unset,
 * i.e. neutral.
 *
 * <p>Ordered axes have a neutral midpoint that leaves the network unchanged: {@code principled},
 * {@code measured}, {@code semi-autonomous}. Social orientation (three styles) and conflict mode
 * (Thomas &amp; Kilmann's five modes in a two-dimensional space) are nominal: every term has an
 * effect and only "unset" is neutral.
 *
 * <p>Mirrors {@code cognitive-index}'s {@code DispositionVocabulary}; when that class is released
 * this one should delegate to it. Differences: autonomy does not accept {@code dependent} or
 * {@code independent} (they are not autonomy terms), and conflict mode has no midpoint here.
 */
public final class CapsDispositionTerms {

    private static final Logger LOG = Logger.getLogger(CapsDispositionTerms.class.getName());

    public static final String SOCIAL_ORIENT = "socialOrient";
    public static final String RULE_FOLLOWING = "ruleFollowing";
    public static final String RISK_APPETITE = "riskAppetite";
    public static final String AUTONOMY = "autonomy";
    public static final String CONFLICT_MODE = "conflictMode";

    public static final List<String> AXES = List.of(SOCIAL_ORIENT, RULE_FOLLOWING, RISK_APPETITE, AUTONOMY, CONFLICT_MODE);

    private static final Map<String, List<String>> CANONICAL = Map.of(
            SOCIAL_ORIENT, List.of("collaborative", "independent", "facilitative"),
            RULE_FOLLOWING, List.of("strict", "principled", "flexible"),
            RISK_APPETITE, List.of("conservative", "measured", "bold"),
            AUTONOMY, List.of("directed", "semi-autonomous", "autonomous"),
            CONFLICT_MODE, List.of("competing", "collaborating", "compromising", "avoiding", "accommodating"));

    private static final Map<String, String> MIDPOINT = Map.of(
            RULE_FOLLOWING, "principled",
            RISK_APPETITE, "measured",
            AUTONOMY, "semi-autonomous");

    private static final Map<String, Map<String, String>> SYNONYMS = Map.of(
            SOCIAL_ORIENT, Map.ofEntries(
                    Map.entry("team-oriented", "collaborative"), Map.entry("cooperative", "collaborative"),
                    Map.entry("autonomous-social", "independent"), Map.entry("self-directed", "independent"),
                    Map.entry("supportive", "facilitative"), Map.entry("enabling", "facilitative"),
                    Map.entry("gregarious", "collaborative"), Map.entry("reserved", "independent"),
                    Map.entry("selective", "independent"), Map.entry("competitive", "independent")),
            RULE_FOLLOWING, Map.of(
                    "rule-bound", "strict", "compliant", "strict",
                    "values-based", "principled", "moderate", "principled",
                    "adaptive", "flexible", "pragmatic", "flexible"),
            RISK_APPETITE, Map.of(
                    "risk-averse", "conservative", "cautious", "conservative",
                    "balanced", "measured", "moderate", "measured", "calculated", "measured",
                    "risk-tolerant", "bold", "adventurous", "bold"),
            AUTONOMY, Map.of(
                    "instruction-following", "directed", "low", "directed", "guided", "directed",
                    "bounded-autonomy", "semi-autonomous", "moderate", "semi-autonomous", "medium", "semi-autonomous",
                    "self-governing", "autonomous", "agentic", "autonomous", "high", "autonomous"),
            CONFLICT_MODE, Map.of(
                    "competitive", "competing", "confrontational", "competing",
                    "cooperative", "collaborating", "collaborative", "collaborating",
                    "compromise", "compromising",
                    "avoidant", "avoiding",
                    "deferring", "accommodating", "harmonizing", "accommodating"));

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private CapsDispositionTerms() {}

    public static List<String> canonicalTerms(String axis) {
        return CANONICAL.get(axis);
    }

    public static Map<String, String> synonyms(String axis) {
        return SYNONYMS.get(axis);
    }

    public static Optional<String> midpoint(String axis) {
        return Optional.ofNullable(MIDPOINT.get(axis));
    }

    /** Canonical form of {@code raw} on {@code axis}; empty when blank or unknown. */
    public static Optional<String> canonical(String axis, String raw) {
        if (raw == null || raw.isBlank()) {return Optional.empty();}
        String key = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-').replace(' ', '-');
        if (CANONICAL.get(axis).contains(key)) {return Optional.of(key);}
        return Optional.ofNullable(SYNONYMS.get(axis).get(key));
    }

    /** Canonical term, or {@code null} for unset and unknown terms (unknown terms are logged). */
    static String resolve(String axis, String raw) {
        Optional<String> c = canonical(axis, raw);
        if (c.isEmpty() && raw != null && !raw.isBlank() && WARNED.add(axis + "=" + raw)) {
            LOG.warning("Unknown CAPS disposition term " + axis + "='" + raw
                        + "'; treated as neutral. Canonical terms: " + canonicalTerms(axis));
        }
        return c.orElse(null);
    }

    static String raw(DispositionAxes d, String axis) {
        if (d == null) {return null;}
        return switch (axis) {
            case SOCIAL_ORIENT -> d.socialOrient();
            case RULE_FOLLOWING -> d.ruleFollowing();
            case RISK_APPETITE -> d.riskAppetite();
            case AUTONOMY -> d.autonomy();
            case CONFLICT_MODE -> d.conflictMode();
            default -> throw new IllegalArgumentException(axis);
        };
    }

    /** Every axis canonicalised; unset and unknown terms become {@code null}. */
    public static DispositionAxes canonicalise(DispositionAxes d) {
        return new DispositionAxes(
                resolve(SOCIAL_ORIENT, raw(d, SOCIAL_ORIENT)),
                resolve(RULE_FOLLOWING, raw(d, RULE_FOLLOWING)),
                resolve(RISK_APPETITE, raw(d, RISK_APPETITE)),
                resolve(AUTONOMY, raw(d, AUTONOMY)),
                resolve(CONFLICT_MODE, raw(d, CONFLICT_MODE)));
    }
}
