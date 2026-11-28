/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognitive.index;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * Canonical disposition-axis vocabulary and the single canonicalisation step used by
 * {@link CognitiveDerivationEngine}.
 * <p>
 * Canonical terms mirror eidos: {@code ConscientiousnessTerm} (rule following, risk appetite,
 * social orientation, autonomy) and {@code ThomasKilmannTerm} (conflict mode). Synonyms are the
 * eidos aliases plus legacy host values (e.g. {@code autonomy: low/high}, {@code calculated},
 * {@code cooperative}). An unrecognised term is reported (logged once per term, and through the
 * {@code onUnknown} callback) and then treated as unset, i.e. neutral.
 */
public final class DispositionVocabulary {

    private static final Logger LOG = Logger.getLogger(DispositionVocabulary.class.getName());

    /** The five disposition axes. */
    public enum Axis {
        SOCIAL_ORIENT("socialOrient"),
        RULE_FOLLOWING("ruleFollowing"),
        RISK_APPETITE("riskAppetite"),
        AUTONOMY("autonomy"),
        CONFLICT_MODE("conflictMode");

        private final String field;

        Axis(String field) {this.field = field;}

        public String field() {return field;}

        public String valueOf(DispositionAxes axes) {
            if (axes == null) {return null;}
            return switch (this) {
                case SOCIAL_ORIENT -> axes.socialOrient();
                case RULE_FOLLOWING -> axes.ruleFollowing();
                case RISK_APPETITE -> axes.riskAppetite();
                case AUTONOMY -> axes.autonomy();
                case CONFLICT_MODE -> axes.conflictMode();
            };
        }

        public DispositionAxes with(DispositionAxes axes, String term) {
            DispositionAxes a = axes != null ? axes : new DispositionAxes(null, null, null, null, null);
            return switch (this) {
                case SOCIAL_ORIENT -> new DispositionAxes(term, a.ruleFollowing(), a.riskAppetite(), a.autonomy(), a.conflictMode());
                case RULE_FOLLOWING -> new DispositionAxes(a.socialOrient(), term, a.riskAppetite(), a.autonomy(), a.conflictMode());
                case RISK_APPETITE -> new DispositionAxes(a.socialOrient(), a.ruleFollowing(), term, a.autonomy(), a.conflictMode());
                case AUTONOMY -> new DispositionAxes(a.socialOrient(), a.ruleFollowing(), a.riskAppetite(), term, a.conflictMode());
                case CONFLICT_MODE -> new DispositionAxes(a.socialOrient(), a.ruleFollowing(), a.riskAppetite(), a.autonomy(), term);
            };
        }
    }

    private static final Map<Axis, List<String>> CANONICAL = Map.of(
            Axis.SOCIAL_ORIENT, List.of("collaborative", "independent", "facilitative"),
            Axis.RULE_FOLLOWING, List.of("strict", "principled", "flexible"),
            Axis.RISK_APPETITE, List.of("conservative", "measured", "bold"),
            Axis.AUTONOMY, List.of("directed", "semi-autonomous", "autonomous"),
            Axis.CONFLICT_MODE, List.of("competing", "collaborating", "compromising", "avoiding", "accommodating"));

    /**
     * Neutral midpoint per ordered axis. Social orientation is nominal (three distinct styles), so it has
     * no midpoint: every term has an effect and only "unset" is neutral. Compromising is the Thomas-Kilmann
     * midpoint (intermediate assertiveness and cooperativeness; Thomas 1992).
     */
    private static final Map<Axis, String> MIDPOINT = Map.of(
            Axis.RULE_FOLLOWING, "principled",
            Axis.RISK_APPETITE, "measured",
            Axis.AUTONOMY, "semi-autonomous",
            Axis.CONFLICT_MODE, "compromising");

