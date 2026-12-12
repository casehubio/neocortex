package io.casehub.neocortex.cognition.narrative;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public class NarrativeOrchestrator {

    private final NarrativeMemory store;
    private final ConcurrentHashMap<String, NarrativeState> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, java.time.Instant> lastTickTimes = new ConcurrentHashMap<>();

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    public NarrativeOrchestrator(NarrativeMemory store) {
        this.store = store;
    }

    /** As {@link #NarrativeOrchestrator(NarrativeMemory)}, with idle eviction measured on {@code clock}. */
    public NarrativeOrchestrator(NarrativeMemory store, java.time.Clock clock) {
        this.store = store;
        setClock(clock);
    }

    /** Replaces the clock idle eviction is measured on. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public NarrativeTick tick(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        lastTickTimes.put(key, clock.instant());
        return withLock(key, () -> {
            var loaded = store.load(agentId, tenantId);
            var previous = cache.get(key);

            if (loaded == null) {
                return new NarrativeTick.NoChange("no narrative in store");
            }

            cache.put(key, loaded);

            if (previous == null) {
                return new NarrativeTick.Updated(null, loaded,
                        loaded.episodes().stream().map(IndividualEpisode::id).toList(),
                        loaded.themes().stream().map(DerivedTheme::label).toList());
            }

            if (loaded.synthesisedAt().equals(previous.synthesisedAt())) {
                return new NarrativeTick.NoChange("no new synthesis");
            }

            var newEpisodeIds = loaded.episodes().stream()
                    .map(IndividualEpisode::id)
                    .filter(id -> previous.episodes().stream()
                            .noneMatch(e -> e.id().equals(id)))
                    .toList();
            var newThemeLabels = loaded.themes().stream()
                    .map(DerivedTheme::label)
                    .filter(label -> previous.themes().stream()
                            .noneMatch(t -> t.label().equalsIgnoreCase(label)))
                    .toList();

            return new NarrativeTick.Updated(previous, loaded,
                    newEpisodeIds, newThemeLabels);
        });
    }

    public Optional<NarrativeState> currentNarrative(String agentId, String tenantId) {
        return Optional.ofNullable(cache.get(agentId + ":" + tenantId));
    }

    /**
     * Drops the narrative cached for the agent and when it last ticked. The cache is reloaded
     * from the narrative memory on the agent's next tick.
     */
    public void forget(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        cache.remove(key);
        lastTickTimes.remove(key);
    }

    /**
     * The agent is active: its core ticked, or one of this orchestrator's writers was called. Idle eviction
     * is measured from the last activity, not only from the last call to {@code tick}: state written through
     * another entry point, or held for an agent whose core keeps ticking while this orchestrator's own tick is
     * not called (it is gated, or host-called), is not evicted because another agent's ticks triggered an
     * eviction pass (A15, the same defect class as the appraisal and interaction-ledger eviction).
     */
    public void noteActivity(String agentId, String tenantId) {
        lastTickTimes.put(agentId + ":" + tenantId, clock.instant());
    }

    public void evictIdle(java.time.Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastTickTimes.entrySet().removeIf(e -> {
            if (e.getValue().isBefore(cutoff)) {
                var key = e.getKey();
                cache.remove(key);
                tickLocks.remove(key);
                return true;
            }
            return false;
        });
    }

    private <T> T withLock(String key, Supplier<T> action) {
        var lock = tickLocks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
