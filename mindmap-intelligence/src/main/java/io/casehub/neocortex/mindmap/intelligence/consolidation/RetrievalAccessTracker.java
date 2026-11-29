package io.casehub.neocortex.mindmap.intelligence.consolidation;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@ApplicationScoped
public class RetrievalAccessTracker
        implements io.casehub.neocortex.cognitive.world.Snapshottable<RetrievalAccessTracker.Saved> {

    /**
     * The accesses recorded since the last flush. Node ids are store-wide, so the tracker is not
     * partitioned by tenant: {@code tenantId} names the world the snapshot was taken for and the
     * snapshot holds every pending access.
     */
    public record Saved(String tenantId, java.util.Map<String, Long> counts, java.util.Map<String, Instant> lastAccess) {
        public Saved {
            counts = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(counts));
            lastAccess = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(lastAccess));
        }
    }

    @Override
    public Class<Saved> snapshotType() {return Saved.class;}

    @Override
    public Saved snapshot(String tenantId) {
        State s = state;
        var counts = new java.util.TreeMap<String, Long>();
        s.counts.forEach((k, v) -> counts.put(k, v.get()));
        return new Saved(tenantId, counts, new java.util.TreeMap<>(s.lastAccess));
    }

    /** Replaces every pending access with the snapshot's. */
    @Override
    public void restore(Saved saved) {
        var fresh = new State();
        saved.counts().forEach((k, v) -> fresh.counts.put(k, new AtomicLong(v)));
        fresh.lastAccess.putAll(saved.lastAccess());
        state = fresh;
    }


    private record State(ConcurrentHashMap<String, AtomicLong> counts,
                         ConcurrentHashMap<String, Instant> lastAccess) {
        State() {this(new ConcurrentHashMap<>(), new ConcurrentHashMap<>());}
    }

    private volatile State state = new State();
    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    public RetrievalAccessTracker() {
    }

    /** Stamps access times from {@code clock} instead of the system clock. */
    public RetrievalAccessTracker(java.time.Clock clock) {
        setClock(clock);
    }

    /** Clock used for every time-dependent decision; replace it to replay deterministically. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public void recordAccess(String nodeId) {
        State s = state;
        s.counts.computeIfAbsent(nodeId, k -> new AtomicLong()).incrementAndGet();
        s.lastAccess.put(nodeId, clock.instant());
    }

    public AccessSnapshot swapAndReset() {
        State old = state;
        state = new State();

        var snapshot = new HashMap<String, Long>();
        old.counts.forEach((nodeId, counter) -> snapshot.put(nodeId, counter.get()));

        return new AccessSnapshot(snapshot, Map.copyOf(old.lastAccess));
    }
}
