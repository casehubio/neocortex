package io.casehub.neocortex.social.inference;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Shields and nights with no murder, checked against an independent brute-force enumeration of every role
 * assignment. The model enumerated here is the one in the rationale document, table "Nights": the traitors aim
 * at one living faithful player, chosen with weight 1 + beta·[accused a traitor], never at a player whose real
 * shield they know of; a shielded target survives and no one dies; if the rules allow it, the traitors abstain
 * with probability a. Shields the observer does not know of are held independently of role, so a night that no
 * known shield can explain carries no evidence about roles.
 */
class ShieldNightTest {

    private static final List<String> SIX = List.of("X", "A", "B", "C", "D", "E");
    private static final List<String> SEVEN = List.of("X", "A", "B", "C", "D", "E", "F");

    // ------------------------------------------------------------------ independent enumeration

    /** What the brute force knows about one night. */
    private record NightSpec(long alive, long[] accusedBy, double[] sigma, long[] traitorsKnow,
                             int victim, int attempted, boolean mayAbstain, double abstain) {
    }

    private static double omega(int u, long h, long[] accusedBy, double beta) {
        return 1.0 + ((accusedBy[u] & h) != 0 ? beta : 0.0);
    }

    /** P(night outcome | h), or 0 if impossible. {@code -1} when no known shield could explain it anywhere. */
    private static double nightL(NightSpec s, long h, double beta) {
        long known = 0;
        for (int u = 0; u < s.sigma.length; u++) {
            if (s.sigma[u] == 1.0 && (s.traitorsKnow[u] & h) != 0) {
                known |= 1L << u;
            }
        }
        long cand = s.alive & ~h & ~known;
        double z = 0;
        for (int u = 0; u < 63; u++) {
            if ((cand & (1L << u)) != 0) {
                z += omega(u, h, s.accusedBy, beta);
            }
        }
        if (s.victim >= 0) {
            if ((h & (1L << s.victim)) != 0 || s.sigma[s.victim] == 1.0) {
                return 0;
            }
            return omega(s.victim, h, s.accusedBy, beta) / z;
        }
        if (s.attempted >= 0) {
            if ((cand & (1L << s.attempted)) == 0) {
                return 0;
            }
            return omega(s.attempted, h, s.accusedBy, beta) / z;
        }
        double k = 0;
        for (int u = 0; u < s.sigma.length; u++) {
            if ((cand & (1L << u)) != 0) {
                k += omega(u, h, s.accusedBy, beta) * s.sigma[u];
            }
        }
        k = z > 0 ? k / z : 0;
        return s.mayAbstain ? s.abstain + (1 - s.abstain) * k : k;
    }

    /** Marginals over all k-subsets with fixed bits, a dyadic factor list and night specs. */
    private static double[] brute(int n, int k, long fixedFaithful, long fixedTraitor, List<double[]> dyads,
                                  List<NightSpec> nights, double beta) {
        LikelihoodTable t = LikelihoodTable.defaults();
        List<Long> masks = new ArrayList<>();
        for (long h = 0; h < (1L << n); h++) {
            if (Long.bitCount(h) == k && (h & fixedFaithful) == 0 && (h & fixedTraitor) == fixedTraitor) {
                masks.add(h);
            }
        }
        // A night no known shield can explain in any surviving assignment is the unknown-shield case: uniform.
        double[] w = new double[masks.size()];
        for (int i = 0; i < w.length; i++) {
            long h = masks.get(i);
            double v = 1;
            for (double[] d : dyads) {
                // {kind (0 accused, 1 voted, 2 defended), actor, target}
                DyadLikelihood row = d[0] == 0 ? t.accused() : d[0] == 1 ? t.voted() : t.defended();
                v *= row.value((h & (1L << (int) d[1])) != 0, (h & (1L << (int) d[2])) != 0);
            }
            w[i] = v;
        }
        for (NightSpec s : nights) {
            double[] l = new double[w.length];
            boolean any = false;
            for (int i = 0; i < w.length; i++) {
                l[i] = nightL(s, masks.get(i), beta);
                any |= w[i] > 0 && l[i] > 0;
            }
            for (int i = 0; i < w.length; i++) {
                w[i] *= any ? l[i] : 1.0;
            }
        }
        double[] p = new double[n];
        double z = 0;
        for (int i = 0; i < w.length; i++) {
            z += w[i];
            for (int j = 0; j < n; j++) {
                if ((masks.get(i) & (1L << j)) != 0) {
                    p[j] += w[i];
                }
            }
        }
        for (int j = 0; j < n; j++) {
            p[j] /= z;
        }
        return p;
    }

