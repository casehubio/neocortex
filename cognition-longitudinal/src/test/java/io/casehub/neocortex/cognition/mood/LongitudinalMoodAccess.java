package io.casehub.neocortex.cognition.mood;

import java.time.Clock;

/**
 * Reaches the package-private constructor that takes a clock. The {@code @Inject} constructor
 * hard-codes {@code Clock.systemUTC()}, so a production mood orchestrator cannot be driven by a
 * simulated clock; this access exists only so the long-run harness can.
 */
public final class LongitudinalMoodAccess {

    private LongitudinalMoodAccess() {}

    public static MoodOrchestrator create(MoodConfig config, Clock clock) {
        return new MoodOrchestrator(config, clock);
    }
}
