package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class JointBeliefTest {

    @Test
    void faithfulObserverStartsAtTheConstraintPrior() {
        SocialMind m = Games.faithful("Alice");
        RoleBeliefs b = m.roleBeliefs();
        assertThat(b.pTraitor("Alice")).isEqualTo(0.0);
        for (String p : Games.EIGHT) {
            if (!p.equals("Alice")) {
                assertThat(b.pTraitor(p)).isCloseTo(2.0 / 7.0, within(1e-12));
                assertThat(b.of(p).prior()).isCloseTo(2.0 / 7.0, within(1e-12));
            }
        }
    }

    @Test
    void traitorObserverKnowsEveryRole() {
        RoleBeliefs b = Games.traitor("Bob").roleBeliefs();
        assertThat(b.pTraitor("Carol")).isEqualTo(1.0);
        assertThat(b.pTraitor("Bob")).isEqualTo(1.0);
        assertThat(b.pTraitor("Alice")).isEqualTo(0.0);
        assertThat(b.of("Alice").certain()).isTrue();
    }

    @Test
    void murderedPlayerIsCertainlyFaithfulAndOthersRise() {
        SocialMind m = Games.faithful("Alice");
        m.witness(murdered(1, 1, "Dan"));
        RoleBeliefs b = m.roleBeliefs();
        assertThat(b.pTraitor("Dan")).isEqualTo(0.0);
        assertThat(b.of("Dan").certain()).isTrue();
        assertThat(b.of("Dan").alive()).isFalse();
        assertThat(b.pTraitor("Eve")).isCloseTo(2.0 / 6.0, within(1e-9));
    }

    @Test
    void revealPropagatesBackwardToEarlierDefenceAndAcrossToEveryoneElse() {
        SocialMind m = Games.faithful("Alice");
        m.witness(defended(1, 1, "Bob", "Carol"));
        double bobBefore = m.roleBeliefs().pTraitor("Bob");
        double eveBefore = m.roleBeliefs().pTraitor("Eve");
        m.witness(banished(1, 2, "Carol", Role.TRAITOR));
        RoleBeliefs after = m.roleBeliefs();
        assertThat(after.pTraitor("Carol")).isEqualTo(1.0);
        // Nothing new about Bob happened, but his earlier defence is re-read through the joint.
        assertThat(after.pTraitor("Bob")).isGreaterThan(bobBefore + 0.05);
        // One traitor slot is filled: everyone else becomes less suspect.
        assertThat(after.pTraitor("Eve")).isLessThan(eveBefore);
        assertThat(after.pTraitor("Bob")).isGreaterThan(after.pTraitor("Eve"));
    }

    @Test
    void marginalsSumToTraitorCount() {
        SocialMind m = Games.faithful("Alice");
        m.witness(accused(1, 1, "Bob", "Dan"));
        m.witness(voted(1, 2, "Bob", "Dan"));
        m.witness(defended(1, 3, "Eve", "Fred"));
        double sum = m.roleBeliefs().players().stream().mapToDouble(PlayerBelief::pTraitor).sum();
        assertThat(sum).isCloseTo(2.0, within(1e-9));
    }

    @Test
    void ownActsAreNotEvidenceToOneself() {
        SocialMind m = Games.faithful("Alice");
        m.witness(defended(1, 1, "Alice", "Bob"));
        assertThat(m.roleBeliefs().pTraitor("Bob")).isCloseTo(2.0 / 7.0, within(1e-12));
    }

    @Test
    void accusingAnInnocentObserverRaisesSuspicionOfTheAccuser() {
        SocialMind m = Games.faithful("Alice");
        m.witness(accused(1, 1, "Hal", "Alice"));
        assertThat(m.roleBeliefs().pTraitor("Hal")).isGreaterThan(2.0 / 7.0);
    }
}
