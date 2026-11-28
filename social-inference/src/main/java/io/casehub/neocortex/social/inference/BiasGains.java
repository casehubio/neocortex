package io.casehub.neocortex.social.inference;

/**
 * Gains that turn {@link InferenceBias} levels into likelihood exponents. All design choices.
 *
 * @param suspicionGain    exponent change per unit suspicion
 * @param truthBiasGain    exponent change per unit truth bias
 * @param confirmationGain exponent change per unit confirmation bias
 * @param primacyGain      extra exponent per unit primacy for a player's first piece of evidence
 * @param primacyTau       evidence count over which the primacy boost decays by 1/e
 * @param beliefMargin     how far a marginal must sit from its prior before evidence counts as confirming
 * @param alphaMin         lower bound on the exponent
 * @param alphaMax         upper bound on the exponent
 */
public record BiasGains(double suspicionGain, double truthBiasGain, double confirmationGain, double primacyGain,
                        double primacyTau, double beliefMargin, double alphaMin, double alphaMax) {
    public BiasGains {
        if (!(alphaMin > 0.0) || alphaMax < alphaMin || !(primacyTau > 0.0)) {
            throw new IllegalArgumentException("invalid bias gains");
        }
    }

    public static BiasGains defaults() {
        return new BiasGains(0.6, 0.5, 0.5, 0.5, 3.0, 0.02, 0.1, 3.0);
    }
}
