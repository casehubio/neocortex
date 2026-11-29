package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class BiasTest {

    private static void feed(SocialMind m) {
        m.witness(defended(1, 1, "Bob", "Hal"));
        m.witness(accused(1, 2, "Bob", "Dan"));
        m.witness(voted(1, 3, "Bob", "Dan"));
        m.witness(banished(1, 4, "Dan", Role.FAITHFUL));
        m.witness(silent(2, 5, "Bob"));
        m.witness(accused(2, 6, "Bob", "Eve"));
    }

    @Test
    void suspiciousAndTrustingObserversDepartFromTheIdealInTheDirectionOfTheirBias() {
        InferenceParameters ideal = InferenceParameters.ideal();
        SocialMind idealMind = Games.faithful("Alice", ideal);
        SocialMind suspicious = Games.faithful("Alice", ideal.withBias(new InferenceBias(0.8, 0.0, 0.0, 0.0)));
        SocialMind trusting = Games.faithful("Alice", ideal.withBias(new InferenceBias(0.0, 0.8, 0.0, 0.0)));
        feed(idealMind);
        feed(suspicious);
        feed(trusting);
        double pIdeal = idealMind.roleBeliefs().pTraitor("Bob");
        double pSusp = suspicious.roleBeliefs().pTraitor("Bob");
        double pTrust = trusting.roleBeliefs().pTraitor("Bob");
        assertThat(pIdeal).isGreaterThan(2.0 / 7.0);
        assertThat(pSusp).isGreaterThan(pIdeal + 0.02);
        assertThat(pTrust).isLessThan(pIdeal - 0.02);
    }

    @Test
    void confirmationBiasDiscountsEvidenceAgainstTheFirstImpression() {
        InferenceParameters ideal = InferenceParameters.ideal();
        SocialMind idealMind = Games.faithful("Alice", ideal);
        SocialMind confirmatory = Games.faithful("Alice", ideal.withBias(new InferenceBias(0.0, 0.0, 0.9, 0.0)));
        double[] drop = new double[2];
        SocialMind[] minds = {idealMind, confirmatory};
        for (int k = 0; k < 2; k++) {
            SocialMind m = minds[k];
            // First impression: two of Bob's claims prove false.
            m.witness(publicClaim(1, 1, "Bob", "c1", Proposition.act(EventType.ACCUSED, "Eve", "Fred", true)));
            m.witness(claimResolved(1, 2, "Bob", "c1", false));
            m.witness(publicClaim(1, 3, "Bob", "c2", Proposition.act(EventType.ACCUSED, "Fred", "Eve", true)));
            m.witness(claimResolved(1, 4, "Bob", "c2", false));
            double before = logit(m.roleBeliefs().pTraitor("Bob"));
            // Then disconfirming evidence: two later claims prove true.
            m.witness(publicClaim(2, 5, "Bob", "c3", Proposition.act(EventType.ACCUSED, "Dan", "Hal", true)));
            m.witness(claimResolved(2, 6, "Bob", "c3", true));
            m.witness(publicClaim(2, 7, "Bob", "c4", Proposition.act(EventType.ACCUSED, "Hal", "Dan", true)));
            m.witness(claimResolved(2, 8, "Bob", "c4", true));
            drop[k] = before - logit(m.roleBeliefs().pTraitor("Bob"));
        }
        assertThat(drop[0]).isPositive();
        assertThat(drop[1]).isPositive().isLessThan(drop[0] * 0.8);
        assertThat(confirmatory.roleBeliefs().pTraitor("Bob")).isGreaterThan(idealMind.roleBeliefs().pTraitor("Bob"));
    }

    @Test
    void primacyWeightsTheFirstEvidenceAboutAPlayerMore() {
        InferenceParameters ideal = InferenceParameters.ideal();
        SocialMind idealMind = Games.faithful("Alice", ideal);
        SocialMind primed = Games.faithful("Alice", ideal.withBias(new InferenceBias(0.0, 0.0, 0.0, 1.0)));
        idealMind.witness(silent(1, 1, "Bob"));
        primed.witness(silent(1, 1, "Bob"));
        // Silence is weak evidence (its direction is set by the table); primacy makes the first piece move more.
        double prior = logit(2.0 / 7.0);
        double movedIdeal = Math.abs(logit(idealMind.roleBeliefs().pTraitor("Bob")) - prior);
        double movedPrimed = Math.abs(logit(primed.roleBeliefs().pTraitor("Bob")) - prior);
        assertThat(movedIdeal).isPositive();
        assertThat(movedPrimed).isGreaterThan(movedIdeal * 1.2);
    }

    private static double logit(double p) {
        return Math.log(p / (1 - p));
    }

    @Test
    void idealObserverHasNoBias() {
        assertThat(InferenceParameters.ideal().bias().allOff()).isTrue();
        assertThat(InferenceParameters.defaults().bias().allOff()).isFalse();
    }
}
