package io.casehub.neocortex.social.inference;

/**
 * Trust ledger constants. Trust of A in B lives in [0,1]. Design choices; the asymmetry (loss larger than
 * gain, larger again after sustained co-operation) follows the direction of Slovic (1993).
 *
 * @param initial            starting trust
 * @param gainUp             cooperative act: t += gainUp * (1 - t)
 * @param gainDown           hostile act: t -= gainDown * t
 * @param betrayalStreak     consecutive cooperative acts after which a hostile act counts as a betrayal
 * @param betrayalMultiplier multiplier on gainDown for a betrayal (loss capped at 95% of trust)
 * @param allianceThreshold  both directions of trust at or above this for an alliance
 * @param allianceMinEvents  cooperative events needed for an alliance
 * @param blocAgreement      pairwise vote agreement for a voting bloc
 * @param blocMinRounds      shared voting rounds needed for a voting bloc
 */
public record TrustParameters(double initial, double gainUp, double gainDown, int betrayalStreak,
                              double betrayalMultiplier, double allianceThreshold, int allianceMinEvents,
                              double blocAgreement, int blocMinRounds) {
    public static TrustParameters defaults() {
        return new TrustParameters(0.5, 0.10, 0.25, 3, 2.5, 0.65, 3, 0.75, 2);
    }
}
