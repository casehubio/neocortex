package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Eight players, two traitors (Bob, Carol), five rounds. Alice is a faithful observer with the default
 * (mildly human) biases; Bob is a traitor observer. Prints a belief table per round.
 */
class ScriptedTraitorsGameTest {

    private final InMemorySocialInference si = new InMemorySocialInference();
    private final List<String> alive = new ArrayList<>(Games.EIGHT);
    private long t = 0;

    private void pub(SocialEvent e) {
        for (String p : List.of("Alice", "Bob")) {
            if (alive.contains(p)) {
                si.witness(p, e);
            }
        }
        if (e.type() == EventType.MURDERED || e.type() == EventType.BANISHED_REVEALED) {
            alive.remove(e.target());
        }
    }

    private void each(Consumer<SocialEvent> c, SocialEvent... es) {
        for (SocialEvent e : es) c.accept(e);
    }

    @Test
    void fiveRoundGame() {
        si.register("Alice", Games.SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        si.register("Bob", Games.SETUP, ObserverKnowledge.traitor("Bob", Games.TRAITORS), InferenceParameters.defaults());
        StringBuilder out = new StringBuilder();

        // Round 1: breakfast discussion, no banishment. Gina alone sees Bob and Carol conferring.
        each(this::pub, accused(1, ++t, "Carol", "Hal"), defended(1, ++t, "Bob", "Carol"),
             accused(1, ++t, "Dan", "Carol"), silent(1, ++t, "Eve"));
        si.witness("Bob", conferred(1, ++t, "Bob", "Carol", List.of("Gina")));
        pub(murdered(1, ++t, "Dan"));
        table(out, 1);

        // Round 2: Gina tells Alice what she saw; Bob tells Gina and Fred he never conferred with Carol.
        si.hear("Alice", "Gina", conferred(1, 5, "Bob", "Carol", List.of("Gina")));
        si.witness("Bob", claim(2, ++t, "Bob", "b1", Proposition.act(EventType.CONFERRED, "Bob", "Carol", false), List.of("Gina", "Fred")));
        each(this::pub, accused(2, ++t, "Carol", "Hal"), accused(2, ++t, "Gina", "Bob"),
             voted(2, ++t, "Carol", "Hal"), voted(2, ++t, "Bob", "Hal"), voted(2, ++t, "Eve", "Hal"),
             voted(2, ++t, "Fred", "Hal"), voted(2, ++t, "Hal", "Carol"), voted(2, ++t, "Gina", "Bob"),
             voted(2, ++t, "Alice", "Carol"), banished(2, ++t, "Hal", Role.FAITHFUL));
        ExposureReport bobAfterClaim = si.exposure("Bob");
        pub(murdered(2, ++t, "Gina"));
        table(out, 2);
        BeliefExplanation bobWhy2 = si.explain("Alice", "Bob", 4);
        BeliefExplanation eveWhy2 = si.explain("Alice", "Eve", 4);

        // Round 3: Fred goes after Carol; Carol defends Bob; Eve switches after Carol speaks.
        each(this::pub, accused(3, ++t, "Fred", "Carol"), defended(3, ++t, "Carol", "Bob"), accused(3, ++t, "Bob", "Fred"),
             voteChanged(3, ++t, "Eve", "Fred", "Carol"),
             voted(3, ++t, "Bob", "Fred"), voted(3, ++t, "Carol", "Fred"), voted(3, ++t, "Eve", "Fred"),
             voted(3, ++t, "Fred", "Carol"), voted(3, ++t, "Alice", "Carol"), banished(3, ++t, "Fred", Role.FAITHFUL));
        table(out, 3);

        // Round 4: the table turns on Carol; Bob votes with the decided majority against his fellow traitor.
        each(this::pub, accused(4, ++t, "Alice", "Carol"), accused(4, ++t, "Eve", "Carol"),
             voted(4, ++t, "Alice", "Carol"), voted(4, ++t, "Eve", "Carol"), voted(4, ++t, "Bob", "Carol", true),
             voted(4, ++t, "Carol", "Eve"), banished(4, ++t, "Carol", Role.TRAITOR));
        table(out, 4);
        BeliefExplanation bobWhy = si.explain("Alice", "Bob", 12);

        // Round 5: final three.
        each(this::pub, accused(5, ++t, "Bob", "Eve"), voted(5, ++t, "Alice", "Bob"), voted(5, ++t, "Eve", "Bob"),
             voted(5, ++t, "Bob", "Eve"));
        table(out, 5);
        pub(banished(5, ++t, "Bob", Role.TRAITOR));

        out.append("EXPLAIN after round 2: ").append(bobWhy2.render()).append('\n');
        out.append("EXPLAIN after round 2: ").append(eveWhy2.render()).append('\n');
        for (BeliefExplanation x : List.of(bobWhy2, eveWhy2, bobWhy)) {
            out.append("CONTRIBUTIONS ").append(x.subject()).append(String.format(Locale.ROOT, " p=%.4f%n", x.probability()));
            for (EvidenceContribution c : x.contributions()) {
                out.append(String.format(Locale.ROOT, "  %+.3f %s%n", c.logLikelihoodRatio(), c.description()));
            }
        }
        out.append("SECOND ORDER after round 5 (Alice's estimate of what Eve thinks):");
        for (String y : List.of("Alice", "Bob")) {
            out.append(String.format(Locale.ROOT, " %s=%.2f", y, si.secondOrderBeliefs("Alice").estimate("Eve", y)));
        }
        out.append('\n');
        AllianceReport ar = si.alliances("Alice");
        ar.blocs().forEach(b -> out.append("BLOC ").append(b.members()).append(" rounds=").append(b.rounds()).append('\n'));
        ar.sayDoMismatches().forEach(m -> out.append("SAYDO ").append(m.description()).append('\n'));
        ar.voteSwitches().forEach(v -> out.append("SWITCH ").append(v.actor()).append(" -> ").append(v.newTarget())
                .append(" after ").append(v.afterSpeaker()).append('\n'));
        ar.betrayals().forEach(b -> out.append("BETRAYAL ").append(b.betrayer()).append(" -> ").append(b.betrayed()).append('\n'));
        System.out.println(out);

        // Testimony and the murders of their accusers put Bob and Carol on top for Alice by round 2.
        assertThat(bobWhy2.probability()).isGreaterThan(0.5);
        assertThat(eveWhy2.probability()).isLessThan(bobWhy2.probability());
        RoleBeliefs r4 = si.roleBeliefs("Alice");
        assertThat(r4.pTraitor("Carol")).isEqualTo(1.0);
        assertThat(r4.pTraitor("Bob")).isGreaterThan(r4.pTraitor("Eve"));
        assertThat(bobWhy.contributions()).anySatisfy(c -> assertThat(c.description()).contains("defended Carol, who was revealed a traitor"));
        // Bob's lie to Gina is contradicted by what she saw; Fred saw nothing.
        assertThat(bobAfterClaim.story().contradictedPairs()).isEqualTo(1);
        assertThat(bobAfterClaim.of("Gina").suspicionOfMe()).isGreaterThan(bobAfterClaim.of("Fred").suspicionOfMe());
    }

    private void table(StringBuilder out, int round) {
        RoleBeliefs a = si.roleBeliefs("Alice");
        out.append(String.format(Locale.ROOT, "ROUND %d  Alice (faithful) P(traitor):", round));
        for (PlayerBelief b : a.players()) {
            if (!b.player().equals("Alice")) {
                out.append(String.format(Locale.ROOT, " %s=%.2f%s", b.player(), b.pTraitor(), b.alive() ? "" : "+"));
            }
        }
        out.append('\n');
        ExposureReport e = si.exposure("Bob");
        out.append(String.format(Locale.ROOT, "ROUND %d  Bob (traitor) exposure mean=%.2f max=%.2f strain=%d consistency=%.2f |",
                round, e.mean(), e.max(), e.story().strain(), e.story().consistency()));
        for (ExposureEntry x : e.entries()) {
            out.append(String.format(Locale.ROOT, " %s:%.2f", x.holder(), x.suspicionOfMe()));
        }
        out.append('\n');
    }
}
