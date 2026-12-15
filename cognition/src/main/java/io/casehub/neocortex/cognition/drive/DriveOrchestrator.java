package io.casehub.neocortex.cognition.drive;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeModulation;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public class DriveOrchestrator {

    private final DriveSource curiosity;
    private final DriveSource competence;
    private final DriveSource affiliation;
    private final DriveSource autonomy;
    private final MoodOrchestrator moodOrchestrator;
    private final DriveComposer composer;
    private final DriveConfig config;
    private final Clock clock;
    private final @Nullable NarrativeOrchestrator narrativeOrchestrator;
    private volatile        io.casehub.neocortex.cognition.subthought.SubThoughtTickParticipant subThoughtParticipant;


    private final ConcurrentHashMap<String, DriveProfile> profiles = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<DriveEvaluation>> lastEvaluations = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<DriveAxis, Double>> pendingAppraisalModulations = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<DriveAxis, String>> pendingAppraisalDescriptions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastTickTimes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DriveProfile> preTickBaselines = new ConcurrentHashMap<>();


    public DriveOrchestrator(DriveSource curiosity, DriveSource competence,
                             DriveSource affiliation, DriveSource autonomy,
                             MoodOrchestrator moodOrchestrator, DriveComposer composer,
                             DriveConfig config) {
        this(curiosity, competence, affiliation, autonomy, moodOrchestrator,
                composer, config, Clock.systemUTC(), null);
    }

    public DriveOrchestrator(DriveSource curiosity, DriveSource competence,
                      DriveSource affiliation, DriveSource autonomy,
                      MoodOrchestrator moodOrchestrator, DriveComposer composer,
                      DriveConfig config, Clock clock) {
        this(curiosity, competence, affiliation, autonomy, moodOrchestrator,
                composer, config, clock, null);
    }

    public DriveOrchestrator(DriveSource curiosity, DriveSource competence,
                      DriveSource affiliation, DriveSource autonomy,
                      MoodOrchestrator moodOrchestrator, DriveComposer composer,
                      DriveConfig config, Clock clock,
                      @Nullable NarrativeOrchestrator narrativeOrchestrator) {
        this.curiosity = curiosity;
        this.competence = competence;
        this.affiliation = affiliation;
        this.autonomy = autonomy;
        this.moodOrchestrator = moodOrchestrator;
        this.composer = composer;
        this.config = config;
        this.clock = clock;
        this.narrativeOrchestrator = narrativeOrchestrator;
    }

    public DriveTick tick(String agentId, String tenantId, AgentDescriptor descriptor) {
        var key = agentId + ":" + tenantId;
        lastTickTimes.put(key, clock.instant());
        return withLock(key, () -> {
            var previous = profiles.get(key);
            if (previous != null) {
                preTickBaselines.put(key, previous);
            } else {
                preTickBaselines.remove(key);
            }
            return evaluateAndCompose(key, agentId, tenantId, descriptor, previous);
        });
    }

    public DriveTick recomposeWithModulations(String agentId, String tenantId, AgentDescriptor descriptor) {
        var key = agentId + ":" + tenantId;
        return withLock(key, () -> {
            var smoothingBaseline = preTickBaselines.getOrDefault(key, profiles.get(key));
            return evaluateAndCompose(key, agentId, tenantId, descriptor, smoothingBaseline);
        });
    }

    private DriveTick evaluateAndCompose(String key, String agentId, String tenantId,
                                         AgentDescriptor descriptor, @Nullable DriveProfile smoothingBaseline) {
        var raw = new EnumMap<DriveAxis, DriveIntensity>(DriveAxis.class);
        raw.put(DriveAxis.CURIOSITY, curiosity.evaluate(agentId, tenantId));
        raw.put(DriveAxis.COMPETENCE, competence.evaluate(agentId, tenantId));
        raw.put(DriveAxis.AFFILIATION, affiliation.evaluate(agentId, tenantId));
        raw.put(DriveAxis.AUTONOMY, autonomy.evaluate(agentId, tenantId));

        var mood        = moodOrchestrator.currentMood(agentId, tenantId).orElse(null);
        var disposition = descriptor.disposition();
        var now         = Instant.now(clock);

        var modulations = new java.util.ArrayList<ModulationLayer>();
        if (narrativeOrchestrator != null) {
            narrativeOrchestrator.currentNarrative(agentId, tenantId)
                                 .map(NarrativeModulation::compute)
                                 .ifPresent(m -> modulations.add(new ModulationLayer(m, config.narrativeModulationStrength(), "narrative")));
        }
        if (subThoughtParticipant != null) {
            var stResult = subThoughtParticipant.currentSubThoughts(agentId, tenantId);
            if (stResult != null && !stResult.isEmpty()) {
                modulations.add(new ModulationLayer(
                        io.casehub.neocortex.cognition.subthought.SubThoughtModulation.compute(stResult),
                        config.subThoughtModulationStrength(), "sub-thought"));
            }
        }
        var appraisalMod = pendingAppraisalModulations.remove(key);
        if (appraisalMod != null) {
            var appraisalDesc = pendingAppraisalDescriptions.remove(key);
            modulations.add(new ModulationLayer(appraisalMod, 1.0, "appraisal", appraisalDesc));
        }

        var result = composer.composeWithEvaluations(raw, disposition, mood, modulations, config,
                                                     agentId, tenantId, now);
        var newProfile = result.profile();
        lastEvaluations.put(key, result.evaluations());

        newProfile = applySmoothing(newProfile, smoothingBaseline, config.smoothingAlpha(), config.smoothingInterval());
        profiles.put(key, newProfile);

        if (smoothingBaseline == null) {
            return new DriveTick.Updated(newProfile, newProfile,
                                         List.of(DriveAxis.values()));
        }

        var changed = new ArrayList<DriveAxis>();
        for (var axis : DriveAxis.values()) {
            var prevI = smoothingBaseline.drives().get(axis);
            var newI  = newProfile.drives().get(axis);
            if (prevI == null || newI == null) {
                changed.add(axis);
            } else if (Math.abs(prevI.intensity() - newI.intensity()) > config.changeThreshold()) {
                changed.add(axis);
            }
        }

        if (changed.isEmpty()) {
            return new DriveTick.NoChange("all axes within threshold");
        }
        return new DriveTick.Updated(smoothingBaseline, newProfile, changed);
    }


    public void recordAppraisalModulation(String agentId, String tenantId, Map<DriveAxis, Double> modulation) {
        recordAppraisalModulation(agentId, tenantId, modulation, null);
    }

    public void recordAppraisalModulation(String agentId, String tenantId,
                                          Map<DriveAxis, Double> modulation,
                                          @Nullable Map<DriveAxis, String> descriptions) {
        var key = agentId + ":" + tenantId;
        lastTickTimes.put(key, clock.instant());
        pendingAppraisalModulations.merge(key, new EnumMap<>(modulation), (existing, incoming) -> {
            var merged = new EnumMap<DriveAxis, Double>(DriveAxis.class);
            merged.putAll(existing);
            incoming.forEach((axis, delta) -> merged.merge(axis, delta, Double::sum));
            return merged;
        });
        if (descriptions != null) {
            pendingAppraisalDescriptions.merge(key, new EnumMap<>(descriptions), (existing, incoming) -> {
                var merged = new EnumMap<DriveAxis, String>(DriveAxis.class);
                merged.putAll(existing);
                incoming.forEach((axis, desc) -> {
                    double incomingMod = modulation.getOrDefault(axis, 0.0);
                    double existingMod = pendingAppraisalModulations.getOrDefault(key, Map.of()).getOrDefault(axis, 0.0) - incomingMod;
                    if (Math.abs(incomingMod) >= Math.abs(existingMod)) {
                        merged.put(axis, desc);
                    }
                });
                return merged;
            });
        }
    }

    public void setSubThoughtParticipant(io.casehub.neocortex.cognition.subthought.SubThoughtTickParticipant participant) {
        this.subThoughtParticipant = participant;
    }


    /** The source the curiosity axis is evaluated from. */
    public DriveSource curiositySource() {
        return curiosity;
    }

    public Optional<DriveProfile> currentDrives(String agentId, String tenantId) {
        return Optional.ofNullable(profiles.get(agentId + ":" + tenantId));
    }

    public List<DriveEvaluation> lastDriveEvaluations(String agentId, String tenantId) {
        return lastEvaluations.getOrDefault(agentId + ":" + tenantId, List.of());
    }

    /**
     * A falling level keeps the share {@code (1 - alpha)^(elapsed / interval)} of its excess over the newly
     * composed value, elapsed being the time since {@code previous} was evaluated; a rising level is taken
     * whole (DriveConfig#smoothingAlpha; protocol section 29).
     */
    // PROVENANCE(drive.smoothing.inTime): first principles (the fall is counted in time, not in ticks)
    // PROVENANCE(drive.smoothing.alpha): unsourced
    // PROVENANCE(drive.smoothing.riseNotSmoothed): unsourced
    // PROVENANCE(drive.smoothing.interval): unsourced
    private static DriveProfile applySmoothing(DriveProfile current, @Nullable DriveProfile previous, double alpha,
                                               java.time.Duration interval) {
        if (previous == null || alpha >= 1.0) {return current;}
        long elapsedMillis = Math.max(0L,
                java.time.Duration.between(previous.evaluatedAt(), current.evaluatedAt()).toMillis());
        double retained = Math.pow(1.0 - alpha, (double) elapsedMillis / interval.toMillis());
        var     smoothed   = new EnumMap<DriveAxis, DriveIntensity>(DriveAxis.class);
        boolean anyChanged = false;
        for (var entry : current.drives().entrySet()) {
            var axis   = entry.getKey();
            var newDi  = entry.getValue();
            var prevDi = previous.drives().get(axis);
            if (prevDi == null || newDi.intensity() >= prevDi.intensity()) {
                smoothed.put(axis, newDi);
            } else {
                double blended = newDi.intensity() + (prevDi.intensity() - newDi.intensity()) * retained;
                smoothed.put(axis, new DriveIntensity(axis, Math.clamp(blended, 0.0, 1.0), newDi.trigger()));
                anyChanged = true;
            }
        }
        if (!anyChanged) {return current;}
        DriveAxis dominant = smoothed.entrySet().stream()
                .max(Map.Entry.comparingByValue((a, b) -> Double.compare(a.intensity(), b.intensity())))
                .map(Map.Entry::getKey).orElse(current.dominantDrive());
        double composite = smoothed.values().stream().mapToDouble(DriveIntensity::intensity).average().orElse(0.0);
        return new DriveProfile(current.agentId(), current.tenantId(), smoothed,
                                Math.clamp(composite, 0.0, 1.0), dominant, current.evaluatedAt());
    }


    /** The agent's drive state as plain values, or null when it has none. */
    public io.casehub.neocortex.cognition.snapshot.@Nullable DriveSnapshot snapshot(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        return withLock(key, () -> {
            var profile = profiles.get(key);
            var evaluations = lastEvaluations.get(key);
            var baseline = preTickBaselines.get(key);
            var modulations = pendingAppraisalModulations.get(key);
            var descriptions = pendingAppraisalDescriptions.get(key);
            var lastTick = lastTickTimes.get(key);
            if (profile == null && evaluations == null && baseline == null && modulations == null
                && descriptions == null && lastTick == null) {
                return null;
            }
            return new io.casehub.neocortex.cognition.snapshot.DriveSnapshot(
                    profile, evaluations != null ? evaluations : List.of(), baseline,
                    modulations, descriptions, lastTick);
        });
    }

    /** Replaces the agent's drive state with a saved one; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable DriveSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        withLock(key, () -> {
            profiles.remove(key);
            lastEvaluations.remove(key);
            preTickBaselines.remove(key);
            pendingAppraisalModulations.remove(key);
            pendingAppraisalDescriptions.remove(key);
            lastTickTimes.remove(key);
            if (snapshot == null) {return null;}
            if (snapshot.profile() != null) {profiles.put(key, snapshot.profile());}
            if (!snapshot.evaluations().isEmpty() || snapshot.profile() != null) {
                lastEvaluations.put(key, List.copyOf(snapshot.evaluations()));
            }
            if (snapshot.preTickBaseline() != null) {preTickBaselines.put(key, snapshot.preTickBaseline());}
            if (snapshot.pendingModulations() != null) {
                var m = new EnumMap<DriveAxis, Double>(DriveAxis.class);
                m.putAll(snapshot.pendingModulations());
                pendingAppraisalModulations.put(key, m);
            }
            if (snapshot.pendingDescriptions() != null) {
                var m = new EnumMap<DriveAxis, String>(DriveAxis.class);
                m.putAll(snapshot.pendingDescriptions());
                pendingAppraisalDescriptions.put(key, m);
            }
            if (snapshot.lastTick() != null) {lastTickTimes.put(key, snapshot.lastTick());}
            return null;
        });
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
                profiles.remove(key);
                lastEvaluations.remove(key);
                tickLocks.remove(key);
                pendingAppraisalModulations.remove(key);
                pendingAppraisalDescriptions.remove(key);
                preTickBaselines.remove(key);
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
