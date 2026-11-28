package io.casehub.neocortex.social.inference;

/**
 * The observer's departures from an ideal Bayesian reader of evidence. Each is in [0, 1]; all zero is the
 * ideal observer. They act as bounded exponents on an event's likelihood (a Grether-style weighting of the
 * likelihood ratio); see {@link BiasGains} for the gains and the rationale document, rule 5.
 *
 * @param suspicion     incriminating evidence weighs more, exculpatory less (cf. hostile attribution, Combs et al. 2007)
 * @param truthBias     the reverse: people default to taking others as honest (Levine 2014; Bond &amp; DePaulo 2006)
 * @param confirmation  evidence agreeing with the current belief about its focal player weighs more,
 *                      disagreeing evidence less (Nickerson 1998; Rabin &amp; Schrag 1999)
 * @param primacy       the first few pieces of evidence about a player weigh more (Asch 1946)
 */
public record InferenceBias(double suspicion, double truthBias, double confirmation, double primacy) {

    /** The ideal observer: every bias off. */
    public static final InferenceBias IDEAL = new InferenceBias(0.0, 0.0, 0.0, 0.0);

    /** A mild human-like setting: truth-biased, slightly confirmatory, slight primacy. Design choice. */
    public static final InferenceBias HUMAN_DEFAULT = new InferenceBias(0.0, 0.3, 0.2, 0.2);

    public InferenceBias {
        check(suspicion, "suspicion");
        check(truthBias, "truthBias");
        check(confirmation, "confirmation");
        check(primacy, "primacy");
    }

    private static void check(double v, String name) {
        if (!(v >= 0.0 && v <= 1.0)) {
            throw new IllegalArgumentException(name + " must be in [0,1], got " + v);
        }
    }

    public boolean allOff() {
        return suspicion == 0.0 && truthBias == 0.0 && confirmation == 0.0 && primacy == 0.0;
    }
}
