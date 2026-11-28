package io.casehub.neocortex.cognition.interaction;

import org.jspecify.annotations.Nullable;

/**
 * What an agent's recent exchanges with one partner add up to, at one moment.
 *
 * @param partnerId             the partner
 * @param partnerIrritation     irritation accumulated toward this partner, 0..1, decayed to now
 * @param generalIrritability   irritation not tied to a partner (spill-over), 0..1, decayed to now
 * @param effectiveIrritation   what reaches the next exchange with this partner: 1-(1-partner)(1-k*general)
 * @param patience              patience left with this partner, 0..1 (1 = untouched)
 * @param sensitisation         accumulated sensitisation from this partner's provocations, decayed to now
 * @param timesAsked            how many times the partner's latest request has been made (0 when the latest turn was not a request)
 * @param timesAnswered         how many of those copies the agent had already answered
 * @param sameActRun            consecutive partner turns, ending with the latest, that repeat one another
 * @param tangentRun            consecutive partner turns, ending with the latest, that left the point
 * @param trajectory            shape of the provocation series
 * @param reciprocity           the partner turned provoking right after the agent had spoken sharply
 * @param repaired              the partner's latest turn was an apology or concession after provocation
 * @param shortTempered         effective irritation has crossed the (depletion-lowered) threshold
 * @param tangentsWelcome       the agent was in a diversive, interest-type curious state when the latest tangent came
 * @param partnerTurns          partner turns currently in the window
 * @param lastAct               the partner's latest act, or null
 */
public record InteractionPattern(
        String partnerId,
        double partnerIrritation,
        double generalIrritability,
        double effectiveIrritation,
        double patience,
        double sensitisation,
        int timesAsked,
        int timesAnswered,
        int sameActRun,
        int tangentRun,
        Trajectory trajectory,
        boolean reciprocity,
        boolean repaired,
        boolean shortTempered,
        boolean tangentsWelcome,
        int partnerTurns,
        @Nullable ExchangeAct lastAct) {
}
