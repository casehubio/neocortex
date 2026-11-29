package io.casehub.neocortex.mindmap.runtime;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@ApplicationScoped
public class IdleTracker
        implements io.casehub.neocortex.cognitive.world.Snapshottable<IdleTracker.Saved> {

    /** The time of the last write. The tracker is store-wide; {@code tenantId} names the world. */
    public record Saved(String tenantId, Instant lastWrite) {}

    @Override
    public Class<Saved> snapshotType() {return Saved.class;}

    @Override
    public Saved snapshot(String tenantId) {return new Saved(tenantId, lastWrite);}

    @Override
    public void restore(Saved saved) {lastWrite = Objects.requireNonNull(saved.lastWrite(), "lastWrite");}


    private volatile Instant lastWrite = Instant.EPOCH;
    private volatile Clock clock;

    /** On the system clock. */
    public IdleTracker() {
        this(Clock.systemUTC());
    }

    /** Write times and the idle check read {@code clock}. */
    public IdleTracker(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** The application's {@link Clock} bean when there is one, otherwise the system clock. */
    @Inject
    public IdleTracker(Instance<Clock> clocks) {
        this(clocks != null && clocks.isResolvable() ? clocks.get() : Clock.systemUTC());
    }

    /** Replaces the clock write times and the idle check read. */
    public void setClock(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Clock clock() {
        return clock;
    }

    public void recordWrite() {
        lastWrite = clock.instant();
    }

    void recordWriteAt(Instant instant) {
        lastWrite = instant;
    }

    public boolean isIdle(Duration threshold) {
        return Duration.between(lastWrite, clock.instant()).compareTo(threshold) > 0;
    }
}
