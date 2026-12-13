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
        if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
            String cause = signal instanceof MoodSignal.DirectShift ds ? ds.cause()
                           : signal instanceof MoodSignal.InteractionAppraisal ia ? ia.cause() : null;
            var notes = new java.util.TreeMap<String, String>(Map.of("kind", signal.getClass().getSimpleName()));
            if (cause != null) {notes.put("cause", cause);}
            io.casehub.neocortex.cognition.core.SignalTracer.hop(tenantId, agentId, "mood.signal",
                    Map.of("p", signal.pleasureDelta(), "a", signal.arousalDelta(), "d", signal.dominanceDelta()), notes);
        }
    }

    /**
     * Records a signal that is applied from the next mood tick on, not the one that follows this call.
     * Coping's change to an emotion felt on this tick goes here: the felt response registers on its own tick
     * and coping changes what follows.
     *
     * <p><b>Provenance:</b> unsourced — that coping's change reaches mood exactly one tick after the felt
     * emotion. Searched 2026-12-13 (abstracts and bibliographic records fetched from OpenAlex, PubMed, Crossref
     * and Semantic Scholar; no browser, no full text; {@code docs/research/2026-12-13-decision-literature.md},
     * Q4). Found: coping goes with changes in emotion between the stages of an encounter (Folkman &amp; Lazarus
     * 1985, <i>JPSP</i> 48(1), 150–170; 1988, <i>JPSP</i> 54(3), 466–475; abstracts seen, direction only);
     * next-day effects of coping in two diary studies (Keefe et al. 1997; Weiss et al. 2019; abstracts seen), a
     * same-day association in one (Stone et al. 1995; abstract seen) and no effect of coping on mood change at
     * the hour scale in one (Marco et al. 1999; abstract seen). None establishes a delay relative to the felt
     * emotion, and none says a tick is a stage. The engineering reason the delay exists: the felt emotion
     * registers on mood before coping acts on it, so a coping episode cannot cancel on its own tick the response
     * it is coping with. Ordinary regulation is not deferred
     * ({@code EmotionRegulationTickParticipant.handleRegulationResult}).
     */
    public void recordForNextTick(MoodSignal signal, String agentId, String tenantId) {
        var state = states.computeIfAbsent(stateKey(agentId, tenantId),
                k -> new AgentMoodState(agentId, tenantId, baselineFor(agentId, tenantId), clock.instant()));
        state.deferredSignals.addLast(signal);
        state.lastActivityTimestamp = clock.instant();
        if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
            // Traced as mood.signal when a tick applies it (doTick); here only that it was deferred.
            io.casehub.neocortex.cognition.core.SignalTracer.hop(tenantId, agentId, "mood.deferred",
                    Map.of("p", signal.pleasureDelta(), "a", signal.arousalDelta(), "d", signal.dominanceDelta()),
                    Map.of("kind", signal.getClass().getSimpleName()));
        }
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
        traceBias(source, agentId, tenantId, pleasure, arousal, dominance);
    }

    private static void traceBias(String source, String agentId, String tenantId, double p, double a, double d) {
        io.casehub.neocortex.cognition.core.SignalTracer.hop(tenantId, agentId, "mood.bias",
                Map.of("p", p, "a", a, "d", d), Map.of("source", source));
    }

    /** Removes a standing bias; a no-op when the agent or source is unknown. */
    public void clearStandingBias(String source, String agentId, String tenantId) {
        var state = states.get(stateKey(agentId, tenantId));
        if (state != null) {state.standingBiases.remove(source);}
        traceBias(source, agentId, tenantId, 0.0, 0.0, 0.0);
    }


    private MoodTick doTick(AgentMoodState state) {
        var        now     = clock.instant();
        var        drained = new java.util.ArrayList<MoodSignal>();
        MoodSignal polled;
        while ((polled = state.pendingSignals.pollFirst()) != null) {
            drained.add(polled);
        }
        // Signals deferred before the previous tick apply now; those deferred since wait for the next one.
        // A carried signal was sized at the felt tick to what mood absorbed of the felt push (below); here it
        // is reduced by the decay since that tick, as the contribution it undoes has decayed by as much
        // (the A1 contract: a regulated shift is no larger than the regulated emotion's contribution).
        double retained = state.lastTickTimestamp == null ? 1.0
                : Math.exp(-Math.max(0L, Duration.between(state.lastTickTimestamp, now).toMillis())
                           / (double) Math.max(1L, config.decayTimeConstant().toMillis()));
        while ((polled = state.carriedSignals.pollFirst()) != null) {
            polled = scaled(polled, retained, retained, retained);
            drained.add(polled);
            if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
                io.casehub.neocortex.cognition.core.SignalTracer.hop(state.tenantId, state.agentId, "mood.signal",
                        Map.of("p", polled.pleasureDelta(), "a", polled.arousalDelta(), "d", polled.dominanceDelta()),
                        Map.of("kind", polled.getClass().getSimpleName(), "applied", "deferred"));
            }
        }
        if (drained.isEmpty() && state.lastTickTimestamp != null) {
            Duration sinceLast = Duration.between(state.lastTickTimestamp, now);
            if (sinceLast.toMillis() < config.decayTimeConstant().toMillis() / 10) {
                // Nothing was pushed on this tick, so nothing was damped: deferred signals carry unscaled.
                while ((polled = state.deferredSignals.pollFirst()) != null) {state.carriedSignals.addLast(polled);}
                return new MoodTick.NoChange("no signals, decay not significant");
            }
        }

        double p     = state.currentMood.pleasure();
        double a     = state.currentMood.arousal();
        double d     = state.currentMood.dominance();
        String cause = state.currentMood.cause();
        final double p0 = p, a0 = a, d0 = d;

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

        final double pDecayed = p, aDecayed = a, dDecayed = d;
        // Then the tick's signals. They are summed first and applied once, so that a regulation
        // shift undoing part of an appraisal is netted against that appraisal before the bound
        // applies (applied one by one, the push away was damped and the undo was not, and mood
        // drifted the wrong way under a run of regulated events).
        var eb = effectiveBaseline(state);
        double dp = 0.0, da = 0.0, dd = 0.0;
        for (var signal : drained) {
            dp += signal.pleasureDelta();
            da += signal.arousalDelta();
            dd += signal.dominanceDelta();
            if (signal instanceof MoodSignal.DirectShift ds) {
                cause = ds.cause();
            } else if (signal instanceof MoodSignal.InteractionAppraisal ia && ia.cause() != null) {
                cause = ia.cause();
            }
        }
        double maxDisp = config.maxDisplacement();
        p = push(p, dp, eb.pleasure(), lower(state.baseline.pleasure(), maxDisp), upper(state.baseline.pleasure(), maxDisp));
        a = push(a, da, eb.arousal(), lower(state.baseline.arousal(), maxDisp), upper(state.baseline.arousal(), maxDisp));
        d = push(d, dd, eb.dominance(), lower(state.baseline.dominance(), maxDisp), upper(state.baseline.dominance(), maxDisp));

        p = clampAxis(p, state.baseline.pleasure(), config.maxDisplacement());
        a = clampAxis(a, state.baseline.arousal(), config.maxDisplacement());
        d = clampAxis(d, state.baseline.dominance(), config.maxDisplacement());

        // Signals deferred during this tick (coping's change to the emotion felt now) are carried to the next
        // tick, sized to the share of this tick's push that mood kept on each axis: what the bound damped away
        // never reached mood, so undoing it would lift mood past where it would be without the emotion.
        double keptP = kept(p - pDecayed, dp), keptA = kept(a - aDecayed, da), keptD = kept(d - dDecayed, dd);
        while ((polled = state.deferredSignals.pollFirst()) != null) {
            state.carriedSignals.addLast(scaled(polled, keptP, keptA, keptD));
        }

        var shifted = new MoodState(state.agentId, state.tenantId,
                                    now, p, a, d, cause != null ? cause : "tick",
                                    null, Set.of(), Map.of());

        state.currentMood       = shifted;
        state.lastTickTimestamp = now;
        if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
            var v = new java.util.TreeMap<String, Double>();
            v.put("before.p", p0); v.put("before.a", a0); v.put("before.d", d0);
            v.put("decayed.p", pDecayed); v.put("decayed.a", aDecayed); v.put("decayed.d", dDecayed);
            v.put("delta.p", dp); v.put("delta.a", da); v.put("delta.d", dd);
            v.put("settling.p", eb.pleasure()); v.put("settling.a", eb.arousal()); v.put("settling.d", eb.dominance());
            v.put("after.p", p); v.put("after.a", a); v.put("after.d", d);
            v.put("signals", (double) drained.size());
            io.casehub.neocortex.cognition.core.SignalTracer.hop(state.tenantId, state.agentId, "mood.tick", v, Map.of());
        }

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
     * How far beyond the settling point an event can carry mood, relative to the step it takes
     * from rest. An event that moves a rested mood by {@code δ} has its own position at
     * {@code room·(1 − exp(−δ / (EVENT_REACH·room)))} from the settling point, {@code room} being
     * the distance to the edge of the axis in the push's direction: about {@code δ / EVENT_REACH}
     * for a mild event, approaching but never reaching the edge for a strong one. Design choice
     * (0.5: a steady stream of mild events settles near one and a half to two times the step of
     * one, well inside the PAD cube; the exponential is the same saturating shape as the other
     * bounded accumulators here).
     */
    static final double EVENT_REACH = 0.5;

    /**
     * Applies one tick's net delta on one axis.
     *
     * <p>A push away from the settling point moves mood toward the event's own position (see
     * {@link #EVENT_REACH}), closing the share of the distance that takes a rested mood exactly
     * {@code δ} (all of it, for an event so strong that its position is less than {@code δ}).
     * Mood never passes that position: a mild event repeated does not carry mood further than a
     * mild event can, and mood already beyond it (after a stronger event) is left where it is.
     * A steady stream therefore settles at a point set by the strength of its events and by the
     * decay between them, not at the edge of the cube. ALMA (Gebhard 2005) also moves mood
     * toward the centre of the active emotions; it additionally pushes mood further when mood is
     * already beyond that centre, which this rule deliberately does not do. A push toward the
     * settling point is applied in full, as before.
     *
     * <p>The limits are where the axis is clamped: the PAD cube and the baseline's maximum
     * displacement. The earlier form measured headroom to {@code baseline ± maxDisplacement},
     * which for a profile resting near an edge (an anxious resting arousal of 0.27) lay beyond
     * the cube, so mood reached the clamp and pinned at ±1; and it let each event add a share of
     * the remaining headroom with no position of its own, so a mild event every minute against a
     * 20-minute decay settled at 0.85 of the way to the edge.
     */
    /** The share of a summed push that mood kept, in [0, 1]; 1 when the tick pushed nothing (nothing damped). */
    static double kept(double moved, double pushed) {
        if (Math.abs(pushed) < 1e-12) {return 1.0;}
        return Math.max(0.0, Math.min(1.0, moved / pushed));
    }

    /** The signal with each axis scaled (a coping shift sized to the contribution it undoes). */
    static MoodSignal scaled(MoodSignal signal, double sp, double sa, double sd) {
        if (sp == 1.0 && sa == 1.0 && sd == 1.0) {return signal;}
        return switch (signal) {
            case MoodSignal.RegulatedShift r -> new MoodSignal.RegulatedShift(r.pleasureDelta() * sp,
                    r.arousalDelta() * sa, r.dominanceDelta() * sd, r.regulationStrategy(), r.targetEmotion());
            case MoodSignal.DirectShift ds -> new MoodSignal.DirectShift(ds.pleasureDelta() * sp,
                    ds.arousalDelta() * sa, ds.dominanceDelta() * sd, ds.cause());
            case MoodSignal.InteractionAppraisal ia -> new MoodSignal.InteractionAppraisal(ia.pleasureDelta() * sp,
                    ia.arousalDelta() * sa, ia.dominanceDelta() * sd, ia.cause());
        };
    }

    static double push(double current, double delta, double settling, double lower, double upper) {
        if (delta == 0.0 || !Double.isFinite(delta)) {return current;}
        double displacement = current - settling;
        boolean towardSettling = (delta > 0 && displacement < 0) || (delta < 0 && displacement > 0);
        if (towardSettling) {return current + delta;}
        double room = delta > 0 ? upper - settling : settling - lower;
        if (room < 1e-9) {return current;}
        double reach = room * (1.0 - Math.exp(-Math.abs(delta) / (EVENT_REACH * room)));
        if (reach < 1e-12) {return current;}
        double target = settling + Math.signum(delta) * reach;
        double remaining = (target - current) * Math.signum(delta);
        if (remaining <= 0.0) {return current;}
        double share = Math.min(1.0, Math.abs(delta) / reach);
        return current + Math.signum(delta) * share * remaining;
    }

    private static double lower(double baseline, double maxDisplacement) {
        return Math.max(-1.0, baseline - maxDisplacement);
    }

    private static double upper(double baseline, double maxDisplacement) {
        return Math.min(1.0, baseline + maxDisplacement);
    }

    /**
     * The point mood settles toward: the baseline moved by every standing bias. The biases share
     * the room on each side of the baseline instead of adding and being clamped: on each axis
     * the pulls in one direction combine as {@code span·(1 − Π(1 − b_i/span))}, {@code span}
     * being the distance from the baseline to the limit on that side. One bias is applied as it
     * is; several approach the limit together without reaching it, and opposite pulls offset.
     * The composition rule is a design choice.
     */
    private io.casehub.neocortex.memory.mood.MoodBaseline effectiveBaseline(AgentMoodState state) {
        var base = state.baseline;
        if (state.standingBiases.isEmpty()) {return base;}
        double maxDisp = config.maxDisplacement();
        double[] up = {1.0, 1.0, 1.0};
        double[] down = {1.0, 1.0, 1.0};
        double[] b0 = {base.pleasure(), base.arousal(), base.dominance()};
        for (double[] bias : state.standingBiases.values()) {
            for (int i = 0; i < 3; i++) {
                double v = bias[i];
                if (!Double.isFinite(v) || v == 0.0) {continue;}
                double span = v > 0 ? upper(b0[i], maxDisp) - b0[i] : b0[i] - lower(b0[i], maxDisp);
                if (span <= 1e-9) {continue;}
                double share = Math.min(1.0, Math.abs(v) / span);
                if (v > 0) {up[i] *= 1.0 - share;} else {down[i] *= 1.0 - share;}
            }
        }
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            double spanUp = upper(b0[i], maxDisp) - b0[i];
            double spanDown = b0[i] - lower(b0[i], maxDisp);
            out[i] = b0[i] + spanUp * (1.0 - up[i]) - spanDown * (1.0 - down[i]);
        }
        return new io.casehub.neocortex.memory.mood.MoodBaseline(
                Math.max(-1.0, Math.min(1.0, out[0])), Math.max(-1.0, Math.min(1.0, out[1])),
                Math.max(-1.0, Math.min(1.0, out[2])));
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
            var carried = new java.util.ArrayList<io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal>();
            for (var signal : state.carriedSignals) {carried.add(saved(signal));}
            var deferred = new java.util.ArrayList<io.casehub.neocortex.cognition.snapshot.MoodSnapshot.Signal>();
            for (var signal : state.deferredSignals) {deferred.add(saved(signal));}
            var biases = new java.util.TreeMap<String, java.util.List<Double>>();
            state.standingBiases.forEach((source, b) -> biases.put(source, java.util.List.of(b[0], b[1], b[2])));
            return new io.casehub.neocortex.cognition.snapshot.MoodSnapshot(
                    state.baseline, state.currentMood, state.lastTickTimestamp, state.lastActivityTimestamp,
                    pending, biases, lastTickCall, carried, deferred);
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
            for (var s : snapshot.carriedSignals()) {state.carriedSignals.addLast(signal(s));}
            for (var s : snapshot.deferredSignals()) {state.deferredSignals.addLast(signal(s));}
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
        /** Recorded for the next tick; moved to {@link #carriedSignals} by the next tick. */
        final ConcurrentLinkedDeque<MoodSignal> deferredSignals = new ConcurrentLinkedDeque<>();
        /** Applied by the next tick. */
        final ConcurrentLinkedDeque<MoodSignal> carriedSignals = new ConcurrentLinkedDeque<>();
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
