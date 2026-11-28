package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.drive.CuriosityChannel;
import io.casehub.neocortex.mindmap.intelligence.InformationGapScore;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What the curiosity drive found at its last evaluation for an agent. It is recomputed from
 * the knowledge graph on every drive tick; it is saved because parts of a tick read it before
 * the drives tick.
 *
 * @param gaps    the knowledge gaps found, strongest first; null when never evaluated
 * @param channel the curiosity channel computed from them; null when none
 */
public record CuriositySnapshot(@Nullable List<InformationGapScore> gaps, @Nullable CuriosityChannel channel) {
    public CuriositySnapshot {
        gaps = gaps != null ? List.copyOf(gaps) : null;
    }
}
