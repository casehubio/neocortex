package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.PriorityAdjustment;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An agent's goal proposal state as plain values.
 *
 * @param lastTickCall when goals last ticked for the agent (idle eviction)
 */
public record GoalProposalSnapshot(@Nullable Instant lastProposal, List<DriveGoalProposal> cachedProposals,
                                   List<DriveGoalProposal> registeredGoals,
                                   Map<String, List<DriveGoalProposal>> namespacedGoals,
                                   List<String> cachedAbandonments, Map<String, Instant> belowThresholdSince,
                                   Set<String> failureSuppressedGoalNames, @Nullable Instant lastSeenSynthesis,
                                   Map<String, Escalation> escalations, Map<String, Integer> demotionMisalignedCycles,
                                   List<Abandonment> requestedAbandonments, List<PriorityAdjustment> requestedDemotions,
                                   @Nullable Instant lastTickCall) {
    public GoalProposalSnapshot {
        cachedProposals = List.copyOf(cachedProposals);
        registeredGoals = List.copyOf(registeredGoals);
        var ns = new java.util.LinkedHashMap<String, List<DriveGoalProposal>>();
        namespacedGoals.forEach((k, v) -> ns.put(k, List.copyOf(v)));
        namespacedGoals = java.util.Collections.unmodifiableMap(ns);
        cachedAbandonments = List.copyOf(cachedAbandonments);
        belowThresholdSince = Map.copyOf(belowThresholdSince);
        failureSuppressedGoalNames = Set.copyOf(failureSuppressedGoalNames);
        escalations = Map.copyOf(escalations);
        demotionMisalignedCycles = Map.copyOf(demotionMisalignedCycles);
        requestedAbandonments = List.copyOf(requestedAbandonments);
        requestedDemotions = List.copyOf(requestedDemotions);
    }

    /** Progress of a goal toward escalation. */
    public record Escalation(@Nullable Instant firstAlignedSynthesisAt, int alignedCycleCount) {}

    /** An abandonment requested and not yet applied. */
    public record Abandonment(String goalName, String reason) {}
}
