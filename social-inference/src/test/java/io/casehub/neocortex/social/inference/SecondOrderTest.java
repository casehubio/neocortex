package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class SecondOrderTest {

    @Test
    void secondOrderStartsAtTheHoldersPrior() {
        SocialMind alice = Games.faithful("Alice");
        // If Dan is faithful he believes 2/7 of each other; if a traitor he knows. Alice's mixture is 2/7 for her.
        double aboutMe = alice.secondOrderBeliefs().estimate("Dan", "Alice");
        assertThat(aboutMe).isLessThan(2.0 / 7.0);   // the traitor branch knows Alice is faithful
        assertThat(alice.secondOrderBeliefs().of("Dan", "Alice").displayed()).isCloseTo(2.0 / 7.0,
                org.assertj.core.api.Assertions.within(1e-9));
    }

    @Test
    void secondOrderEstimateTracksAPlayersVotes() {
        SocialMind alice = Games.faithful("Alice");
        double before = alice.secondOrderBeliefs().estimate("Dan", "Eve");
        alice.witness(voted(1, 1, "Dan", "Eve"));
        double afterOne = alice.secondOrderBeliefs().estimate("Dan", "Eve");
        alice.witness(voted(2, 2, "Dan", "Eve"));
        double afterTwo = alice.secondOrderBeliefs().estimate("Dan", "Eve");
        assertThat(afterOne).isGreaterThan(before);
        assertThat(afterTwo).isGreaterThan(afterOne);
        // Dan's estimated view of Fred, whom he did not vote against, barely moves.
        assertThat(alice.secondOrderBeliefs().estimate("Dan", "Fred")).isLessThan(afterTwo);
    }

    @Test
    void whatOthersThinkOfMeFollowsTheirAccusations() {
        SocialMind bob = Games.traitor("Bob");
        double before = bob.exposure().of("Eve").suspicionOfMe();
        bob.witness(accused(1, 1, "Eve", "Bob"));
        assertThat(bob.exposure().of("Eve").suspicionOfMe()).isGreaterThan(before);
        // Fellow traitors are not listed as exposure.
        assertThat(bob.exposure().entries()).noneMatch(e -> e.holder().equals("Carol"));
    }

    @Test
    void traitorExposureRisesWhenItsClaimConflictsWithWhatAListenerSaw() {
        SocialMind bob = Games.traitor("Bob");
        // Bob accused Fred in front of Eve only.
        bob.witness(accused(1, 1, "Bob", "Fred").privately(List.of("Eve")));
        double eveBefore = bob.exposure().of("Eve").suspicionOfMe();
        double danBefore = bob.exposure().of("Dan").suspicionOfMe();
        // Bob tells Eve and Dan he never accused Fred.
        bob.witness(claim(1, 2, "Bob", "c1", Proposition.act(EventType.ACCUSED, "Bob", "Fred", false), List.of("Eve", "Dan")));
        ExposureReport r = bob.exposure();
        assertThat(r.of("Eve").suspicionOfMe()).isGreaterThan(eveBefore + 0.1);
        assertThat(r.of("Dan").suspicionOfMe()).isCloseTo(danBefore, org.assertj.core.api.Assertions.within(0.02));
        assertThat(r.story().contradictedPairs()).isEqualTo(1);
        assertThat(r.story().consistency()).isEqualTo(0.5);
        assertThat(r.story().claims().get(0).contradictedFor()).containsExactly("Eve");
    }

    @Test
    void lyingCostAccumulates() {
        SocialMind bob = Games.traitor("Bob");
        bob.witness(claim(1, 1, "Bob", "c1", Proposition.role("Dan", Role.TRAITOR), List.of("Eve")));
        bob.witness(claim(1, 2, "Bob", "c2", Proposition.role("Dan", Role.FAITHFUL), List.of("Fred")));
        int strainAfterConflict = bob.exposure().story().strain();
        bob.witness(murdered(1, 3, "Dan"));
        // Dan's murder shows he was faithful: the claim to Eve is now contradicted for her.
        ExposureReport r = bob.exposure();
        assertThat(strainAfterConflict).isEqualTo(1);
        assertThat(r.story().strain()).isGreaterThan(strainAfterConflict);
    }
}
