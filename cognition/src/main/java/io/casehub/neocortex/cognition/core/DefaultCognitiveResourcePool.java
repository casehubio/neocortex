package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.CognitiveResourcePoolConfig;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;

import java.util.concurrent.ConcurrentHashMap;

/**
 * The shared pool of effort. Effort spent accumulates; rest restores it.
 *
 * <p>Recovery is by the clock, not by the tick: {@code recoveryRate} units are restored per
 * minute that passes, whoever asks and however often. An agent that is left alone recovers,
 * and recovery does not depend on how fast the host ticks. One minute as the unit is a design
 * choice; with the default rate of 0.5 a fully spent pool of 10 is restored in twenty minutes.
 * {@link #recordRecovery} remains for an explicit rest on top of that.
 */
public class DefaultCognitiveResourcePool implements CognitiveResourcePool {

    private record Level(double amount, java.time.Instant at) {}

    private final EffectiveCognitiveDefaults defaultsRegistry;
    private final java.time.Clock clock;
    private final ConcurrentHashMap<String, Level> accumulators = new ConcurrentHashMap<>();

    public DefaultCognitiveResourcePool(EffectiveCognitiveDefaults defaultsRegistry) {
        this(defaultsRegistry, java.time.Clock.systemUTC());
    }

    public DefaultCognitiveResourcePool(EffectiveCognitiveDefaults defaultsRegistry, java.time.Clock clock) {
        this.defaultsRegistry = defaultsRegistry;
        this.clock = clock;
    }

    private CognitiveResourcePoolConfig config(String agentId, String tenantId) {
        var poolConfig = defaultsRegistry.forAgentOrDefaults(tenantId, agentId).cognitiveResourcePoolConfig();
        return poolConfig != null ? poolConfig : CognitiveResourcePoolConfig.defaults();
    }

    /** What is left of the spent effort now that time has passed since it was last set. */
    private double settled(Level level, String agentId, String tenantId, java.time.Instant now) {
        if (level == null) {return 0.0;}
        double minutes = java.time.Duration.between(level.at(), now).toMillis() / 60_000.0;
        if (minutes <= 0) {return level.amount();}
        return Math.max(0.0, level.amount() - config(agentId, tenantId).recoveryRate() * minutes);
    }

    @Override
    public void recordEffort(String agentId, String tenantId, double amount) {
        if (amount <= 0) return;
        var now = clock.instant();
        accumulators.compute(agentId + ":" + tenantId,
                             (k, level) -> new Level(settled(level, agentId, tenantId, now) + amount, now));
    }

    @Override
    public void recordRecovery(String agentId, String tenantId, double recoveryRate) {
        if (recoveryRate <= 0) return;
        var now = clock.instant();
        accumulators.computeIfPresent(agentId + ":" + tenantId, (k, level) -> {
            double left = settled(level, agentId, tenantId, now) - recoveryRate;
            return left <= 0.0 ? null : new Level(left, now);
        });
    }

    @Override
    public double currentDepletion(String agentId, String tenantId) {
        double accumulator = settled(accumulators.get(agentId + ":" + tenantId), agentId, tenantId, clock.instant());
        if (accumulator <= 0.0) return 0.0;
        int maxEffort = config(agentId, tenantId).maxEffort();
        return Math.min(1.0, Math.log(1 + accumulator) / Math.log(1 + maxEffort));
    }

    @Override
    public @org.jspecify.annotations.Nullable ResourcePoolSnapshot snapshot(String agentId, String tenantId) {
        var level = accumulators.get(agentId + ":" + tenantId);
        return level == null ? null : new ResourcePoolSnapshot(level.amount(), level.at());
    }

    @Override
    public void restore(String agentId, String tenantId, @org.jspecify.annotations.Nullable ResourcePoolSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        if (snapshot == null) {
            accumulators.remove(key);
        } else {
            accumulators.put(key, new Level(snapshot.amount(), snapshot.at()));
        }
    }
}
