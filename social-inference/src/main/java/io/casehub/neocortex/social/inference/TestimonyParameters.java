package io.casehub.neocortex.social.inference;

/**
 * How reported events are weighted. A report's likelihood is tempered by an exponent that depends on the
 * teller's role in each hypothesis: {@code trust * faithfulWeight} if the teller is faithful there,
 * {@code -trust * traitorInversion} if the teller is a traitor there (a traitor's report is read as
 * pointing the other way). Design choices.
 *
 * @param faithfulWeight    weight of a report by a faithful teller at full trust
 * @param traitorInversion  how strongly a traitor teller's report is inverted, at full trust
 */
public record TestimonyParameters(double faithfulWeight, double traitorInversion) {
    public TestimonyParameters {
        if (faithfulWeight < 0.0 || faithfulWeight > 1.0 || traitorInversion < 0.0 || traitorInversion > 1.0) {
            throw new IllegalArgumentException("testimony weights must be in [0,1]");
        }
    }

    public static TestimonyParameters defaults() {
        return new TestimonyParameters(1.0, 0.5);
    }
}
