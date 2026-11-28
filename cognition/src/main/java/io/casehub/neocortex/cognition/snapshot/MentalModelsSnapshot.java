package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.mentalmodel.AttributedState;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelSnapshot;
import io.casehub.neocortex.cognition.mentalmodel.TheoryOfMindPosterior;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * What an agent holds about the minds of others, as plain values.
 *
 * @param subjects what it believes each other person believes, desires and intends, by subject id
 * @param readings its readings of how each other person is feeling, by subject id, with when each
 *                 was made (the reading relaxes toward not knowing on read)
 */
public record MentalModelsSnapshot(Map<String, Subject> subjects, Map<String, Reading> readings) {
    public MentalModelsSnapshot {
        subjects = Map.copyOf(subjects);
        readings = Map.copyOf(readings);
    }

    /** The model of one other person. Lists keep the order entries were first recorded in. */
    public record Subject(List<AttributedState> beliefs, List<AttributedState> desires,
                          List<AttributedState> intentions, int pendingSignals, List<String> signalBuffer,
                          @Nullable Instant lastSignal, @Nullable Instant lastInference,
                          @Nullable Instant lastActivity, @Nullable MentalModelSnapshot currentSnapshot) {
        public Subject {
            beliefs = List.copyOf(beliefs);
            desires = List.copyOf(desires);
            intentions = List.copyOf(intentions);
            signalBuffer = List.copyOf(signalBuffer);
        }
    }

    /** A reading of another's emotional state and when it was made. */
    public record Reading(TheoryOfMindPosterior posterior, @Nullable Instant at) {}
}
