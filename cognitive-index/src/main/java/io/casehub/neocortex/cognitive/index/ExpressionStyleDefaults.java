package io.casehub.neocortex.cognitive.index;

import java.util.Map;

/**
 * Derived expression styles of an agent: one phrase per character-drive category (triumph, gloating, scheming,
 * proving-worth, gallantry, distrust, territorial) saying how the agent shows that drive.
 *
 * <p><b>Provenance:</b> unsourced — {@code driveExpressions}: {@code CognitiveDerivationEngine.deriveExpressionStyles}
 * picks each phrase from combinations of high and low facet scores (Grandiosity, Callousness, Manipulativeness,
 * Suspiciousness, Hostility, Risk Taking); each rule carries its own label there. The sources the rules cited before
 * the removal are confirmed as bibliographic records only (docs/research/2026-12-12-citation-audit-2.md, section 3);
 * none of the claims was compared with a text. The cases and their wording are this code's own. Not yet searched with
 * a browser (2026-12-13).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). The type, its
 * derivation and the components that carry it were removed on 2026-12-12 (B7) because nothing read the map, and
 * restored on 2026-12-13: that is not a reason to delete under the provenance rule.
 *
 * @param driveExpressions drive category to phrase; null reads as empty.
 */
public record ExpressionStyleDefaults(Map<String, String> driveExpressions) {

    public ExpressionStyleDefaults {
        driveExpressions = driveExpressions != null ? Map.copyOf(driveExpressions) : Map.of();
    }

    public String expressionFor(String driveCategory) {
        return driveExpressions.getOrDefault(driveCategory, null);
    }

    public static ExpressionStyleDefaults empty() {
        return new ExpressionStyleDefaults(Map.of());
    }
}
