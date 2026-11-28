package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.memory.mood.MoodDecay;
import io.casehub.neocortex.memory.mood.MoodState;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@ApplicationScoped
public class MoodOrchestrator {

    private final MoodConfig config;
    private final Clock clock;

    private final ConcurrentHashMap<String, AgentMoodState> states = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastTickTimes = new ConcurrentHashMap<>();
    private volatile java.util.function.BiFunction<String, String, MoodBaseline> baselineSupplier;

    public MoodOrchestrator(MoodConfig config) {
        this(config, Clock.systemUTC());
    }

    /** As {@link #MoodOrchestrator(MoodConfig)}, with decay, idle eviction and mood timestamps on {@code clock}. */
    @Inject
    public MoodOrchestrator(MoodConfig config, Clock clock) {
        this.config = config;
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public void setBaselineSupplier(java.util.function.BiFunction<String, String, MoodBaseline> supplier) {
        this.baselineSupplier = supplier;
    }

    private MoodBaseline baselineFor(String agentId, String tenantId) {
        var supplier = this.baselineSupplier;
        if (supplier != null) {
            var perAgent = supplier.apply(agentId, tenantId);
            if (perAgent != null) return perAgent;
        }
        return config.baseline();
    }

    public void record(MoodSignal signal, String agentId, String tenantId) {
        var state = states.computeIfAbsent(stateKey(agentId, tenantId),
                k -> new AgentMoodState(agentId, tenantId, baselineFor(agentId, tenantId), clock.instant()));
        state.pendingSignals.addLast(signal);
        state.lastActivityTimestamp = clock.instant();
    }

    public MoodTick tick(String agentId, String tenantId) {
        var key = stateKey(agentId, tenantId);
        lastTickTimes.put(key, clock.instant());
        var state = states.get(key);
        if (state == null) {
            return new MoodTick.NoChange("no mood state");
        }

        return withLock(key, () -> doTick(state));
    }

    public Optional<MoodState> currentMood(String agentId, String tenantId) {
        var state = states.get(stateKey(agentId, tenantId));
        if (state == null) return Optional.empty();
        return Optional.of(state.currentMood);
    }

    public void setGoalBias(String agentId, String tenantId, MoodState bias) {
        setStandingBias("goal-emotions", agentId, tenantId,
                        bias != null ? bias.pleasure() : 0.0,
                        bias != null ? bias.arousal() : 0.0,
                        bias != null ? bias.dominance() : 0.0);
    }

    /**
     * Sets a standing pull on mood from a condition that persists (unresolved goals, unresolved
     * dissonance). A standing bias moves the point mood settles toward for as long as the
     * condition lasts; it is replaced, not added, each time the source reports, so reporting
     * the same condition every tick cannot accumulate. An all-zero bias removes the source.
     */
    public void setStandingBias(String source, String agentId, String tenantId,
                                double pleasure, double arousal, double dominance) {
        var state = states.computeIfAbsent(stateKey(agentId, tenantId),
                                           k -> new AgentMoodState(agentId, tenantId, baselineFor(agentId, tenantId), clock.instant()));
        if (pleasure == 0.0 && arousal == 0.0 && dominance == 0.0) {
            state.standingBiases.remove(source);
        } else {
            state.standingBiases.put(source, new double[]{pleasure, arousal, dominance});
        }
    }

    /** Removes a standing bias; a no-op when the agent or source is unknown. */
    public void clearStandingBias(String source, String agentId, String tenantId) {
        var state = states.get(stateKey(agentId, tenantId));
        if (state != null) {state.standingBiases.remove(source);}
    }


    private MoodTick doTick(AgentMoodState state) {
        var        now     = clock.instant();
        var        drained = new java.util.ArrayList<MoodSignal>();
        MoodSignal polled;
        while ((polled = state.pendingSignals.pollFirst()) != null) {
            drained.add(polled);
        }

        if (drained.isEmpty() && state.lastTickTimestamp != null) {
            Duration sinceLast = Duration.between(state.lastTickTimestamp, now);
            if (sinceLast.toMillis() < config.decayTimeConstant().toMillis() / 10) {
                return new MoodTick.NoChange("no signals, decay not significant");
            }
        }

        double p     = state.currentMood.pleasure();
        double a     = state.currentMood.arousal();
        double d     = state.currentMood.dominance();
        String cause = state.currentMood.cause();

        // Decay first: bring stale mood toward effective baseline before applying fresh signals
        boolean decayed = false;
        if (state.lastTickTimestamp != null) {
            Duration elapsed = Duration.between(state.lastTickTimestamp, now);
            var preMood = new MoodState(state.agentId, state.tenantId,
                                        now, p, a, d, cause != null ? cause : "tick",
                                        null, Set.of(), Map.of());
            var effectiveBaseline = effectiveBaseline(state);
            var decayedMood = MoodDecay.decay(preMood, state.baseline,
                                              effectiveBaseline, elapsed, config.decayTimeConstant());
            if (decayedMood.pleasure() != p
                || decayedMood.arousal() != a
                || decayedMood.dominance() != d) {
                p       = decayedMood.pleasure();
                a       = decayedMood.arousal();
                d       = decayedMood.dominance();
                decayed = true;
            }
        }

        // Then apply fresh signals with direction-aware asymptotic dampening
        var eb = effectiveBaseline(state);
        double maxDisp = config.maxDisplacement();
        for (var signal : drained) {
            p = dampenedAdd(p, signal.pleasureDelta(), eb.pleasure(), maxDisp, state.baseline.pleasure());
            a = dampenedAdd(a, signal.arousalDelta(), eb.arousal(), maxDisp, state.baseline.arousal());
            d = dampenedAdd(d, signal.dominanceDelta(), eb.dominance(), maxDisp, state.baseline.dominance());
            if (signal instanceof MoodSignal.DirectShift ds) {
                cause = ds.cause();
            } else if (signal instanceof MoodSignal.InteractionAppraisal ia && ia.cause() != null) {
                cause = ia.cause();
            }
        }

        p = clampAxis(p, state.baseline.pleasure(), config.maxDisplacement());
        a = clampAxis(a, state.baseline.arousal(), config.maxDisplacement());
        d = clampAxis(d, state.baseline.dominance(), config.maxDisplacement());

        var shifted = new MoodState(state.agentId, state.tenantId,
                                    now, p, a, d, cause != null ? cause : "tick",
                                    null, Set.of(), Map.of());

        state.currentMood       = shifted;
        state.lastTickTimestamp = now;

        if (drained.isEmpty() && !decayed) {
            return new MoodTick.NoChange("no signals, no decay");
        }
        return new MoodTick.Updated(shifted, drained.size(), decayed);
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

    private static double clampAxis(double value, double baseline, double maxDisplacement) {
        double lower = Math.max(-1.0, baseline - maxDisplacement);
        double upper = Math.min(1.0, baseline + maxDisplacement);
        return Math.max(lower, Math.min(upper, value));
    }

    /**
     * Adds a signal with asymptotic dampening: a push away from the settling point is scaled by
     * the share of headroom left before the limit in that direction. The limit is where the axis
     * is clamped (the PAD cube, and the baseline's maximum displacement). When a standing bias
     * has moved the settling point, the headroom is measured to that same limit, not to a point
     * {@code maxDisplacement} beyond the shifted settling point, which can lie outside the cube;
     * otherwise repeated pushes reach the clamp and mood pins at the boundary.
     */
    private static double dampenedAdd(double current, double delta,
                                      double effectiveBaseline, double maxDisplacement, double baseline) {
        double  displacement = current - effectiveBaseline;
        boolean pushingAway  = (delta > 0 && displacement >= 0) || (delta < 0 && displacement <= 0);
        if (!pushingAway) {return current + delta;}
        if (effectiveBaseline == baseline) {
            // No standing bias: headroom relative to the settling point, as always.
            double headroom = Math.max(0.0, (maxDisplacement - Math.abs(displacement)) / maxDisplacement);
            return current + delta * headroom;
        }
        double limit = delta > 0 ? Math.min(1.0, baseline + maxDisplacement)
                                 : Math.max(-1.0, baseline - maxDisplacement);
        double span = Math.abs(limit - effectiveBaseline);
        if (span < 1e-9) {return current;}
        double headroom = Math.max(0.0, Math.abs(limit - current) / span);
        return current + delta * Math.min(1.0, headroom);
    }


    private io.casehub.neocortex.memory.mood.MoodBaseline effectiveBaseline(AgentMoodState state) {
        var base = state.baseline;
        if (state.standingBiases.isEmpty()) {return base;}
        double p = base.pleasure(), a = base.arousal(), d = base.dominance();
        for (double[] bias : state.standingBiases.values()) {
            p += bias[0];
            a += bias[1];
            d += bias[2];
        }
        // The settling point must stay inside the PAD cube however many sources pull on it.
        return new io.casehub.neocortex.memory.mood.MoodBaseline(
                Math.max(-1.0, Math.min(1.0, p)), Math.max(-1.0, Math.min(1.0, a)), Math.max(-1.0, Math.min(1.0, d)));
    }


    public void evictIdle(Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastTickTimes.entrySet().removeIf(e -> {
            if (e.getValue().isBefore(cutoff)) {
                var key = e.getKey();
                states.remove(key);
                tickLocks.remove(key);
                return true;
            }
            return false;
        });
    }

    /**
     * The agent's mood as plain values, or null when it has none. Mood is saved as of its last
     * tick, with that tick's instant; decay since then is applied on the next tick.
     */
    public io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable MoodSnapshot snapshot(
            String agentId, String tenantId) {
        var key = stateKey(agentId, tenantId);
        var state = states.get(key);
        var lastTickCall = lastTickTimes.get(key);
        if (state == null) {
            return lastTickCall == null ? null
                    : new io.casehub.neocortex.cognition.snapshot.MoodSnapshot(null, null, null, null,
                            java.util.List.of(), Map.of(), lastTickCall);
        }
        return withLock(key, () -> {
            var pending = new java.util.ArrayList<io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal>();
            for (var signal : state.pendingSignals) {pending.add(saved(signal));}
            var biases = new java.util.TreeMap<String, java.util.List<Double>>();
            state.standingBiases.forEach((source, b) -> biases.put(source, java.util.List.of(b[0], b[1], b[2])));
            return new io.casehub.neocortex.cognition.snapshot.MoodSnapshot(
                    state.baseline, state.currentMood, state.lastTickTimestamp, state.lastActivityTimestamp,
                    pending, biases, lastTickCall);
        });
    }

    /** Replaces the agent's mood with a saved one; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable MoodSnapshot snapshot) {
        var key = stateKey(agentId, tenantId);
        withLock(key, () -> {
            states.remove(key);
            lastTickTimes.remove(key);
            if (snapshot == null) {return null;}
            if (snapshot.lastTickCall() != null) {lastTickTimes.put(key, snapshot.lastTickCall());}
            if (snapshot.baseline() == null || snapshot.currentMood() == null) {return null;}
            var state = new AgentMoodState(agentId, tenantId, snapshot.baseline(), snapshot.currentMood().timestamp());
            state.currentMood = snapshot.currentMood();
            state.lastTickTimestamp = snapshot.lastTick();
            state.lastActivityTimestamp = snapshot.lastActivity();
            for (var s : snapshot.pendingSignals()) {state.pendingSignals.addLast(signal(s));}
            snapshot.standingBiases().forEach((source, b) ->
                    state.standingBiases.put(source, new double[]{b.get(0), b.get(1), b.get(2)}));
            states.put(key, state);
            return null;
        });
    }

    private static io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal saved(MoodSignal signal) {
        return switch (signal) {
            case MoodSignal.InteractionAppraisal ia -> new io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal(
                    "INTERACTION_APPRAISAL", ia.pleasureDelta(), ia.arousalDelta(), ia.dominanceDelta(), ia.cause(), null, null);
            case MoodSignal.DirectShift ds -> new io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal(
                    "DIRECT_SHIFT", ds.pleasureDelta(), ds.arousalDelta(), ds.dominanceDelta(), ds.cause(), null, null);
            case MoodSignal.RegulatedShift rs -> new io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal(
                    "REGULATED_SHIFT", rs.pleasureDelta(), rs.arousalDelta(), rs.dominanceDelta(), null,
                    rs.regulationStrategy(), rs.targetEmotion());
        };
    }

    private static MoodSignal signal(io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal s) {
        return switch (s.kind()) {
            case "INTERACTION_APPRAISAL" -> new MoodSignal.InteractionAppraisal(
                    s.pleasureDelta(), s.arousalDelta(), s.dominanceDelta(), s.cause());
            case "DIRECT_SHIFT" -> new MoodSignal.DirectShift(
                    s.pleasureDelta(), s.arousalDelta(), s.dominanceDelta(), s.cause());
            case "REGULATED_SHIFT" -> new MoodSignal.RegulatedShift(
                    s.pleasureDelta(), s.arousalDelta(), s.dominanceDelta(), s.regulationStrategy(), s.targetEmotion());
            default -> throw new IllegalArgumentException("unknown saved mood signal kind: " + s.kind());
        };
    }

    private static String stateKey(String agentId, String tenantId) {
        return agentId + ":" + tenantId;
    }

    static final class AgentMoodState {
        final String agentId;
        final String tenantId;
        final MoodBaseline baseline;
        final ConcurrentLinkedDeque<MoodSignal> pendingSignals = new ConcurrentLinkedDeque<>();
        MoodState currentMood;
        Instant lastTickTimestamp;
        Instant lastActivityTimestamp;
        final java.util.Map<String, double[]> standingBiases = new java.util.concurrent.ConcurrentHashMap<>();


        AgentMoodState(String agentId, String tenantId, MoodBaseline baseline, Instant createdAt) {
            this.agentId = agentId;
            this.tenantId = tenantId;
            this.baseline = baseline;
            this.currentMood = new MoodState(agentId, tenantId,
                                             createdAt, baseline.pleasure(), baseline.arousal(), baseline.dominance(),
                                             "initial", null, Set.of(), Map.of());
        }
    }
}