    // eidos aliases first, then legacy host vocabulary.
    private static final Map<Axis, Map<String, String>> SYNONYMS = Map.of(
            Axis.SOCIAL_ORIENT, Map.ofEntries(
                    Map.entry("team-oriented", "collaborative"), Map.entry("cooperative", "collaborative"),
                    Map.entry("autonomous-social", "independent"), Map.entry("self-directed", "independent"),
                    Map.entry("supportive", "facilitative"), Map.entry("enabling", "facilitative"),
                    Map.entry("gregarious", "collaborative"), Map.entry("reserved", "independent"),
                    Map.entry("selective", "independent"), Map.entry("competitive", "independent")),
            Axis.RULE_FOLLOWING, Map.of(
                    "rule-bound", "strict", "compliant", "strict",
                    "values-based", "principled", "moderate", "principled",
                    "adaptive", "flexible", "pragmatic", "flexible"),
            Axis.RISK_APPETITE, Map.of(
                    "risk-averse", "conservative", "cautious", "conservative",
                    "balanced", "measured", "moderate", "measured", "calculated", "measured",
                    "risk-tolerant", "bold", "adventurous", "bold"),
            Axis.AUTONOMY, Map.of(
                    "instruction-following", "directed", "low", "directed", "guided", "directed", "dependent", "directed",
                    "bounded-autonomy", "semi-autonomous", "moderate", "semi-autonomous", "medium", "semi-autonomous",
                    "self-governing", "autonomous", "agentic", "autonomous", "high", "autonomous"),
            Axis.CONFLICT_MODE, Map.of(
                    "competitive", "competing", "confrontational", "competing",
                    "cooperative", "collaborating", "collaborative", "collaborating",
                    "compromise", "compromising",
                    "avoidant", "avoiding",
                    "deferring", "accommodating", "harmonizing", "accommodating"));

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private DispositionVocabulary() {}

    public static List<String> canonicalTerms(Axis axis) {
        return CANONICAL.get(axis);
    }

    public static Optional<String> midpoint(Axis axis) {
        return Optional.ofNullable(MIDPOINT.get(axis));
    }

    /** Canonical form of {@code raw} on {@code axis}; empty when blank or unknown. */
    public static Optional<String> canonical(Axis axis, String raw) {
        if (raw == null || raw.isBlank()) {return Optional.empty();}
        String key = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-').replace(' ', '-');
        if (CANONICAL.get(axis).contains(key)) {return Optional.of(key);}
        return Optional.ofNullable(SYNONYMS.get(axis).get(key));
    }

    public static boolean isKnown(Axis axis, String raw) {
        return canonical(axis, raw).isPresent();
    }

    /** Canonicalises every axis; unknown terms are logged once and become {@code null}. */
    public static DispositionAxes canonicalise(DispositionAxes axes) {
        return canonicalise(axes, (axis, term) -> {
            if (WARNED.add(axis.field() + "=" + term)) {
                LOG.warning("Unknown disposition term " + axis.field() + "='" + term
                            + "'; treated as neutral. Canonical terms: " + canonicalTerms(axis));
            }
        });
    }

    public static DispositionAxes canonicalise(DispositionAxes axes, BiConsumer<Axis, String> onUnknown) {
        if (axes == null) {return null;}
        DispositionAxes result = axes;
        for (Axis axis : Axis.values()) {
            String raw = axis.valueOf(axes);
            if (raw == null || raw.isBlank()) {
                result = axis.with(result, null);
                continue;
            }
            Optional<String> c = canonical(axis, raw);
            if (c.isEmpty()) {onUnknown.accept(axis, raw);}
            result = axis.with(result, c.orElse(null));
        }
        return result;
    }

    /** {@code field=term} for every non-blank term that does not canonicalise. */
    public static List<String> unknownTerms(DispositionAxes axes) {
        var unknown = new ArrayList<String>();
        canonicalise(axes, (axis, term) -> unknown.add(axis.field() + "=" + term));
        return List.copyOf(unknown);
    }
}
