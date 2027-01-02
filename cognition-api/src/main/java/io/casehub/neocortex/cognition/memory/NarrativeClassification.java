package io.casehub.neocortex.cognition.memory;

import org.jspecify.annotations.Nullable;

import java.util.Set;

// Provenance: published model — McAdams (1993, 2001, 2006) narrative identity taxonomy
public record NarrativeClassification(
    @Nullable String narrativeRole,
    Set<String> agencyThemes,
    Set<String> communionThemes,
    @Nullable String reasoningLevel
) {
    public static final NarrativeClassification EMPTY =
        new NarrativeClassification(null, Set.of(), Set.of(), null);

    public NarrativeClassification {
        agencyThemes = agencyThemes != null ? Set.copyOf(agencyThemes) : Set.of();
        communionThemes = communionThemes != null ? Set.copyOf(communionThemes) : Set.of();
    }

    public boolean isEmpty() {
        return narrativeRole == null
            && agencyThemes.isEmpty()
            && communionThemes.isEmpty()
            && reasoningLevel == null;
    }
}
