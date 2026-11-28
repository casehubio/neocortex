package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.situational.DetectionResult;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * An agent's situational-personality state that is held in memory. The personality state itself
 * is written to the knowledge graph on every transition and is read back from it.
 *
 * @param lastResult         the last mode detection, the prior for the next one
 * @param lastAccess         when it was last written (idle eviction)
 * @param compositionVersion how many times the resting composition has changed; null when not counted yet
 */
public record SituationalSnapshot(@Nullable DetectionResult lastResult, @Nullable Instant lastAccess,
                                  @Nullable Long compositionVersion) {}
