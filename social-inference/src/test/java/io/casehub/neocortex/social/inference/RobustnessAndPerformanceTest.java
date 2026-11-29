package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RobustnessAndPerformanceTest {

    /** A mixed, seeded stream of every event type, keeping the game consistent with the true roles. */
    static List<PerceivedEvent> mixedStream(List<String> players, Set<String> traitors, int count, long seed) {
        Random rnd = new Random(seed);
        List<String> alive = new ArrayList<>(players);
        List<PerceivedEvent> out = new ArrayList<>();
        int claim = 0;
        List<String[]> openClaims = new ArrayList<>();
        while (out.size() < count) {
            int round = out.size() / 25 + 1;
            long time = out.size();
            String a = alive.get(rnd.nextInt(alive.size()));
            String b = alive.get(rnd.nextInt(alive.size()));
            int kind = rnd.nextInt(12);
            SocialEvent e = null;
            if (!a.equals(b)) {
                e = switch (kind) {
                    case 0, 1 -> SocialEvent.accused(round, time, a, b);
                    case 2 -> SocialEvent.defended(round, time, a, b);
                    case 3, 4 -> SocialEvent.voted(round, time, a, b, rnd.nextBoolean());
                    case 5 -> SocialEvent.conferred(round, time, a, b, List.of(alive.get(0)));
                    case 6 -> SocialEvent.voteChanged(round, time, a, b, alive.get(rnd.nextInt(alive.size())));
                    case 7 -> SocialEvent.silent(round, time, a);
                    case 8 -> {
                        String id = "c" + (claim++);
                        Role claimed = rnd.nextBoolean() ? Role.TRAITOR : Role.FAITHFUL;
                        openClaims.add(new String[]{id, a, b, claimed.name()});
                        yield SocialEvent.publicClaim(round, time, a, id, Proposition.role(b, claimed));
                    }
                    case 9 -> {
                        if (openClaims.isEmpty()) yield null;
                        String[] c = openClaims.remove(0);
                        // A role claim resolves by the truth: its resolution is the subject's role (structural).
                        boolean truth = traitors.contains(c[2]) == Role.valueOf(c[3]).equals(Role.TRAITOR);
                        yield SocialEvent.claimResolved(round, time, c[1], c[0], truth);
                    }
                    case 10 -> {
                        // Murder a living faithful player, keeping at least 3 alive faithful.
                        List<String> f = alive.stream().filter(p -> !traitors.contains(p)).toList();
                        if (f.size() <= 3) yield null;
                        String v = f.get(rnd.nextInt(f.size()));
                        alive.remove(v);
                        yield SocialEvent.murdered(round, time, v);
                    }
                    default -> {
                        if (alive.size() <= traitors.size() + 3 || !rnd.nextBoolean()) yield null;
                        String v = alive.get(rnd.nextInt(alive.size()));
                        if (traitors.contains(v) && alive.stream().filter(traitors::contains).count() <= 1) yield null;
                        alive.remove(v);
                        yield SocialEvent.banished(round, time, v, traitors.contains(v) ? Role.TRAITOR : Role.FAITHFUL);
                    }
                };
            }
            if (e != null) {
                String teller = rnd.nextInt(6) == 0 && e.type() != EventType.CLAIM && e.type() != EventType.CLAIM_RESOLVED
                                && e.type() != EventType.MURDERED && e.type() != EventType.BANISHED_REVEALED
                                ? alive.get(rnd.nextInt(alive.size())) : null;
                out.add(new PerceivedEvent(e, teller));
            }
        }
        return out;
    }

    @Test
    void noNaNAndMarginalsSumCorrectlyAfter200Events() {
        SocialMind m = new SocialMind(Games.SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        for (PerceivedEvent p : mixedStream(Games.EIGHT, Games.TRAITORS, 200, 7L)) {
            if (p.event().type() == EventType.MURDERED && p.event().target().equals("Alice")) {
                continue;
            }
            m.observe("Alice".equals(p.teller()) ? PerceivedEvent.witnessed(p.event()) : p);
        }
        RoleBeliefs b = m.roleBeliefs();
        double sum = 0;
        for (PlayerBelief pb : b.players()) {
            assertThat(pb.pTraitor()).isNotNaN().isBetween(0.0, 1.0);
            sum += pb.pTraitor();
        }
        assertThat(sum).isCloseTo(2.0, within(1e-9));
        m.secondOrderBeliefs().beliefs().forEach(s -> assertThat(s.estimate()).isNotNaN().isBetween(0.0, 1.0));
        m.exposure().entries().forEach(s -> assertThat(s.suspicionOfMe()).isNotNaN());
        for (String p : Games.EIGHT) {
            m.explain(p, 5).contributions().forEach(c -> assertThat(c.logLikelihoodRatio()).isNotNaN());
        }
    }

    @Test
    void twentyFivePlayersFourTraitorsUpdatesWellUnderASecond() {
        List<String> players = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            players.add(String.format("P%02d", i));
        }
        Set<String> traitors = new TreeSet<>(List.of("P03", "P11", "P17", "P22"));
        GameSetup setup = new GameSetup(players, 4);
        SocialMind m = new SocialMind(setup, ObserverKnowledge.faithful("P00"), InferenceParameters.defaults());
        List<PerceivedEvent> stream = mixedStream(players, traitors, 200, 11L);
        long worst = 0;
        long total = 0;
        int n = 0;
        for (PerceivedEvent p : stream) {
            if (p.event().type() == EventType.MURDERED && p.event().target().equals("P00")) {
                continue;
            }
            long t0 = System.nanoTime();
            m.observe("P00".equals(p.teller()) ? PerceivedEvent.witnessed(p.event()) : p);
            long dt = System.nanoTime() - t0;
            worst = Math.max(worst, dt);
            total += dt;
            n++;
        }
        long q0 = System.nanoTime();
        m.roleBeliefs();
        m.secondOrderBeliefs();
        m.exposure();
        m.alliances();
        long queries = System.nanoTime() - q0;
        long e0 = System.nanoTime();
        m.explain("P03", 5);
        long explain = System.nanoTime() - e0;
        long s0 = System.nanoTime();
        SocialMind.restore(m.snapshot());
        long replay = System.nanoTime() - s0;
        System.out.printf("PERF n=25 k=4 hypotheses(observer)=%d events=%d mean=%.3fms worst=%.3fms queries=%.3fms explain=%.3fms replay=%.3fms%n",
                10626, n, total / 1e6 / n, worst / 1e6, queries / 1e6, explain / 1e6, replay / 1e6);
        assertThat(worst).isLessThan(1_000_000_000L);
        double sum = m.roleBeliefs().players().stream().mapToDouble(PlayerBelief::pTraitor).sum();
        assertThat(sum).isCloseTo(4.0, within(1e-9));
    }

    @Test
    void enumerationLimitIsEnforced() {
        List<String> players = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            players.add("P" + i);
        }
        GameSetup setup = new GameSetup(players, 8);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new SocialMind(setup, ObserverKnowledge.faithful("P0"), InferenceParameters.defaults()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("enumeration limit");
    }
}
