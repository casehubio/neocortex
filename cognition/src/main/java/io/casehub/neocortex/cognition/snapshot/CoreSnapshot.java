package io.casehub.neocortex.cognition.snapshot;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * What the composition root itself holds for an agent.
 *
 * @param lastMoodDelta        the last mood delta from an exchange, [pleasure, arousal, dominance],
 *                             the fallback when a later appraisal fails; null when none
 * @param seededMoodDelta      a fallback seeded by the host for the agent id in any tenant; null when none
 * @param observedTomSubjects  people whose state the agent has read from direct observation, so the
 *                             tick does not overwrite that reading with an inference
 * @param lastPersistedMood    the mood last handed to the mood persister, [pleasure, arousal, dominance], so
 *                             history resumes recording only once mood has moved from it; null when none
 */
public record CoreSnapshot(@Nullable List<Double> lastMoodDelta, @Nullable List<Double> seededMoodDelta,
                           Set<String> observedTomSubjects, @Nullable List<Double> lastPersistedMood) {

    /** As the canonical constructor, with no mood recorded yet. */
    public CoreSnapshot(@Nullable List<Double> lastMoodDelta, @Nullable List<Double> seededMoodDelta,
                        Set<String> observedTomSubjects) {
        this(lastMoodDelta, seededMoodDelta, observedTomSubjects, null);
    }

    public CoreSnapshot {
        lastMoodDelta = lastMoodDelta != null ? List.copyOf(lastMoodDelta) : null;
        seededMoodDelta = seededMoodDelta != null ? List.copyOf(seededMoodDelta) : null;
        observedTomSubjects = Set.copyOf(observedTomSubjects);
        lastPersistedMood = lastPersistedMood != null ? List.copyOf(lastPersistedMood) : null;
    }
}
