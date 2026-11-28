package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Evidence generated from the likelihood table itself (so the ideal observer's model is correctly specified):
 * the ideal observer converges on the truth.
 */
class ConvergenceTest {

    /** Rejection-sample acts so that P(actor, target, type) is proportional to the table cell for their roles. */
    static List<SocialEvent> diagnosticEvents(List<String> players, Set<String> traitors, int count, long seed) {
        LikelihoodTable t = LikelihoodTable.defaults();
        Random rnd = new Random(seed);
        List<SocialEvent> out = new ArrayList<>();
        EventType[] types = {EventType.ACCUSED, EventType.DEFENDED, EventType.VOTED};
        while (out.size() < count) {
            String a = players.get(rnd.nextInt(players.size()));
            String b = players.get(rnd.nextInt(players.size()));
            if (a.equals(b)) {
                continue;
            }
            EventType type = types[rnd.nextInt(types.length)];
            DyadLikelihood d = switch (type) {
                case ACCUSED -> t.accused();
                case DEFENDED -> t.defended();
                default -> t.voted();
            };
            double max = Math.max(Math.max(d.ff(), d.ft()), Math.max(d.tf(), d.tt()));
            double p = d.value(traitors.contains(a), traitors.contains(b)) / max;
            if (rnd.nextDouble() >= p) {
                continue;
            }
            int round = out.size() / 20 + 1;
            long time = out.size();
            out.add(switch (type) {
                case ACCUSED -> SocialEvent.accused(round, time, a, b);
                case DEFENDED -> SocialEvent.defended(round, time, a, b);
                default -> SocialEvent.voted(round, time, a, b);
            });
        }
        return out;
    }

    @Test
    void idealObserverConvergesOnTheTruth() {
        List<SocialEvent> events = diagnosticEvents(Games.EIGHT, Games.TRAITORS, 600, 42L);
        SocialMind alice = Games.faithful("Alice");
        double earlyScore = 0;
        int i = 0;
        for (SocialEvent e : events) {
            alice.witness(e);
            if (++i == 30) {
                earlyScore = truthLogScore(alice.roleBeliefs());
            }
        }
        RoleBeliefs b = alice.roleBeliefs();
        assertThat(b.pTraitor("Bob")).isGreaterThan(0.9);
        assertThat(b.pTraitor("Carol")).isGreaterThan(0.9);
        for (String p : Games.EIGHT) {
            if (!Games.TRAITORS.contains(p)) {
                assertThat(b.pTraitor(p)).isLessThan(0.1);
            }
        }
        assertThat(truthLogScore(b)).isGreaterThan(earlyScore);
    }

    static double truthLogScore(RoleBeliefs b) {
        double s = 0;
        for (PlayerBelief pb : b.players()) {
            double p = Games.TRAITORS.contains(pb.player()) ? pb.pTraitor() : 1 - pb.pTraitor();
            s += Math.log(Math.max(p, 1e-12));
        }
        return s;
    }
}
