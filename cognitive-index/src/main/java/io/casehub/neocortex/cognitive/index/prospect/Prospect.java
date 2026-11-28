package io.casehub.neocortex.cognitive.index.prospect;

import io.casehub.neocortex.cognitive.EmotionType;

import java.time.Duration;
import java.time.Instant;

/**
 * Something the agent is looking ahead to, and how it feels about it now.
 *
 * <p>A prospect is tied to a dated event in the agent's knowledge graph. It is held for as long
 * as the event is ahead, grows as the event nears, and is settled when the event's outcome is
 * known.
 *
 * @param nodeId          the event in the knowledge graph
 * @param name            the event's name
 * @param kind            {@link EmotionType#FEAR} for a dreaded event, {@link EmotionType#HOPE}
 *                        for one looked forward to
 * @param intensity       how strongly it is felt now, in [0, 1]
 * @param proximity       how near the event is, in (0, 1]; 1 at the event itself
 * @param expectedValence how good or bad the event is expected to be, in [-1, 1]
 * @param certainty       how sure the agent is that it will happen, in [0, 1]
 * @param dueAt           when the event is due
 */
public record Prospect(String nodeId, String name, EmotionType kind, double intensity, double proximity,
                       double expectedValence, double certainty, Instant dueAt) {

    public Prospect {
        if (kind != EmotionType.FEAR && kind != EmotionType.HOPE) {
            throw new IllegalArgumentException("a prospect is a fear or a hope, got " + kind);
        }
    }

    public Duration timeUntil(Instant now) {
        return Duration.between(now, dueAt);
    }
}