    private static void assertMatches(SocialMind m, List<String> players, double[] expected) {
        for (int i = 0; i < players.size(); i++) {
            assertThat(m.roleBeliefs().pTraitor(players.get(i))).as(players.get(i))
                    .isCloseTo(expected[i], within(1e-12));
        }
    }

    private static long bits(int... is) {
        long m = 0;
        for (int i : is) {
            m |= 1L << i;
        }
        return m;
    }

    private static SocialMind mind(List<String> players, int k, boolean mayAbstain, ObserverKnowledge who) {
        return new SocialMind(new GameSetup(players, k, mayAbstain), who, InferenceParameters.ideal());
    }

    private static double[] sigma(int n, int... shielded) {
        double[] s = new double[n];
        for (int i : shielded) {
            s[i] = 1.0;
        }
        return s;
    }

    private static final double A_RATE = NightParameters.defaults().abstentionRate();
    private static final double Q = NightParameters.defaults().shieldClaimCredence();
    private static final double BETA = LikelihoodTable.defaults().murderAccuserBoost();

    /** Accusations by D of B and by A of C, so that victim choice depends on roles. */
    private static void accusations(SocialMind m) {
        m.witness(accused(1, 1, "D", "B"));
        m.witness(accused(1, 2, "A", "C"));
    }

    private static List<double[]> accusationDyads() {
        return List.of(new double[]{0, 4, 2}, new double[]{0, 1, 3});
    }

    private static long[] accusedBy(int n) {
        long[] a = new long[n];
        a[4] |= bits(2);
        a[1] |= bits(3);
        return a;
    }

    // ------------------------------------------------------------------ tests

