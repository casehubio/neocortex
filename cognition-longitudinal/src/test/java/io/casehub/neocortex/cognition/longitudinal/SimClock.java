package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognitive.world.SimulatedClock;

import java.time.Instant;

/**
 * A clock the harness advances by hand (a {@link SimulatedClock}, so a world save point sets it back
 * on restore). Only code that accepts a {@link java.time.Clock} sees it.
 */
public final class SimClock extends SimulatedClock {

    public SimClock(Instant start) {
        super(start);
    }
}
