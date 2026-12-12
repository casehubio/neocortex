package io.casehub.neocortex.cognition.anticipation;

import io.casehub.neocortex.cognition.appraisal.ProspectEmotions;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.prospect.Anticipation;
import io.casehub.neocortex.cognitive.index.prospect.Prospect;
import io.casehub.neocortex.cognitive.index.prospect.StandingProspects;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brings what the agent is looking ahead to into each tick.
 *
 * <p>Every tick it reads the agent's standing prospects (fears and hopes about dated events
 * still ahead), records their build-up, and lets them pull on mood for as long as they are held.
 * The pull is a standing bias: it is replaced each tick, so an exam a week away does not push
 * mood further every time the agent ticks, and it ends when the event is no longer ahead.
 *
 * <p>It also supplies the prior for the prospect emotions. When an observation is about an
 * event the agent has been dreading or hoping for, the fear or hope it held is what turns the
 * outcome into relief, fears confirmed, satisfaction or disappointment.
 */
public final class AnticipationTickParticipant implements CognitionTickParticipant {

    /** Name of the standing mood bias this participant owns. */
    public static final String MOOD_BIAS = "anticipation";
    /**
     * How much of a held prospect's affect reaches mood while nothing has happened yet. Half:
     * anticipating an event is felt, and less than the event. Design choice.
     */
    static final double MOOD_SHARE = 0.5;

    private final StandingProspects prospects;
    private final @Nullable MoodOrchestrator mood;
    private final CognitionConfig config;
    private final Map<String, List<Prospect>> held = new ConcurrentHashMap<>();
    private final Map<String, java.time.Instant> lastSeen = new ConcurrentHashMap<>();

    private final java.time.Clock clock;

    public AnticipationTickParticipant(StandingProspects prospects, @Nullable MoodOrchestrator mood,
                                       CognitionConfig config, java.time.Clock clock) {
        this.prospects = prospects;
        this.mood = mood;
        this.config = config;
        this.clock = clock;
    }

    @Override
    public void tick(CognitionTickContext context) {
        if (!config.anticipationEnabled()) {return;}
        String key = key(context.agentId(), context.tenantId());
        List<Prospect> current = prospects.currentAndRecord(context.agentId(), context.tenantId());
        held.put(key, current);
        lastSeen.put(key, clock.instant());
        if (mood == null) {return;}
        if (current.isEmpty()) {
            mood.clearStandingBias(MOOD_BIAS, context.agentId(), context.tenantId());
        } else {
            var pull = Anticipation.moodPull(current);
            if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
                io.casehub.neocortex.cognition.core.SignalTracer.hop(context.tenantId(), context.agentId(), "anticipation.pull", java.util.Map.of(
                        "p", pull.pleasure() * MOOD_SHARE, "a", pull.arousal() * MOOD_SHARE, "d", pull.dominance() * MOOD_SHARE,
                        "pull.p", pull.pleasure(), "share", MOOD_SHARE, "prospects", (double) current.size()));
            }
            mood.setStandingBias(MOOD_BIAS, context.agentId(), context.tenantId(),
                                 pull.pleasure() * MOOD_SHARE, pull.arousal() * MOOD_SHARE,
                                 pull.dominance() * MOOD_SHARE);
        }
    }

    /** What the agent is looking ahead to, strongest first, as of its last tick. */
    public List<Prospect> held(String agentId, String tenantId) {
        return held.getOrDefault(key(agentId, tenantId), List.of());
    }

    /**
     * The fear and hope the agent has been holding about whatever this observation concerns.
     * Zero for an observation about nothing it was anticipating.
     */
    public ProspectEmotions.Prior priorFor(String agentId, String tenantId, @Nullable String observation) {
        double fear = 0.0, hope = 0.0;
        for (Prospect p : Anticipation.concerning(held(agentId, tenantId), observation)) {
            if (p.kind() == EmotionType.FEAR) {fear = Math.max(fear, p.intensity());}
            if (p.kind() == EmotionType.HOPE) {hope = Math.max(hope, p.intensity());}
        }
        return new ProspectEmotions.Prior(fear, hope);
    }

    /**
     * News of a held event has been appraised. Whether that ends the prospect depends on when
     * it came. After the event's time any outcome ends it. Before, only news that removes the
     * prospect does: relief ends a dread and disappointment ends a hope, while a dread
     * confirmed or a hope encouraged is still ahead. Design choice.
     */
    public void outcome(String agentId, String tenantId, @Nullable String observation,
                        java.util.Set<EmotionType> outcomeEmotions) {
        var now = clock.instant();
        var remaining = new java.util.ArrayList<>(held(agentId, tenantId));
        for (Prospect p : Anticipation.concerning(held(agentId, tenantId), observation)) {
            boolean past = !p.dueAt().isAfter(now);
            boolean lifted = p.kind() == EmotionType.FEAR ? outcomeEmotions.contains(EmotionType.RELIEF)
                                                          : outcomeEmotions.contains(EmotionType.DISAPPOINTMENT);
            boolean ofThisKind = p.kind() == EmotionType.FEAR
                    ? outcomeEmotions.contains(EmotionType.RELIEF) || outcomeEmotions.contains(EmotionType.FEARS_CONFIRMED)
                    : outcomeEmotions.contains(EmotionType.SATISFACTION) || outcomeEmotions.contains(EmotionType.DISAPPOINTMENT);
            if (lifted || (past && ofThisKind)) {
                prospects.settle(agentId, tenantId, p.nodeId());
                remaining.remove(p);
            }
        }
        held.put(key(agentId, tenantId), List.copyOf(remaining));
    }

    /**
     * What the agent is looking ahead to, with what the standing prospects keep for it, or null
     * when nothing is held. Held prospects are saved as of the agent's last tick; they are read
     * afresh from the knowledge graph and the clock on the next one.
     */
    public io.casehub.neocortex.cognition.snapshot.@Nullable AnticipationSnapshot snapshot(String agentId, String tenantId) {
        String key = key(agentId, tenantId);
        var current = held.get(key);
        var seen = lastSeen.get(key);
        var recorded = prospects.lastRecorded(agentId, tenantId);
        var settledNodes = prospects.settled(agentId, tenantId);
        if (current == null && seen == null && recorded.isEmpty() && settledNodes.isEmpty()) {return null;}
        return new io.casehub.neocortex.cognition.snapshot.AnticipationSnapshot(current, seen, recorded, settledNodes);
    }

    /** Replaces what the agent is looking ahead to; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable AnticipationSnapshot snapshot) {
        String key = key(agentId, tenantId);
        held.remove(key);
        lastSeen.remove(key);
        if (snapshot == null) {
            prospects.forget(agentId, tenantId);
            return;
        }
        prospects.restore(agentId, tenantId, snapshot.lastRecorded(), snapshot.settled());
        if (snapshot.held() != null) {held.put(key, snapshot.held());}
        if (snapshot.lastSeen() != null) {lastSeen.put(key, snapshot.lastSeen());}
    }

    public void evictIdle(Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastSeen.entrySet().removeIf(e -> {
            if (!e.getValue().isBefore(cutoff)) {return false;}
            held.remove(e.getKey());
            int split = e.getKey().indexOf(':');
            prospects.forget(e.getKey().substring(0, split), e.getKey().substring(split + 1));
            return true;
        });
    }

    private static String key(String agentId, String tenantId) {
        return agentId + ":" + tenantId;
    }
}
