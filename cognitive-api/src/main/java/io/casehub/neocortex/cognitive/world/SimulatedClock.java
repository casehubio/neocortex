package io.casehub.neocortex.cognitive.world;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * A clock that moves only when the host moves it. Give the same instance to every component of a
 * simulated world (the pipeline builder's {@code clock(...)}, the stores, the consolidation
 * phases) and a run depends only on its script. A world save point records the instant; restoring
 * the save point sets a {@code SimulatedClock} back to it.
 */
public class SimulatedClock extends Clock {

    private volatile Instant now;

    public SimulatedClock(Instant start) {
        this.now = Objects.requireNonNull(start, "start");
    }

    /** Moves the clock forward by {@code step} (which must not be negative). */
    public void advance(Duration step) {
        if (step.isNegative()) {
            throw new IllegalArgumentException("a simulated clock does not run backwards: " + step);
        }
        now = now.plus(step);
    }

    /** Sets the clock to {@code instant}; used when a world is restored. */
    public void set(Instant instant) {
        now = Objects.requireNonNull(instant, "instant");
    }

    @Override public ZoneId getZone() {return ZoneOffset.UTC;}

    @Override public Clock withZone(ZoneId zone) {return this;}

    @Override public Instant instant() {return now;}

    @Override public String toString() {return "SimulatedClock[" + now + "]";}
}
