package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveEvaluation;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * An agent's drives as plain values.
 *
 * @param profile              the drive profile as of the last drive tick (smoothed)
 * @param evaluations          the per-axis breakdown of the last composition
 * @param preTickBaseline      the profile from before the last tick, the smoothing baseline for a recomposition
 * @param pendingModulations   appraisal modulations recorded and not yet composed
 * @param pendingDescriptions  descriptions of those modulations
 * @param lastTick             when drives last ticked (idle eviction)
 */
public record DriveSnapshot(@Nullable DriveProfile profile, List<DriveEvaluation> evaluations,
                            @Nullable DriveProfile preTickBaseline,
                            @Nullable Map<DriveAxis, Double> pendingModulations,
                            @Nullable Map<DriveAxis, String> pendingDescriptions,
                            @Nullable Instant lastTick) {
    public DriveSnapshot {
        evaluations = List.copyOf(evaluations);
        pendingModulations = pendingModulations != null ? Map.copyOf(pendingModulations) : null;
        pendingDescriptions = pendingDescriptions != null ? Map.copyOf(pendingDescriptions) : null;
    }
}
