package io.casehub.neocortex.social.inference;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class SnapshotTest {

    private static SocialMind played() {
        SocialMind m = Games.faithful("Alice", InferenceParameters.defaults());
        m.witness(accused(1, 1, "Bob", "Dan"));
        m.witness(conferred(1, 2, "Bob", "Carol", List.of("Alice")));
        m.hear("Eve", defended(1, 3, "Gina", "Hal"));
        m.witness(publicClaim(1, 4, "Fred", "c1", Proposition.role("Dan", Role.TRAITOR)));
        m.witness(voted(1, 5, "Bob", "Dan"));
        m.witness(banished(1, 6, "Dan", Role.FAITHFUL));
        return m;
    }

    @Test
    void forkAppliesTwoContinuationsAndLeavesTheOriginalUntouched() {
        SocialMind original = played();
        SocialMindSnapshot snap = original.snapshot();
        RoleBeliefs atFork = original.roleBeliefs();

        SocialMind left = SocialMind.restore(snap);
        SocialMind right = SocialMind.restore(snap);
        assertThat(left.roleBeliefs()).isEqualTo(atFork);

        left.witness(banished(2, 7, "Bob", Role.TRAITOR));
        right.witness(murdered(2, 7, "Bob"));

        assertThat(left.roleBeliefs().pTraitor("Bob")).isEqualTo(1.0);
        assertThat(right.roleBeliefs().pTraitor("Bob")).isEqualTo(0.0);
        assertThat(left.roleBeliefs().pTraitor("Carol")).isNotEqualTo(right.roleBeliefs().pTraitor("Carol"));
        assertThat(original.roleBeliefs()).isEqualTo(atFork);
        assertThat(original.snapshot()).isEqualTo(snap);
    }

    @Test
    void sameEventStreamGivesIdenticalState() {
        SocialMind a = played();
        SocialMind b = played();
        assertThat(a.roleBeliefs()).isEqualTo(b.roleBeliefs());
        assertThat(a.secondOrderBeliefs()).isEqualTo(b.secondOrderBeliefs());
        assertThat(a.alliances()).isEqualTo(b.alliances());
        assertThat(a.exposure()).isEqualTo(b.exposure());
    }

    @Test
    void snapshotRoundTripsThroughJackson() throws Exception {
        SocialMind m = played();
        ObjectMapper om = new ObjectMapper();
        String json = om.writeValueAsString(m.snapshot());
        SocialMindSnapshot back = om.readValue(json, SocialMindSnapshot.class);
        assertThat(back).isEqualTo(m.snapshot());
        SocialMind restored = SocialMind.restore(back);
        assertThat(restored.roleBeliefs()).isEqualTo(m.roleBeliefs());
        assertThat(restored.explain("Bob", 3)).isEqualTo(m.explain("Bob", 3));
    }
}
