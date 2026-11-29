package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The two classes of constant in the likelihood table, as set out in
 * {@code docs/research/2026-12-01-social-inference-evidence.md}:
 * <ul>
 *   <li>structural evidence, which follows from the rules of the game alone and must be computed exactly;</li>
 *   <li>behavioural evidence, whose default strength is bounded by what human deception detection allows.</li>
 * </ul>
 */
class EvidenceBasisTest {

    // ------------------------------------------------------------------ behavioural bounds

    /**
     * Bond &amp; DePaulo (2006): lies are judged deceptive 47% of the time and truths 61% truthful, so a judgement
     * "deceptive" carries a likelihood ratio of about 0.47 / 0.39 = 1.21 and a judgement "truthful" about
     * 0.61 / 0.53 = 1.15. A faithful player's accusation, vote or defence is such a judgement; the default
     * ratio for what it says about its target is kept within 1.25 either way.
     */
    @Test
    void faithfulJudgementsCarryNoMoreThanNearChanceDeceptionDetectionAllows() {
        LikelihoodTable t = LikelihoodTable.defaults();
        double bound = 1.25;
        assertThat(t.accused().ft() / t.accused().ff()).isBetween(1.0, bound);
        assertThat(t.voted().ft() / t.voted().ff()).isBetween(1.0, bound);
        assertThat(t.votedForced().ft() / t.votedForced().ff()).isBetween(1.0, bound);
        assertThat(t.defended().ff() / t.defended().ft()).isBetween(1.0, bound);
    }

    /** Ibraheem, Gates, DeNero &amp; Griffiths (2020): the hidden team spoke more, not less. */
    @Test
    void silenceIsNotReadAsIncriminating() {
        LikelihoodTable t = LikelihoodTable.defaults();
        assertThat(t.silent().t()).isLessThanOrEqualTo(t.silent().f());
    }

    // ------------------------------------------------------------------ structural: role claims

    /**
     * "Dan is a traitor" proving false is the same fact as Dan being faithful. Its content about the speaker is
     * already in the joint through the accusation the claim made, re-read once Dan's role is known.
     */
    @Test
    void aResolvedRoleClaimSettlesItsSubjectExactlyAsAReveal() {
        SocialMind resolved = Games.faithful("Alice");
        SocialMind revealed = Games.faithful("Alice");
        for (SocialMind m : List.of(resolved, revealed)) {
            m.witness(accused(1, 1, "Eve", "Hal"));
            m.witness(publicClaim(1, 2, "Hal", "h1", Proposition.role("Dan", Role.TRAITOR)));
        }
        resolved.witness(claimResolved(1, 3, "Hal", "h1", false));
        revealed.witness(banished(1, 3, "Dan", Role.FAITHFUL));
        assertThat(resolved.roleBeliefs().pTraitor("Dan")).isEqualTo(0.0);
        for (String p : Games.EIGHT) {
            assertThat(resolved.roleBeliefs().pTraitor(p)).as(p)
                    .isCloseTo(revealed.roleBeliefs().pTraitor(p), within(1e-12));
        }
    }

    @Test
    void aRoleClaimProvedTrueSettlesItsSubjectToo() {
        SocialMind m = Games.faithful("Alice");
        m.witness(publicClaim(1, 1, "Hal", "h1", Proposition.role("Dan", Role.TRAITOR)));
        m.witness(claimResolved(1, 2, "Hal", "h1", true));
        assertThat(m.roleBeliefs().pTraitor("Dan")).isEqualTo(1.0);
    }

    /** "I am faithful", proved false, can only mean the speaker is a traitor. */
    @Test
    void aSelfClaimOfFaithfulnessProvedFalseRevealsTheSpeaker() {
        SocialMind m = Games.faithful("Alice");
        m.witness(publicClaim(1, 1, "Hal", "h1", Proposition.role("Hal", Role.FAITHFUL)));
        m.witness(claimResolved(1, 2, "Hal", "h1", false));
        assertThat(m.roleBeliefs().pTraitor("Hal")).isEqualTo(1.0);
    }

