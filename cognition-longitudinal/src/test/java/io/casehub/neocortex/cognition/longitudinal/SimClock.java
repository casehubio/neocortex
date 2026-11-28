package io.casehub.neocortex.cognition.longitudinal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock the harness advances by hand. Only code that accepts a {@link Clock} sees it. */
public final class SimClock extends Clock {

    private volatile Instant now;

    public SimClock(Instant start) {
        this.now = start;
    }

    public void advance(Duration step) {
        now = now.plus(step);
    }

    @Override public ZoneId getZone() {return ZoneOffset.UTC;}

    @Override public Clock withZone(ZoneId zone) {return this;}

    @Override public Instant instant() {return now;}
}
