package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExplanationAndSpiTest {

    @Test
    void topContributionForADefenderOfARevealedTraitorIsTheDefence() {
        SocialMind m = Games.faithful("Alice");
        m.witness(defended(1, 1, "Bob", "Carol"));
        m.witness(silent(1, 2, "Eve"));
        m.witness(banished(1, 3, "Carol", Role.TRAITOR));
        BeliefExplanation x = m.explain("Bob", 3);
        assertThat(x.contributions().get(0).source().event().type()).isEqualTo(EventType.DEFENDED);
        assertThat(x.contributions().get(0).description()).isEqualTo("Bob defended Carol, who was revealed a traitor");
        assertThat(x.contributions().get(0).logLikelihoodRatio()).isPositive();
        assertThat(x.render()).startsWith("You think Bob").contains("defended Carol");
    }

    @Test
    void murderIsDecisiveForTheVictim() {
        SocialMind m = Games.faithful("Alice");
        m.witness(murdered(1, 1, "Dan"));
        EvidenceContribution c = m.explain("Dan", 1).contributions().get(0);
        assertThat(c.decisive()).isTrue();
        assertThat(c.logLikelihoodRatio()).isNegative().isInfinite();
        assertThat(m.explain("Dan", 1).render()).contains("certainly faithful").contains("was murdered");
    }

    @Test
    void observersAreIsolatedInTheSpi() {
        SocialInference si = new InMemorySocialInference();
        si.register("Alice", Games.SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.ideal());
        si.register("Dan", Games.SETUP, ObserverKnowledge.faithful("Dan"), InferenceParameters.ideal());
        si.witness("Alice", accused(1, 1, "Bob", "Alice"));
        assertThat(si.roleBeliefs("Dan").pTraitor("Bob")).isEqualTo(2.0 / 7.0, org.assertj.core.api.Assertions.within(1e-12));
        assertThat(si.roleBeliefs("Alice").pTraitor("Bob")).isGreaterThan(2.0 / 7.0);
        assertThat(si.explainAll("Alice", 2)).first().satisfies(e -> assertThat(e.subject()).isEqualTo("Bob"));
        assertThatThrownBy(() -> si.roleBeliefs("Eve")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void impossibleEvidenceIsRejectedWithoutCorruptingState() {
        SocialMind m = Games.traitor("Bob");
        assertThatThrownBy(() -> m.witness(murdered(1, 1, "Carol"))).isInstanceOf(IllegalStateException.class);
        assertThat(m.roleBeliefs().pTraitor("Carol")).isEqualTo(1.0);
        assertThat(m.log()).isEmpty();
    }
}
