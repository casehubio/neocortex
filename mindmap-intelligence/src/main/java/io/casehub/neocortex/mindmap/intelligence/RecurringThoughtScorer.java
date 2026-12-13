package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognitive.RecurringThoughtConfig;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.ContinuumPosition;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.RecurringThoughtAssessment;
import io.casehub.platform.api.identity.PrincipalId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RecurringThoughtScorer {

    private static final Map<String, Double> DEFAULT_WEIGHTS = Map.of(
            "thoughtRecurrence", 1.0,
            "habituationFailure", 1.0,
            "gapClosureResistance", 1.0,
            "attentionalCapture", 1.0,
            "arousalTrajectory", 1.0,
            "valence", 1.0,
            "actionTendency", 1.0
    );

    private final MindMapStore mindMapStore;
    private final CaseMemoryStore memoryStore;
    private final java.time.Clock clock;

    public RecurringThoughtScorer(MindMapStore mindMapStore, CaseMemoryStore memoryStore) {
        this(mindMapStore, memoryStore, java.time.Clock.systemUTC());
    }

    /** As the two-argument constructor; the recurrence window ends at {@code clock}'s instant. */
    public RecurringThoughtScorer(MindMapStore mindMapStore, CaseMemoryStore memoryStore, java.time.Clock clock) {
        this.mindMapStore = mindMapStore;
        this.memoryStore = memoryStore;
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public RecurringThoughtAssessment score(String topicNodeId, String tenantId,
                                            RecurringThoughtConfig config,
                                            @Nullable AttentionBriefing briefing,
                                            @Nullable HabituationState habituation) {
        return score(topicNodeId, null, tenantId, config, briefing, habituation);
    }

    /**
     * Scores one topic for one agent. Recurring thought is a property of a perceiver, so only
     * {@code agentId}'s own experiences count; {@code agentId == null} keeps the old
     * tenant-wide behaviour.
     */
    public RecurringThoughtAssessment score(String topicNodeId, @Nullable String agentId, String tenantId,
                                            RecurringThoughtConfig config,
                                            @Nullable AttentionBriefing briefing,
                                            @Nullable HabituationState habituation) {
        var node = mindMapStore.getNode(topicNodeId, tenantId);
        if (node == null) {
            return healthy(topicNodeId);
        }

        List<Memory> memories = queryExperienceMemories(node.name(), agentId, tenantId, config);

        if (memories.size() < config.minObservations()) {
            return healthy(topicNodeId);
        }

        double thoughtRecurrence = scoreThoughtRecurrence(memories, config);
        double habituationFailure = scoreHabituationFailure(memories, habituation, config.recurrenceWindow());
        double gapClosureResistance = scoreGapClosureResistance(node);
        double attentionalCapture = scoreAttentionalCapture(topicNodeId, briefing);
        double arousalTrajectory = scoreArousalTrajectory(node);
        double valenceScore = scoreValence(node);
        double actionTendency = scoreActionTendency(agentId, tenantId);

        Map<String, Double> weights = config.symptomWeights().isEmpty()
                ? DEFAULT_WEIGHTS : config.symptomWeights();

        // A symptom with nothing to measure it is unknown, not absent: it is left out of the
        // severity average and does not count as a zero.
        var severitySymptoms = new java.util.LinkedHashMap<String, Double>();
        if (habituation != null || hasOlderHalf(memories, config.recurrenceWindow())) {
            severitySymptoms.put("habituationFailure", habituationFailure);
        }
        if (node.confidence() != null) {severitySymptoms.put("gapClosureResistance", gapClosureResistance);}
        if (briefing != null) {severitySymptoms.put("attentionalCapture", attentionalCapture);}
        if (node.arousal() != null) {severitySymptoms.put("arousalTrajectory", arousalTrajectory);}
        if (node.pleasure() != null) {severitySymptoms.put("valence", valenceScore);}
        if (hasAttractors(agentId, tenantId)) {severitySymptoms.put("actionTendency", actionTendency);}

        double composite = composite(thoughtRecurrence, severity(severitySymptoms, weights));

        ContinuumPosition position = classify(composite, config);

        return new RecurringThoughtAssessment(topicNodeId,
                thoughtRecurrence, habituationFailure, gapClosureResistance,
                attentionalCapture, arousalTrajectory, valenceScore, actionTendency,
                composite, position);
    }

    /**
     * Experiences about the topic inside the recurrence window, oldest first.
     *
     * <p>A scan without a cursor returns the <em>oldest</em> memories, so the window must be
     * read newest-first and the read stopped at the window's start; reading oldest-first
     * dropped every recent memory once the topic had 200 older ones.
     */
    private List<Memory> queryExperienceMemories(String topicName, @Nullable String agentId,
                                                 String tenantId, RecurringThoughtConfig config) {
        Instant cutoff = clock.instant().minus(config.recurrenceWindow());
        var request = new MemoryScanRequest(tenantId, ExperienceEvents.DOMAIN.name(),
                                            ExperienceAttributeKeys.SUBJECT, topicName, 200, null,
                                            agentId != null ? PrincipalId.agent(agentId) : null,
                                            MemoryScanRequest.Order.NEWEST_FIRST);
        var all = memoryStore.scan(request);
        var inWindow = new java.util.ArrayList<Memory>();
        for (Memory m : all) {
            if (m.createdAt() == null) {continue;}
            if (!m.createdAt().isAfter(cutoff)) {break;}
            if (agentId != null && (m.subject() == null || !agentId.equals(m.subject().id()))) {continue;}
            inWindow.add(m);
        }
        inWindow.sort(java.util.Comparator.comparing(Memory::createdAt));
        return inWindow;
    }

    double scoreThoughtRecurrence(List<Memory> memories, RecurringThoughtConfig config) {
        return Math.min(1.0, memories.size() / 10.0);
    }

    double scoreHabituationFailure(List<Memory> memories,
                                    @Nullable HabituationState habituation) {
        return scoreHabituationFailure(memories, habituation, RecurringThoughtConfig.defaults().recurrenceWindow());
    }

    /**
     * Habituation failure. A thought that habituates normally recurs less often over time
     * (response decrement with repetition; Thompson &amp; Spencer 1966, Rankin et al. 2009),
     * so the cross-session signal is a recent half of the window that is at least as busy as
     * the older half. The old version compared {@code size - size/2} with {@code size/2},
     * which is true for every list, so this symptom was 1.0 whenever there were four memories.
     */
    double scoreHabituationFailure(List<Memory> memories,
                                    @Nullable HabituationState habituation,
                                    java.time.Duration window) {
        double crossSession = 0.0;
        if (memories.size() >= 4) {
            Instant midpoint = clock.instant().minus(window.dividedBy(2));
            long olderCount = memories.stream()
                    .filter(m -> m.createdAt() != null && m.createdAt().isBefore(midpoint)).count();
            long recentCount = memories.size() - olderCount;
            if (olderCount > 0 && recentCount >= olderCount) {
                crossSession = 1.0;
            }
        }

        double inSession = 0.0;
        if (habituation != null) {
            var counts = habituation.observationCounts();
            var novelties = habituation.noveltyScores();
            for (var entry : counts.entrySet()) {
                // a stimulus with no recorded novelty (the appraisal left the check out) is no evidence of
                // staying novel under repetition (absent is absent)
                if (entry.getValue() > 5 && novelties.getOrDefault(entry.getKey(), 0.0) > 0.3) {
                    inSession = 1.0;
                    break;
                }
            }
        }

        return Math.max(crossSession, inSession);
    }

    double scoreGapClosureResistance(@Nullable MindMapNode node) {
        if (node == null || node.confidence() == null) return 0.0;
        double confidence = node.confidence().value();
        return confidence < 0.5 ? 1.0 - confidence : 0.0;
    }

    double scoreAttentionalCapture(String topicNodeId, @Nullable AttentionBriefing briefing) {
        if (briefing == null) return 0.0;
        var signals = briefing.topN(100);
        if (signals.isEmpty()) return 0.0;

        long topicCount = signals.stream()
                .filter(s -> topicNodeId.equals(s.sourceNodeId()))
                .count();
        return Math.min(1.0, (double) topicCount / signals.size());
    }

    double scoreArousalTrajectory(@Nullable MindMapNode node) {
        if (node == null) return 0.0;
        Double arousal = node.arousal();
        Double pleasure = node.pleasure();
        if (arousal == null) return 0.0;

        if (arousal < -0.3 && pleasure != null && pleasure < -0.3) {
            return 0.9;
        }
        return Math.max(0.0, arousal);
    }

    double scoreValence(@Nullable MindMapNode node) {
        if (node == null || node.pleasure() == null) return 0.0;
        return Math.max(0.0, -node.pleasure());
    }

    /** Avoidance-type CAPS output nodes (defensive withdrawal; Gray &amp; McNaughton 2000). */
    static final Set<String> AVOIDANCE_OUTPUTS = Set.of("withdraw", "flight", "freeze", "abandon", "distance_maintain", "submit");
    /** Approach-type CAPS output nodes. */
    static final Set<String> APPROACH_OUTPUTS = Set.of("approach", "cautious_approach", "persist", "proximity_seek", "exploration", "explore");

    /**
     * Action tendency from the agent's crystallised CAPS attractors: avoidance without
     * approach is the withdrawal profile of rumination (Nolen-Hoeksema 1991).
     *
     * <p>The attractor's tendency is its CAPS output node ({@code caps-node-id}) and its weight
     * is {@code strength}, as written by BehavioralSynthesisPhase. The old version read
     * {@code dominant-input} (an input situation, never an output tendency) and a
     * non-existent {@code attractor-strength} property, and mixed all agents together.
     */
    double scoreActionTendency(@Nullable String agentId, String tenantId) {
        var attractors = mindMapStore.search(attractorsOf(agentId, tenantId));

        if (attractors.isEmpty()) return 0.0;

        boolean hasApproach = false;
        boolean hasAvoidance = false;
        double strongestAvoidance = 0.0;

        for (var attractor : attractors) {
            if (agentId != null && !agentId.equals(attractor.property("agent-id").orElse(null))) {continue;}
            String output = attractor.property("caps-node-id").orElse("").toLowerCase();
            if (APPROACH_OUTPUTS.contains(output)) {
                hasApproach = true;
            }
            if (AVOIDANCE_OUTPUTS.contains(output)) {
                hasAvoidance = true;
                double strength = attractor.property("strength")
                        .map(Double::parseDouble).orElse(0.0);
                strongestAvoidance = Math.max(strongestAvoidance, strength);
            }
        }

        if (hasAvoidance && !hasApproach) {
            return strongestAvoidance > 0.5 ? 1.0 : 0.75;
        }
        if (hasAvoidance && hasApproach) return 0.5;
        return 0.0;
    }


    /**
     * How far a recurring thought with no distress attached can score. At 0.5 a thought that
     * keeps returning but does not trouble the agent stays below the obsession threshold: it is
     * a preoccupation, not an obsession. Design value.
     */
    static final double NEUTRAL_RECURRENCE_CEILING = 0.5;

    /**
     * Recurrence is the necessary condition and severity scales it. A thought that does not
     * keep coming back is not a recurring thought however dark its subject, and one that does
     * escalates from preoccupation to obsession to rumination with how intrusive, unresolved and
     * distressing it is (perseverative cognition, Brosschot et al. 2006; Nolen-Hoeksema 1991).
     * The earlier flat average of seven symptoms let a topic's fixed affect outvote recurrence
     * and treated every unmeasured symptom as a zero.
     */
    static double composite(double recurrence, double severity) {
        double r = Math.max(0.0, Math.min(1.0, recurrence));
        double s = Math.max(0.0, Math.min(1.0, severity));
        return r * (NEUTRAL_RECURRENCE_CEILING + (1.0 - NEUTRAL_RECURRENCE_CEILING) * s);
    }

    /** Weighted mean of the symptoms that could be measured; 0 when none could. */
    static double severity(Map<String, Double> measured, Map<String, Double> weights) {
        double sum = 0.0, weightSum = 0.0;
        for (var e : measured.entrySet()) {
            double w = weights.getOrDefault(e.getKey(), 1.0);
            sum += e.getValue() * w;
            weightSum += w;
        }
        return weightSum > 0.0 ? Math.min(1.0, sum / weightSum) : 0.0;
    }

    private boolean hasOlderHalf(List<Memory> memories, java.time.Duration window) {
        if (memories.size() < 4) {return false;}
        Instant midpoint = clock.instant().minus(window.dividedBy(2));
        return memories.stream().anyMatch(m -> m.createdAt() != null && m.createdAt().isBefore(midpoint));
    }

    private boolean hasAttractors(@Nullable String agentId, String tenantId) {
        return mindMapStore.search(attractorsOf(agentId, tenantId))
                           .stream()
                           .anyMatch(a -> agentId == null || agentId.equals(a.property("agent-id").orElse(null)));
    }

    /**
     * The attractor query. For one agent the owner is part of the query, so the limit counts that
     * agent's attractors only; with no agent (a tenant-level caller) the query is tenant-wide as before.
     */
    private static io.casehub.neocortex.mindmap.MindMapQuery attractorsOf(@Nullable String agentId, String tenantId) {
        var query = io.casehub.neocortex.mindmap.MindMapQuery.of(tenantId, 200).withTraits(Set.of("CapsGenerated"));
        return agentId != null ? query.withPropertyFilter("agent-id", agentId) : query;
    }

    static ContinuumPosition classify(double composite, RecurringThoughtConfig config) {
        if (composite >= config.ruminationThreshold()) return ContinuumPosition.RUMINATION;
        if (composite >= config.obsessionThreshold()) return ContinuumPosition.OBSESSION;
        if (composite >= config.fixationThreshold()) return ContinuumPosition.FIXATION;
        return ContinuumPosition.HEALTHY;
    }

    private static RecurringThoughtAssessment healthy(String topicNodeId) {
        return new RecurringThoughtAssessment(topicNodeId,
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, ContinuumPosition.HEALTHY);
    }
}
