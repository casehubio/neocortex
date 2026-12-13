package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.memory.personality.PersonalityWeights;

import java.util.List;

/**
 * Personality settings of an agent.
 *
 * <p><b>Provenance:</b> unsourced — {@code expressionStyles}: see {@link ExpressionStyleDefaults}. No claim behind its
 * rules was compared with a text; not yet searched with a browser (2026-12-13).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance).
 * {@code CognitiveDefaults}, {@code EffectiveCognitiveDefaults} and {@code LearningProfile} pass the value on; nothing
 * in the pipeline reads the phrases. The component was removed on 2026-12-12 (B7) and restored on 2026-12-13.
 *
 * @param expressionStyles the derived per-drive expression styles; null when the agent has no facets.
 */
public record PersonalityProfile(
        PersonalityWeights personality,
        Double personalityDominance,
        ExpressionStyleDefaults expressionStyles,
        AttachmentProfile attachment,
        List<PersonalityFacet> facets
) {
    public PersonalityProfile {
        facets = facets != null ? List.copyOf(facets) : List.of();
    }
}
