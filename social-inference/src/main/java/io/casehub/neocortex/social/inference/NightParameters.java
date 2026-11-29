package io.casehub.neocortex.social.inference;

/**
 * The two behavioural numbers a night needs beyond the rules. Both are design choices, unfitted; see the rationale,
 * rule 2a. They matter only where the rules leave a choice: with one possible shield and no abstention, neither
 * enters the posterior.
 *
 * @param abstentionRate      P(the traitors make no attempt on a night), used only when
 *                            {@link GameSetup#traitorsMayAbstain()}; in (0, 1). Default 0.1
 * @param shieldClaimCredence P(an unproved shield claim by a faithful player is true); in (0, 1]. A traitor's claim
 *                            never matters, because the traitors do not aim at a traitor. Default 0.5
 */
public record NightParameters(double abstentionRate, double shieldClaimCredence) {
    public NightParameters {
        if (!(abstentionRate > 0.0 && abstentionRate < 1.0)) {
            throw new IllegalArgumentException("abstentionRate must be in (0, 1)");
        }
        if (!(shieldClaimCredence > 0.0 && shieldClaimCredence <= 1.0)) {
            throw new IllegalArgumentException("shieldClaimCredence must be in (0, 1]");
        }
    }

    public static NightParameters defaults() {
        // design choice, unfitted: abstention rare (in the format a murder or a shielded attempt is the norm);
        // claim credence at the midpoint, no evidence either way.
        return new NightParameters(0.1, 0.5);
    }
}
