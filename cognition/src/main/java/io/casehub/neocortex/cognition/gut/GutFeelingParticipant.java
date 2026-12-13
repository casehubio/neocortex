package io.casehub.neocortex.cognition.gut;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.experience.ExperienceQuery;
import io.casehub.neocortex.memory.mood.MoodState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class GutFeelingParticipant implements CognitionTickParticipant {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private final io.casehub.neocortex.cognitive.index.@Nullable CognitiveMemoryRetriever memoryRetriever;
    private final @Nullable CaseMemoryStore memoryStore;
    private final @Nullable MoodOrchestrator moodOrchestrator;
    private final @Nullable CognitionConfig config;
    private final ConcurrentHashMap<String, GutFeeling> results = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, java.time.Instant> lastTickTimes = new ConcurrentHashMap<>();

    public GutFeelingParticipant(
            io.casehub.neocortex.cognitive.index.@Nullable CognitiveMemoryRetriever memoryRetriever,
            @Nullable CaseMemoryStore memoryStore,
            @Nullable MoodOrchestrator moodOrchestrator,
            @Nullable CognitionConfig config) {
        this.memoryRetriever = memoryRetriever;
        this.memoryStore = memoryStore;
        this.moodOrchestrator = moodOrchestrator;
        this.config = config;
    }

    public GutFeelingParticipant(
            @Nullable CaseMemoryStore memoryStore,
            @Nullable MoodOrchestrator moodOrchestrator,
            CognitionConfig config) {
        this(null, memoryStore, moodOrchestrator, config);
    }

    public GutFeelingParticipant(
            @Nullable CaseMemoryStore memoryStore,
            @Nullable MoodOrchestrator moodOrchestrator) {
        this(null, memoryStore, moodOrchestrator, null);
    }

    @Override
    public void tick(CognitionTickContext context) {
        if (config != null && !config.behavioralEnabled()) return;
        var agentKey = context.agentId() + ":" + context.tenantId();
        lastTickTimes.put(agentKey, clock.instant());
        results.remove(agentKey);

        if (memoryRetriever == null && memoryStore == null) return;

        String agentId = context.agentId();
        String tenantId = context.tenantId();
        String observation = context.observation();

        if (observation != null && !observation.isBlank()) {
            var query = ExperienceQuery.search(agentId, tenantId, observation)
                .withLimit(3);
            List<Memory> matches;
            if (memoryRetriever != null) {
                matches = memoryRetriever.query(query);
            } else if (memoryStore != null) {
                matches = memoryStore.query(query);
            } else {
                return;
            }

            List<Memory> withPad = matches.stream()
                .filter(m -> m.pleasure() != null)
                .toList();

            if (!withPad.isEmpty()) {
                double meanPleasure = withPad.stream()
                    .mapToDouble(Memory::pleasure).average().orElse(0.0);
                double intensity = Math.min(1.0, Math.abs(meanPleasure));

                GutValence valence = meanPleasure > 0.1 ? GutValence.APPROACH
                    : meanPleasure < -0.1 ? GutValence.AVOID
                    : GutValence.CAUTIOUS;

                String description = withPad.stream()
                    .map(Memory::text)
                    .filter(t -> t != null && !t.isBlank())
                    .reduce((a, b) -> a + ", " + b)
                    .map(s -> s.length() > 100 ? s.substring(0, 100) : s)
                    .orElse(null);

                results.put(agentKey, new GutFeeling(valence, intensity, description));
                return;
            }
        }

        if (moodOrchestrator == null) return;
        var moodOpt = moodOrchestrator.currentMood(agentId, tenantId);
        if (moodOpt.isEmpty()) return;
        var mood = moodOpt.get();

        // The agent's own most recent affect, not the oldest fifty records of anyone's.
        var self = io.casehub.platform.api.identity.PrincipalId.agent(agentId);
        var affectMemories = memoryStore.scan(
            new MemoryScanRequest(tenantId, "affect", null, null, 50, null, self)
                    .withOrder(MemoryScanRequest.Order.NEWEST_FIRST))
            .stream()
            // Its own (or public) records only: a record with no owner is nobody's feeling.
            .filter(m -> io.casehub.neocortex.memory.MemoryOwnership.visibleTo(m, agentId))
            .toList();
        var affectWithPad = affectMemories.stream()
            .filter(m -> m.pleasure() != null && m.arousal() != null && m.dominance() != null)
            .toList();
        if (affectWithPad.isEmpty()) return;

        double centroidP = affectWithPad.stream().mapToDouble(Memory::pleasure).average().orElse(0.0);
        double centroidA = affectWithPad.stream().mapToDouble(Memory::arousal).average().orElse(0.0);
        double centroidD = affectWithPad.stream().mapToDouble(Memory::dominance).average().orElse(0.0);

        double distance = Math.sqrt(
            Math.pow(mood.pleasure() - centroidP, 2) +
            Math.pow(mood.arousal() - centroidA, 2) +
            Math.pow(mood.dominance() - centroidD, 2));

        if (distance < 0.3) return;

        GutValence fallbackValence = mood.pleasure() > 0.1 ? GutValence.APPROACH
            : mood.pleasure() < -0.1 ? GutValence.AVOID
            : GutValence.CAUTIOUS;
        double fallbackIntensity = Math.min(1.0, distance);
        String fallbackDescription = describePadQuadrant(mood.pleasure(), mood.arousal());

        results.put(agentKey, new GutFeeling(fallbackValence, fallbackIntensity, fallbackDescription));
    }

    public Optional<GutFeeling> currentResult(String agentId, String tenantId) {
        return Optional.ofNullable(results.get(agentId + ":" + tenantId));
    }

    /** The agent's last gut feeling and when it was last probed, or null when neither is held. */
    public io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable GutFeelingSnapshot snapshot(
            String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        var feeling = results.get(key);
        var lastTick = lastTickTimes.get(key);
        return feeling == null && lastTick == null ? null
               : new io.casehub.neocortex.cognition.snapshot.GutFeelingSnapshot(feeling, lastTick);
    }

    /** Replaces the agent's last gut feeling; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable GutFeelingSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        results.remove(key);
        lastTickTimes.remove(key);
        if (snapshot == null) {return;}
        if (snapshot.feeling() != null) {results.put(key, snapshot.feeling());}
        if (snapshot.lastTick() != null) {lastTickTimes.put(key, snapshot.lastTick());}
    }

    public void evictIdle(java.time.Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastTickTimes.entrySet().removeIf(e -> {
            if (e.getValue().isBefore(cutoff)) {
                results.remove(e.getKey());
                return true;
            }
            return false;
        });
    }

    private static String describePadQuadrant(double pleasure, double arousal) {
        String valenceLabel = pleasure > 0 ? "positive" : "negative";
        String arousalLabel = arousal > 0.3 ? "high-arousal" : arousal < -0.3 ? "low-arousal" : "moderate";
        return arousalLabel + " " + valenceLabel + " states";
    }
}
