package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class TrustAndAllianceTest {

    @Test
    void betrayalAfterSustainedAllianceCostsMoreTrustThanTheAllianceBuilt() {
        SocialMind alice = Games.faithful("Alice");
        double start = alice.alliances().trust("Dan", "Eve");
        alice.witness(defended(1, 1, "Eve", "Dan"));
        alice.witness(conferred(1, 2, "Eve", "Dan", List.of("Alice")));
        alice.witness(defended(2, 3, "Eve", "Dan"));
        alice.witness(defended(3, 4, "Eve", "Dan"));
        double built = alice.alliances().trust("Dan", "Eve");
        alice.witness(voted(4, 5, "Eve", "Dan"));
        double after = alice.alliances().trust("Dan", "Eve");
        assertThat(built - start).isPositive();
        assertThat(built - after).isGreaterThan(built - start);

        AllianceReport r = alice.alliances();
        assertThat(r.betrayals()).hasSize(1);
        Betrayal b = r.betrayals().get(0);
        assertThat(b.betrayer()).isEqualTo("Eve");
        assertThat(b.betrayed()).isEqualTo("Dan");
        assertThat(b.priorCooperation()).hasSize(4);
        assertThat(b.defection().event().type()).isEqualTo(EventType.VOTED);
    }

    @Test
    void hostileActWithoutPriorAllianceIsNotABetrayalAndCostsLess() {
        SocialMind alice = Games.faithful("Alice");
        alice.witness(voted(1, 1, "Eve", "Dan"));
        assertThat(alice.alliances().betrayals()).isEmpty();
        assertThat(alice.alliances().trust("Dan", "Eve")).isEqualTo(0.5 * 0.75);
    }

    @Test
    void allianceAndVotingBlocAreReportedWithSupport() {
        SocialMind alice = Games.faithful("Alice");
        for (int r = 1; r <= 3; r++) {
            String target = r == 1 ? "Hal" : r == 2 ? "Gina" : "Fred";
            alice.witness(voted(r, r * 10, "Dan", target));
            alice.witness(voted(r, r * 10 + 1, "Eve", target));
            alice.witness(defended(r, r * 10 + 2, "Dan", "Eve"));
            alice.witness(defended(r, r * 10 + 3, "Eve", "Dan"));
        }
        AllianceReport rep = alice.alliances();
        assertThat(rep.alliances()).anySatisfy(a -> {
            assertThat(List.of(a.a(), a.b())).containsExactlyInAnyOrder("Dan", "Eve");
            assertThat(a.supporting()).isNotEmpty();
        });
        assertThat(rep.blocs()).anySatisfy(b -> {
            assertThat(b.members()).containsExactly("Dan", "Eve");
            assertThat(b.rounds()).containsExactly(1, 2, 3);
            assertThat(b.supporting()).hasSize(6);
        });
    }

    @Test
    void sayDoMismatchAndVoteSwitchAreStructures() {
        SocialMind alice = Games.faithful("Alice");
        alice.witness(defended(1, 1, "Dan", "Eve"));
        alice.witness(accused(1, 2, "Gina", "Fred"));
        alice.witness(voteChanged(1, 3, "Dan", "Eve", "Gina"));
        alice.witness(voted(1, 4, "Dan", "Eve"));
        AllianceReport rep = alice.alliances();
        assertThat(rep.sayDoMismatches()).singleElement().satisfies(m -> {
            assertThat(m.actor()).isEqualTo("Dan");
            assertThat(m.statement().event().type()).isEqualTo(EventType.DEFENDED);
            assertThat(m.vote().event().type()).isEqualTo(EventType.VOTED);
        });
        assertThat(rep.voteSwitches()).singleElement().satisfies(v -> assertThat(v.afterSpeaker()).isEqualTo("Gina"));
    }
}
