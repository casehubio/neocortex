package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class PerceptionTest {

    @Test
    void observersWhoSawDifferentThingsDisagree() {
        SocialMind alice = Games.faithful("Alice");
        SocialMind dan = Games.faithful("Dan");
        SocialEvent secret = conferred(1, 1, "Bob", "Carol", List.of("Alice"));
        alice.witness(secret);
        alice.witness(conferred(1, 3, "Bob", "Carol", List.of("Alice")));
        SocialEvent pub = accused(1, 2, "Eve", "Fred");
        alice.witness(pub);
        dan.witness(pub);
        assertThat(alice.roleBeliefs().pTraitor("Bob")).isGreaterThan(dan.roleBeliefs().pTraitor("Bob") + 0.03);
    }

    @Test
    void testimonyFromASuspectedTellerCountsForLess() {
        // Shared history: two of Hal's claims proved false, so Alice suspects Hal. Both traitors are still unknown.
        SocialMind base = Games.faithful("Alice");
        base.witness(publicClaim(1, 1, "Hal", "h1", Proposition.act(EventType.ACCUSED, "Eve", "Gina", true)));
        base.witness(claimResolved(1, 2, "Hal", "h1", false));
        base.witness(publicClaim(1, 3, "Hal", "h2", Proposition.act(EventType.ACCUSED, "Gina", "Eve", true)));
        base.witness(claimResolved(1, 4, "Hal", "h2", false));
        SocialMindSnapshot snap = base.snapshot();
        assertThat(base.roleBeliefs().pTraitor("Hal")).isGreaterThan(base.roleBeliefs().pTraitor("Eve"));


        SocialMind witnessed = SocialMind.restore(snap);
        witnessed.witness(voted(2, 5, "Fred", "Dan"));
        SocialMind fromEve = SocialMind.restore(snap);
        fromEve.hear("Eve", voted(2, 5, "Fred", "Dan"));
        SocialMind fromHal = SocialMind.restore(snap);
        fromHal.hear("Hal", voted(2, 5, "Fred", "Dan"));

        double dW = Math.abs(witnessed.roleBeliefs().pTraitor("Dan") - base.roleBeliefs().pTraitor("Dan"));
        double dEve = Math.abs(fromEve.roleBeliefs().pTraitor("Dan") - base.roleBeliefs().pTraitor("Dan"));
        double dHal = Math.abs(fromHal.roleBeliefs().pTraitor("Dan") - base.roleBeliefs().pTraitor("Dan"));
        assertThat(dW).isGreaterThan(dEve);
        assertThat(dEve).isGreaterThan(dHal);
    }
}
