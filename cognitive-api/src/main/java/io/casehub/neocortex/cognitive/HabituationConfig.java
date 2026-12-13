package io.casehub.neocortex.cognitive;

import java.util.Map;

/**
 * Per-agent habituation parameters.
 *
 * <p><b>Provenance:</b> unsourced — {@code domainModulation}: the design calls the values "per-drive domain patience
 * multipliers" and says "repetition within an active drive's domain habituates slower"
 * (docs/specs/issue-428-cognitive-appraisal-arch/2026-10-04-cognitive-appraisal-architecture-design.md, section 4.5).
 * The code keys the map differently from that design: {@code CognitiveDerivationEngine.deriveHabituationConfig}
 * derives it from goal keywords, 0.5 for each subgraph type a goal names, not from drives. No source is recorded for
 * the direction or for 0.5 in the citation audits (docs/research/2026-11-29-citation-audit.md,
 * docs/research/2026-12-12-citation-audit-2.md) or in docs/research/2026-12-13-decision-literature.md; not yet
 * searched with a browser (2026-12-13).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). Because nothing
 * reads it, no code yet fixes how a factor is applied to the rate. It was removed on 2026-12-12 (B7) for having no
 * reader and no source, and restored on 2026-12-13: neither is a reason to delete under the provenance rule.
 *
 * @param habituationRate  how fast a repeated emotion fades for this agent. The appraisal step reads it as a
 *                         multiple of the neutral rate 0.2: the share of an emotion lost per repetition is the
 *                         law's constant × {@code habituationRate / 0.2} ({@code HabituationResponse} in the
 *                         cognition module).
 * @param domainModulation per-domain factor on habituation, keyed by subgraph type (PROJECT, PERSON, RESEARCH_AREA,
 *                         ORGANISATION); empty when the agent's goals name no domain. Null reads as empty.
 */
public record HabituationConfig(
        double habituationRate,
        double noveltyThreshold,
        double repetitionTolerance,
        Map<String, Double> domainModulation) {
    public HabituationConfig {
        if (domainModulation == null) domainModulation = Map.of();
        else domainModulation = Map.copyOf(domainModulation);
    }

    public static HabituationConfig defaults() {
        return new HabituationConfig(0.2, 0.3, 5.0, Map.of());
    }
}