    /** Once the subject's role is known, the claim's resolution is entailed and must add nothing. */
    @Test
    void resolvingARoleClaimWhoseSubjectIsKnownAddsNoEvidence() {
        SocialMind m = Games.faithful("Alice");
        m.witness(publicClaim(1, 1, "Hal", "h1", Proposition.role("Dan", Role.TRAITOR)));
        m.witness(banished(1, 2, "Dan", Role.FAITHFUL));
        double[] before = marginals(m);
        m.witness(claimResolved(1, 3, "Hal", "h1", false));
        double[] after = marginals(m);
        for (int i = 0; i < before.length; i++) {
            assertThat(after[i]).as(Games.EIGHT.get(i)).isCloseTo(before[i], within(1e-12));
        }
    }

    // ------------------------------------------------------------------ structural: the joint is exact

    /**
     * An independent enumeration of every role assignment, applying the documented factors (accusation, vote,
     * murder with its hard part and victim-choice part), agrees with the module to 1e-12.
     */
    @Test
    void murderRevealAndVotesMatchABruteForceEnumeration() {
        List<String> players = List.of("X", "A", "B", "C", "D", "E");
        GameSetup setup = new GameSetup(players, 2);
        SocialMind m = new SocialMind(setup, ObserverKnowledge.faithful("X"), InferenceParameters.ideal());
        m.witness(accused(1, 1, "A", "B"));
        m.witness(voted(1, 2, "C", "B"));
        m.witness(accused(1, 3, "D", "B"));
        m.witness(murdered(1, 4, "D"));
        m.witness(banished(2, 5, "E", Role.FAITHFUL));
        m.witness(defended(2, 6, "A", "C"));

        LikelihoodTable t = LikelihoodTable.defaults();
        double beta = t.murderAccuserBoost();
        double[] mass = new double[players.size()];
        double total = 0;
        for (int i = 1; i < players.size(); i++) {
            for (int j = i + 1; j < players.size(); j++) {
                boolean[] tr = new boolean[players.size()];
                tr[i] = true;
                tr[j] = true;
                int a = 1, b = 2, c = 3, d = 4, e = 5;
                if (tr[d] || tr[e]) {
                    continue; // murdered and revealed-faithful players are not traitors
                }
                double w = t.accused().value(tr[a], tr[b]) * t.voted().value(tr[c], tr[b])
                           * t.accused().value(tr[d], tr[b]);
                // Victim choice among the living faithful before the murder: X, D, E and the faithful of A, B, C.
                // A, C and D have accused or voted against B, so they weigh 1 + beta when B is a traitor.
                double sum = 0;
                double victim = 0;
                for (int u = 0; u < players.size(); u++) {
                    if (tr[u]) {
                        continue;
                    }
                    boolean accusedATraitor = (u == a || u == c || u == d) && tr[b];
                    double omega = 1 + (accusedATraitor ? beta : 0);
                    sum += omega;
                    if (u == d) {
                        victim = omega;
                    }
                }
                w *= victim / sum;
                w *= t.defended().value(tr[a], tr[c]);
                total += w;
                mass[i] += w;
                mass[j] += w;
            }
        }
        for (int i = 0; i < players.size(); i++) {
            assertThat(m.roleBeliefs().pTraitor(players.get(i))).as(players.get(i))
                    .isCloseTo(mass[i] / total, within(1e-12));
        }
    }

    // ------------------------------------------------------------------ fitting hook

    /** Cells fitted from counts are Beta(1/2, 1/2) posterior means of each act's rate per opportunity. */
    @Test
    void likelihoodCellsCanBeFittedFromCounts() {
        DyadLikelihood d = DyadLikelihood.fromCounts(9, 100, 19, 100, 4, 50, 0, 20);
        assertThat(d.ff()).isCloseTo(9.5 / 101, within(1e-12));
        assertThat(d.ft()).isCloseTo(19.5 / 101, within(1e-12));
        assertThat(d.tf()).isCloseTo(4.5 / 51, within(1e-12));
        assertThat(d.tt()).isCloseTo(0.5 / 21, within(1e-12));
        MonadLikelihood s = MonadLikelihood.fromCounts(30, 100, 2, 10);
        assertThat(s.f()).isCloseTo(30.5 / 101, within(1e-12));
        assertThat(s.t()).isCloseTo(2.5 / 11, within(1e-12));
    }

    private static double[] marginals(SocialMind m) {
        return m.roleBeliefs().players().stream().mapToDouble(PlayerBelief::pTraitor).toArray();
    }
}
