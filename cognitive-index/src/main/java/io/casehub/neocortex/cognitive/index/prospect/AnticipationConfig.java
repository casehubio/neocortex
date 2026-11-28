package io.casehub.neocortex.cognitive.index.prospect;

import java.time.Duration;

/**
 * How anticipation grows as an event approaches.
 *
 * @param hopeScale      time at which looking forward to something is at half strength
 * @param dreadScale     time at which dread is at half strength; shorter than {@code hopeScale},
 *                       so dread rises more steeply near the event
 * @param horizon        events further off than this are not yet felt
 * @param minIntensity   prospects weaker than this are dropped
 * @param traitValence   expected valence, in magnitude, for an event known only by its kind
 *                       (threatening or aspirational) with no affect of its own
 * @param awaitingOutcome how long after an event's time its prospect is still held when the
 *                       agent has not yet learned how it went
 */
public record AnticipationConfig(Duration hopeScale, Duration dreadScale, Duration horizon,
                                 double minIntensity, double traitValence, Duration awaitingOutcome) {

    /** Without a wait for the outcome: a prospect ends at the event's own time. */
    public AnticipationConfig(Duration hopeScale, Duration dreadScale, Duration horizon,
                              double minIntensity, double traitValence) {
        this(hopeScale, dreadScale, horizon, minIntensity, traitValence, Duration.ZERO);
    }


    public AnticipationConfig {
        if (hopeScale.isNegative() || hopeScale.isZero() || dreadScale.isNegative() || dreadScale.isZero()) {
            throw new IllegalArgumentException("scales must be positive");
        }
        if (minIntensity < 0 || minIntensity > 1) {throw new IllegalArgumentException("minIntensity must be in [0, 1]");}
        if (traitValence <= 0 || traitValence > 1) {throw new IllegalArgumentException("traitValence must be in (0, 1]");}
        if (awaitingOutcome == null || awaitingOutcome.isNegative()) {throw new IllegalArgumentException("awaitingOutcome must not be negative");}
    }

    /**
     * Seven days for hope matches the proximity scale already used for temporal focus. Dread
     * at half that follows the direction of Miller's (1944) gradients, where avoidance rises
     * more steeply with nearness than approach. A day's wait for the outcome: the event's
     * time passing does not tell the agent how it went, so the fear or hope is held, at full
     * nearness, until news of it arrives or a day has gone by. Every number here is a design
     * choice.
     */
    public static AnticipationConfig defaults() {
        return new AnticipationConfig(Duration.ofDays(7), Duration.ofHours(84), Duration.ofDays(90), 0.05, 0.6, Duration.ofDays(1));
    }
}
