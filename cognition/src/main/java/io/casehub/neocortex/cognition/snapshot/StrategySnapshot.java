package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.strategy.EngagementSignal;
import io.casehub.neocortex.cognition.strategy.StrategyProfile;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * An agent's strategy learning state as plain values.
 *
 * @param pendingTurns          turn outcomes recorded and not yet folded in, oldest first
 * @param pendingConversations  conversation outcomes recorded and not yet folded in, oldest first
 * @param conversationTurns     turns folded in so far, by conversation id
 * @param lastTickCall          when strategy last ticked for the agent (idle eviction)
 */
public record StrategySnapshot(List<Turn> pendingTurns, List<Conversation> pendingConversations,
                               Map<String, List<Turn>> conversationTurns, int totalSignals, int totalResponded,
                               double affectSum, @Nullable Instant lastSignal, @Nullable Instant lastTick,
                               @Nullable Instant lastReflect, @Nullable Instant lastActivity,
                               @Nullable StrategyProfile currentProfile, @Nullable Instant lastTickCall) {
    public StrategySnapshot {
        pendingTurns = List.copyOf(pendingTurns);
        pendingConversations = List.copyOf(pendingConversations);
        var copy = new java.util.LinkedHashMap<String, List<Turn>>();
        conversationTurns.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        conversationTurns = java.util.Collections.unmodifiableMap(copy);
    }

    /** One turn outcome and the person it was with. */
    public record Turn(EngagementSignal.TurnOutcome signal, String subjectId) {}

    /** One conversation outcome and the person it was with. */
    public record Conversation(EngagementSignal.ConversationOutcome signal, String subjectId) {}
}
