package io.casehub.neocortex.cognition.interaction;

import java.time.Instant;
import java.util.Objects;

/**
 * One entry in the bounded history an agent keeps of its exchanges with one partner.
 * Immutable and made of plain values, so a history can be serialised and restored.
 *
 * @param at                 when the turn happened (the dynamics clock)
 * @param speaker            who produced it
 * @param opensExchange      true when this turn started an exchange (first turn, or the first after a gap)
 * @param act                coarse speech act
 * @param normalizedText     lower-cased, punctuation-free text used for near-duplicate detection
 * @param repeatSimilarity   highest similarity to an earlier turn by the same speaker in the window, 0..1
 * @param timesAsked         for a partner request: how many times this request has now been made (1 = first)
 * @param alreadyAnswered    for a partner request: an earlier copy of it had already been answered
 * @param offTopic           the turn was judged to leave the agent's topic or goals
 * @param relevance          overlap with the agent's topic or goals, 0..1, or -1 when there was nothing to compare
 * @param answered           for a partner request: the agent has since responded
 * @param valence            appraised valence of the turn for the agent, -1..1 (0 for the agent's own turns)
 * @param provocation        how provoking the turn was, 0..1 (0 for the agent's own turns)
 * @param sensitisingWeight  how far the turn recruited sensitisation rather than habituation, 0..1
 * @param sharpness          for the agent's own turns: its effective irritation when it spoke, 0..1
 */
public record ExchangeRecord(
        Instant at,
        Speaker speaker,
        boolean opensExchange,
        ExchangeAct act,
        String normalizedText,
        double repeatSimilarity,
        int timesAsked,
        boolean alreadyAnswered,
        boolean offTopic,
        double relevance,
        boolean answered,
        double valence,
        double provocation,
        double sensitisingWeight,
        double sharpness) {

    public ExchangeRecord {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(speaker, "speaker");
        Objects.requireNonNull(act, "act");
        normalizedText = normalizedText != null ? normalizedText : "";
    }

    ExchangeRecord withAnswered() {
        return new ExchangeRecord(at, speaker, opensExchange, act, normalizedText, repeatSimilarity, timesAsked,
                                  alreadyAnswered, offTopic, relevance, true, valence, provocation,
                                  sensitisingWeight, sharpness);
    }
}