    /** X saw A win a shield privately. A no-murder night, no abstention: A was the target, so A is faithful. */
    @Test
    void aShieldTheObserverKnowsOfMakesItsHolderFaithfulOnANoMurderNight() {
        SocialMind m = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(noMurder(1, 4));
        long[] tk = new long[6];
        tk[1] = bits(0, 1);
        double[] exp = brute(6, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), sigma(6, 1), tk, -1, -1, false, 0)), BETA);
        assertMatches(m, SIX, exp);
        assertThat(m.roleBeliefs().pTraitor("A")).isEqualTo(0.0);
    }

    @Test
    void withAbstentionAllowedTheSameNightIsStrongButNotCertainEvidence() {
        SocialMind m = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(noMurder(1, 4));
        long[] tk = new long[6];
        tk[1] = bits(0, 1);
        double[] exp = brute(6, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), sigma(6, 1), tk, -1, -1, true, A_RATE)), BETA);
        assertMatches(m, SIX, exp);
        assertThat(m.roleBeliefs().pTraitor("A")).isGreaterThan(0.0);
    }

    /** The traitors know a public shield and never aim at it, so that shield cannot explain the night. */
    @Test
    void aPublicShieldDoesNotExplainANoMurderNight() {
        for (boolean abstain : new boolean[]{false, true}) {
            SocialMind with = mind(SIX, 2, abstain, ObserverKnowledge.faithful("X"));
            SocialMind without = mind(SIX, 2, abstain, ObserverKnowledge.faithful("X"));
            for (SocialMind m : List.of(with, without)) {
                accusations(m);
                m.witness(shielded(1, 3, "A"));
            }
            with.witness(noMurder(1, 4));
            for (String p : SIX) {
                assertThat(with.roleBeliefs().pTraitor(p)).as(p)
                        .isCloseTo(without.roleBeliefs().pTraitor(p), within(1e-12));
            }
        }
    }

    /** The holder knows its own shield; another player who knows of no shield learns nothing about roles. */
    @Test
    void holdersViewAndOthersViewOfAPrivateShield() {
        SocialMind holder = mind(SIX, 2, false, ObserverKnowledge.faithful("A"));
        SocialMind other = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        SocialMind otherBefore = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        for (SocialMind m : List.of(holder, other, otherBefore)) {
            m.witness(accused(1, 1, "A", "C"));
            m.witness(accused(1, 2, "D", "B"));
        }
        holder.witness(shieldedPrivately(1, 3, "A", List.of()));
        holder.witness(noMurder(1, 4));
        other.witness(noMurder(1, 4));
        long[] acc = new long[6];
        acc[1] = bits(3);
        acc[4] = bits(2);
        long[] tk = new long[6];
        tk[1] = bits(1);
        double[] exp = brute(6, 2, bits(1), 0, List.of(new double[]{0, 4, 2}),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), acc, sigma(6, 1), tk, -1, -1, false, 0)), BETA);
        assertMatches(holder, SIX, exp);
        for (String p : SIX) {
            assertThat(other.roleBeliefs().pTraitor(p)).as(p)
                    .isCloseTo(otherBefore.roleBeliefs().pTraitor(p), within(1e-12));
        }
    }

    /** Two shields: the night says one of them was the target, a disjunction computed through the joint. */
    @Test
    void twoShieldsGiveADisjunction() {
        SocialMind m = mind(SEVEN, 2, false, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(shieldedPrivately(1, 4, "B", List.of("X")));
        m.witness(noMurder(1, 5));
        long[] tk = new long[7];
        tk[1] = bits(0, 1);
        tk[2] = bits(0, 2);
        double[] exp = brute(7, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5, 6), accusedBy(7), sigma(7, 1, 2), tk, -1, -1, false, 0)), BETA);
        assertMatches(m, SEVEN, exp);
        assertThat(m.roleBeliefs().pTraitor("A")).isGreaterThan(0.0);
        assertThat(m.roleBeliefs().pTraitor("B")).isGreaterThan(0.0);
    }

    /** A traitor's shield is never the cause: with a second shield, the second holder is the target. */
    @Test
    void aShieldHeldByATraitorIsNeverTheCause() {
        SocialMind m = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        knownTraitorA(m);
        m.witness(shieldedPrivately(2, 2, "A", List.of("X")));
        m.witness(shieldedPrivately(2, 3, "B", List.of("X")));
        m.witness(noMurder(2, 4));
        assertThat(m.roleBeliefs().pTraitor("B")).isEqualTo(0.0);

        // Only the traitor's shield: no known shield explains the night, which then says nothing about roles.
        SocialMind only = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        SocialMind ref = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        for (SocialMind s : List.of(only, ref)) {
            knownTraitorA(s);
            s.witness(accused(1, 2, "D", "B"));
        }
        only.witness(shieldedPrivately(2, 3, "A", List.of("X")));
        only.witness(noMurder(2, 4));
        for (String p : SIX) {
            assertThat(only.roleBeliefs().pTraitor(p)).as(p).isCloseTo(ref.roleBeliefs().pTraitor(p), within(1e-12));
        }
    }

    /** An unproved shield claim, then a no-murder night, under both abstention rules. */
    @Test
    void aShieldClaimThenANoMurderNight() {
        for (boolean abstain : new boolean[]{false, true}) {
            SocialMind m = mind(SIX, 2, abstain, ObserverKnowledge.faithful("X"));
            accusations(m);
            m.witness(publicClaim(1, 3, "A", "s1", Proposition.shield("A")));
            m.witness(noMurder(1, 4));
            double[] sg = new double[6];
            sg[1] = Q;
            double[] exp = brute(6, 2, bits(0), 0, accusationDyads(),
                    List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), sg, new long[6], -1, -1, abstain, A_RATE)), BETA);
            assertMatches(m, SIX, exp);
            if (!abstain) {
                assertThat(m.roleBeliefs().pTraitor("A")).isEqualTo(0.0);
            }
        }
    }

    /** A is alive and known to be a traitor: E's claim that A is a traitor proved true. */
    private static void knownTraitorA(SocialMind m) {
        m.witness(publicClaim(1, 0, "E", "r1", Proposition.role("A", Role.TRAITOR)));
        m.witness(claimResolved(1, 1, "E", "r1", true));
    }

    /** The claim later proved false: the night is re-read with no shield on A. */
    @Test
    void aShieldClaimProvedFalseRereadsTheNight() {
        SocialMind m = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(publicClaim(1, 3, "A", "s1", Proposition.shield("A")));
        m.witness(noMurder(1, 4));
        m.witness(claimResolved(2, 5, "A", "s1", false));
        double[] exp = brute(6, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), new double[6], new long[6], -1, -1, true, A_RATE)), BETA);
        assertMatches(m, SIX, exp);
        SocialMind t = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(t);
        t.witness(publicClaim(1, 3, "A", "s1", Proposition.shield("A")));
        t.witness(noMurder(1, 4));
        t.witness(claimResolved(2, 5, "A", "s1", true));
        double[] expTrue = brute(6, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), sigma(6, 1), new long[6], -1, -1, true, A_RATE)), BETA);
        assertMatches(t, SIX, expTrue);
    }

    /** A murder while A holds a private shield (A stays a candidate) and B a public one (B does not). */
    @Test
    void aMurderNightWithShieldsInPlay() {
        SocialMind m = mind(SEVEN, 2, false, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(shielded(1, 4, "B"));
        m.witness(murdered(1, 5, "D"));
        long[] tk = new long[7];
        tk[1] = bits(0, 1);
        tk[2] = -1L;
        double[] exp = brute(7, 2, bits(0), 0, accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5, 6), accusedBy(7), sigma(7, 1, 2), tk, 4, -1, false, 0)), BETA);
        assertMatches(m, SEVEN, exp);
    }

    /** A traitor who knows only itself learns who its partner aimed at. */
    @Test
    void aTraitorObserverConditionsOnTheTarget() {
        SocialMind m = new SocialMind(new GameSetup(SIX, 2, false), ObserverKnowledge.traitor("X", Set.of("X")),
                InferenceParameters.ideal());
        accusations(m);
        m.witness(noMurderAfterTargeting(1, 3, "D", List.of("X")));
        double[] exp = brute(6, 2, 0, bits(0), accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), new double[6], new long[6], -1, 4, false, 0)), BETA);
        assertMatches(m, SIX, exp);
        assertThat(m.roleBeliefs().pTraitor("D")).isEqualTo(0.0);
    }

    /** A later reveal is read through the joint together with the night. */
    @Test
    void aLaterRevealIsReadTogetherWithTheNight() {
        SocialMind m = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(noMurder(1, 4));
        m.witness(banished(2, 5, "C", Role.TRAITOR));
        long[] tk = new long[6];
        tk[1] = bits(0, 1);
        double[] exp = brute(6, 2, bits(0), bits(3), accusationDyads(),
                List.of(new NightSpec(bits(0, 1, 2, 3, 4, 5), accusedBy(6), sigma(6, 1), tk, -1, -1, true, A_RATE)), BETA);
        assertMatches(m, SIX, exp);
    }

    /** A reveal that rules out every known-shield explanation leaves the unknown-shield one: not a contradiction. */
    @Test
    void aRevealThatRulesOutTheKnownShieldLeavesAnUnknownOne() {
        SocialMind m = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        SocialMind ref = mind(SIX, 2, false, ObserverKnowledge.faithful("X"));
        for (SocialMind s : List.of(m, ref)) {
            accusations(s);
        }
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(noMurder(1, 4));
        assertThat(m.roleBeliefs().pTraitor("A")).isEqualTo(0.0);
        m.witness(banished(2, 5, "A", Role.TRAITOR));
        ref.witness(banished(2, 5, "A", Role.TRAITOR));
        for (String p : SIX) {
            assertThat(m.roleBeliefs().pTraitor(p)).as(p).isCloseTo(ref.roleBeliefs().pTraitor(p), within(1e-12));
        }
    }

    /** The night is structural: biases do not touch it. */
    @Test
    void biasesDoNotApplyToNights() {
        SocialMind ideal = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        SocialMind biased = new SocialMind(new GameSetup(SIX, 2, true), ObserverKnowledge.faithful("X"),
                InferenceParameters.ideal().withBias(new InferenceBias(0.8, 0.0, 0.8, 0.8)));
        for (SocialMind m : List.of(ideal, biased)) {
            m.witness(shieldedPrivately(1, 1, "A", List.of("X")));
            m.witness(noMurder(1, 2));
        }
        for (String p : SIX) {
            assertThat(biased.roleBeliefs().pTraitor(p)).as(p).isCloseTo(ideal.roleBeliefs().pTraitor(p), within(1e-12));
        }
    }

    @Test
    void explanationDescribesTheNight() {
        SocialMind m = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(noMurder(1, 4));
        BeliefExplanation e = m.explain("A", 3);
        assertThat(e.contributions()).anySatisfy(c -> assertThat(c.description()).contains("no one was murdered"));
    }

    // ------------------------------------------------------------------ snapshots

    private static SocialMind playedWithShields() {
        SocialMind m = mind(SIX, 2, true, ObserverKnowledge.faithful("X"));
        accusations(m);
        m.witness(shieldedPrivately(1, 3, "A", List.of("X")));
        m.witness(publicClaim(1, 4, "B", "s1", Proposition.shield("B")));
        m.witness(noMurder(1, 5));
        m.witness(claimResolved(2, 6, "B", "s1", false));
        m.witness(shielded(2, 7, "C"));
        m.witness(murdered(2, 8, "D"));
        return m;
    }

    @Test
    void snapshotWithShieldsRoundTrips() throws Exception {
        SocialMind m = playedWithShields();
        ObjectMapper om = new ObjectMapper();
        SocialMindSnapshot back = om.readValue(om.writeValueAsString(m.snapshot()), SocialMindSnapshot.class);
        assertThat(back).isEqualTo(m.snapshot());
        SocialMind r = SocialMind.restore(back);
        assertThat(r.roleBeliefs()).isEqualTo(m.roleBeliefs());
        assertThat(r.explain("A", 3)).isEqualTo(m.explain("A", 3));
    }

    /** A snapshot written before this change has no rule flag and no night parameters; it restores as before. */
    @Test
    void aSnapshotFromBeforeTheChangeRestores() throws Exception {
        SocialMind m = Games.faithful("Alice", InferenceParameters.defaults());
        m.witness(accused(1, 1, "Bob", "Dan"));
        m.witness(murdered(1, 2, "Dan"));
        ObjectMapper om = new ObjectMapper();
        ObjectNode tree = om.valueToTree(m.snapshot());
        ((ObjectNode) tree.get("setup")).remove("traitorsMayAbstain");
        ((ObjectNode) tree.get("parameters")).remove("night");
        SocialMindSnapshot old = om.treeToValue(tree, SocialMindSnapshot.class);
        assertThat(old).isEqualTo(m.snapshot());
        assertThat(SocialMind.restore(old).roleBeliefs()).isEqualTo(m.roleBeliefs());
    }

    @Test
    void largestGameWithShieldsStaysWithinTheBound() {
        List<String> players = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            players.add(String.format("P%02d", i));
        }
        SocialMind m = new SocialMind(new GameSetup(players, 4), ObserverKnowledge.faithful("P00"),
                InferenceParameters.defaults());
        long worst = 0;
        int victim = 1;
        for (int r = 1; r <= 8; r++) {
            List<SocialEvent> round = new ArrayList<>();
            for (int j = 0; j < 10; j++) {
                round.add(accused(r, r * 100L + j, players.get(5 + (r + j) % 20), players.get(5 + (r * 3 + j) % 20)));
            }
            round.add(shieldedPrivately(r, r * 100L + 50, players.get(5 + r), List.of("P00")));
            round.add(publicClaim(r, r * 100L + 51, players.get(6 + r), "s" + r, Proposition.shield(players.get(6 + r))));
            round.add(r % 2 == 0 ? noMurder(r, r * 100L + 60) : murdered(r, r * 100L + 60, players.get(victim++)));
            for (SocialEvent e : round) {
                if (e.type() == EventType.ACCUSED && e.actor().equals(e.target())) {
                    continue;
                }
                long t0 = System.nanoTime();
                m.witness(e);
                worst = Math.max(worst, System.nanoTime() - t0);
            }
        }
        long t0 = System.nanoTime();
        SocialMind.restore(m.snapshot());
        long replay = System.nanoTime() - t0;
        System.out.printf("PERF shields n=25 k=4 worst=%.3fms replay=%.3fms%n", worst / 1e6, replay / 1e6);
        assertThat(worst).isLessThan(1_000_000_000L);
        double sum = m.roleBeliefs().players().stream().mapToDouble(PlayerBelief::pTraitor).sum();
        assertThat(sum).isCloseTo(4.0, within(1e-9));
    }
}
