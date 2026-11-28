package io.casehub.neocortex.cognition.mood;

import java.time.Clock;

/** Gives tests outside this package a mood orchestrator on a controlled clock. */
public final class MoodTestClocks {
    private MoodTestClocks() {}

    public static MoodOrchestrator create(MoodConfig config, Clock clock) {
        return new MoodOrchestrator(config, clock);
    }
}
