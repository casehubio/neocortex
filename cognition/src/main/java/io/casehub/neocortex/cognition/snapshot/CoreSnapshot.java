package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.SignalCategory;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * What the composition root itself holds for an agent.
 *
 * @param lastMoodDelta        the last mood delta from an exchange, [pleasure, arousal, dominance],
 *                             the fallback when a later appraisal fails; null when none
 * @param seededMoodDelta      a fallback seeded by the host for the agent id in any tenant; null when none
 * @param observedTomSubjects  people whose state the agent has read from direct observation, so the
 *                             tick does not overwrite that reading with an inference
 * @param lastPersistedMood    the mood last handed to the mood persister, [pleasure, arousal, dominance], so
 *                             history resumes recording only once mood has moved from it; null when none
 * @param waitingAttention     what was raised for the agent's attention since its last tick and its next tick
 *                             will show it, oldest first
 */
public record CoreSnapshot(@Nullable List<Double> lastMoodDelta, @Nullable List<Double> seededMoodDelta,
                           Set<String> observedTomSubjects, @Nullable List<Double> lastPersistedMood,
                           List<WaitingBriefing> waitingAttention) {

    /** As the canonical constructor, with nothing waiting for the agent's attention. */
    public CoreSnapshot(@Nullable List<Double> lastMoodDelta, @Nullable List<Double> seededMoodDelta,
                        Set<String> observedTomSubjects, @Nullable List<Double> lastPersistedMood) {
        this(lastMoodDelta, seededMoodDelta, observedTomSubjects, lastPersistedMood, List.of());
    }

    /** As the canonical constructor, with no mood recorded yet. */
    public CoreSnapshot(@Nullable List<Double> lastMoodDelta, @Nullable List<Double> seededMoodDelta,
                        Set<String> observedTomSubjects) {
        this(lastMoodDelta, seededMoodDelta, observedTomSubjects, null);
    }

    /** One waiting briefing as plain values, for the agent and the tenant of the snapshot. */
    public record WaitingBriefing(List<WaitingSignal> signals, double urgencyP75, Instant generatedAt) {

        public WaitingBriefing {
            signals = List.copyOf(signals);
        }

        public static WaitingBriefing of(AttentionBriefing briefing) {
            return new WaitingBriefing(briefing.signals().stream().map(s -> new WaitingSignal(
                    s.principalId(), s.category(), s.sourceNodeId(), s.sourceName(), s.significance(), s.reason())).toList(),
                                       briefing.urgencyP75(), briefing.generatedAt());
        }

        public AttentionBriefing toBriefing(String agentId, String tenantId) {
            return new AttentionBriefing(agentId, tenantId, signals.stream().map(s -> new AttentionSignal(
                    s.principalId(), tenantId, s.category(), s.sourceNodeId(), s.sourceName(), s.significance(), s.reason())).toList(),
                                         urgencyP75, generatedAt);
        }
    }

    /** One waiting signal; {@code principalId} is who it was raised for, the agent or everyone. */
    public record WaitingSignal(@Nullable String principalId, SignalCategory category, @Nullable String sourceNodeId,
                                @Nullable String sourceName, double significance, @Nullable String reason) {}

    public CoreSnapshot {
        lastMoodDelta = lastMoodDelta != null ? List.copyOf(lastMoodDelta) : null;
        seededMoodDelta = seededMoodDelta != null ? List.copyOf(seededMoodDelta) : null;
        observedTomSubjects = Set.copyOf(observedTomSubjects);
        lastPersistedMood = lastPersistedMood != null ? List.copyOf(lastPersistedMood) : null;
        waitingAttention = waitingAttention != null ? List.copyOf(waitingAttention) : List.of();
    }
}
