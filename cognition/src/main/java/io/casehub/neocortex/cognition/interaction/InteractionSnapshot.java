package io.casehub.neocortex.cognition.interaction;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything an agent's interaction history holds at one moment, as plain values: enough to
 * save it, restore it later, or start a second line of play from the same point.
 *
 * <p>Levels are stored with the instant they were last set. Decay is applied on read from the
 * clock, so a restored agent carries on from where the clock then stands.
 */
public record InteractionSnapshot(String agentId, String tenantId, double generalIrritability,
                                  @Nullable Instant generalAt, double boredom, @Nullable Instant boredomAt,
                                  Instant lastActive, Map<String, Partner> partners) {

    public InteractionSnapshot {
        partners = Map.copyOf(partners);
    }

    /** What is held about one partner. */
    public record Partner(List<ExchangeRecord> history, double irritation, @Nullable Instant irritationAt,
                          double patience, @Nullable Instant patienceAt, Set<String> topicTokens,
                          boolean pendingInterruption, boolean lastShortTempered, boolean lastTangentsWelcome,
                          boolean lastInterrupted, double lastAversive) {
        public Partner {
            history = List.copyOf(history);
            topicTokens = Set.copyOf(topicTokens);
        }
    }
}
