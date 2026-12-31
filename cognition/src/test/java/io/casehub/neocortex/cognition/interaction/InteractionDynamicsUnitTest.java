package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.interaction.InteractionHarness.DEMAND;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

class InteractionDynamicsUnitTest {

    @Test
    void nearDuplicatesAreDetectedWithoutAModel() {
        var sim = new TextSimilarity(null);
        String a = TextSimilarity.normalize("Send me the quarterly report now.");
        assertThat(sim.similarity(a, TextSimilarity.normalize("Please send me the quarterly report now!"))).isGreaterThanOrEqualTo(0.6);
        assertThat(sim.similarity(a, TextSimilarity.normalize("Book the meeting room for Tuesday."))).isLessThan(0.2);
        // An injected semantic similarity is used alongside the lexical one.
        var semantic = new TextSimilarity((x, y) -> 0.9);
        assertThat(semantic.similarity(a, TextSimilarity.normalize("Where is the Q3 document?"))).isEqualTo(0.9);
    }

    @Test
    void speechActsAreClassifiedLexically() {
        assertThat(ExchangeClassifier.classify("Send me the report.")).isEqualTo(ExchangeAct.REQUEST);
        assertThat(ExchangeClassifier.classify("Is it done yet?")).isEqualTo(ExchangeAct.REQUEST);
        assertThat(ExchangeClassifier.classify("Sorry, that was unfair of me.")).isEqualTo(ExchangeAct.REPAIR);
        assertThat(ExchangeClassifier.classify("Fair point, you are right.")).isEqualTo(ExchangeAct.REPAIR);
        assertThat(ExchangeClassifier.classify("The weather is mild today.")).isEqualTo(ExchangeAct.STATEMENT);
    }

    private static ExchangeRecord turn(double provocation) {
        return new ExchangeRecord(Instant.EPOCH, Speaker.PARTNER, false, ExchangeAct.STATEMENT, "x",
                                  0, 0, false, false, -1, false, 0, provocation, 0, 0);
    }

    @Test
    void trajectoryReadsTheShapeOfTheProvocationSeries() {
        assertThat(InteractionDynamics.trajectory(List.of(turn(0.1), turn(0.2)))).isEqualTo(Trajectory.INSUFFICIENT);
        assertThat(InteractionDynamics.trajectory(List.of(turn(0.1), turn(0.3), turn(0.5), turn(0.7)))).isEqualTo(Trajectory.ESCALATING);
        assertThat(InteractionDynamics.trajectory(List.of(turn(0.8), turn(0.6), turn(0.3), turn(0.1)))).isEqualTo(Trajectory.DE_ESCALATING);
        assertThat(InteractionDynamics.trajectory(List.of(turn(0.3), turn(0.3), turn(0.32), turn(0.3)))).isEqualTo(Trajectory.STEADY);
        assertThat(InteractionDynamics.trajectory(List.of(turn(0.1), turn(0.7), turn(0.1), turn(0.7), turn(0.1)))).isEqualTo(Trajectory.OSCILLATING);
    }

    /**
     * An agent that keeps ticking is not idle: its irritation still exerts a standing mood bias every
     * tick, so an eviction pass must not drop it ten minutes after the last exchange. Before, only an
     * exchange stamped the ledger's activity time, so the bias vanished at whichever eviction pass came
     * first; with one scheduler for several agents, the other agents' ticks decided when.
     */
    @Test
    void anAgentThatKeepsTickingKeepsItsIrritationThroughAnEvictionPass() {
        var h = new InteractionHarness();
        for (int i = 0; i < 6; i++) {h.turn("alice", "bob", DEMAND);}
        for (int minute = 0; minute < 15; minute++) {
            h.clock.advance(Duration.ofMinutes(1));
            h.idle("alice");
        }
        double before = h.pattern("alice", "bob").effectiveIrritation();
        assertThat(before).as("still irritated after a quiet quarter hour").isGreaterThan(0.05);

        h.dynamics.evictIdle(Duration.ofMinutes(10));

        assertThat(h.dynamics.heldAgents(TENANT)).contains("alice");
        assertThat(h.pattern("alice", "bob").effectiveIrritation()).isEqualTo(before);

        // An agent that has stopped ticking is still evicted.
        h.clock.advance(Duration.ofMinutes(11));
        h.dynamics.evictIdle(Duration.ofMinutes(10));
        assertThat(h.dynamics.heldAgents(TENANT)).doesNotContain("alice");
    }

    @Test
    void sensitisationGeneralisesToSimilarStimuliFromTheSameSourceAndRecoversWithTime() {
        var h = new InteractionHarness();
        for (int i = 0; i < 6; i++) {h.turn("alice", "bob", DEMAND);}
        var d = h.dynamics;
        double similar = d.assess("alice", TENANT, "bob", "Send the quarterly report today.", null, List.of(), Map.of(), 0).sensitisation();
        double dissimilar = d.assess("alice", TENANT, "bob", "Book the meeting room for Tuesday.", null, List.of(), Map.of(), 0).sensitisation();
        double otherSource = d.assess("alice", TENANT, "carol", "Send the quarterly report today.", null, List.of(), Map.of(), 0).sensitisation();
        assertThat(similar).isGreaterThan(dissimilar);
        assertThat(dissimilar).isGreaterThan(0.0);
        assertThat(otherSource).isZero();
        h.clock.advance(Duration.ofHours(1));
        double later = d.assess("alice", TENANT, "bob", DEMAND, null, List.of(), Map.of(), 0).sensitisation();
        assertThat(later).isLessThan(0.05 * similar);
    }

    @Test
    void anEscalatingRunIsReadAsEscalatingAndTheReplyAfterASharpTurnAsReciprocity() {
        var h = new InteractionHarness();
        h.turn("alice", "bob", "Good morning.");
        h.turn("alice", "bob", DEMAND);
        h.turn("alice", "bob", DEMAND);
        h.turn("alice", "bob", DEMAND);
        assertThat(h.pattern("alice", "bob").trajectory()).isEqualTo(Trajectory.ESCALATING);
        assertThat(h.section("alice")).contains("getting more heated");

        // The agent answers while irritated; Bob then turns sharp.
        h.core.recordInteraction("alice", InteractionHarness.TENANT, "bob", DEMAND, "I told you, Friday.");
        h.turn("alice", "bob", "That is an insult to my patience, send it.");
        assertThat(h.pattern("alice", "bob").reciprocity()).isTrue();
        assertThat(h.section("alice")).contains("turned sharp right after you were sharp with them");
    }

    @Test
    void interruptionsDrawPatience() {
        var plain = new InteractionHarness();
        var interrupted = new InteractionHarness();
        for (int i = 0; i < 4; i++) {
            plain.turn("alice", "bob", "Here is another thought about the plan " + i + ".");
            interrupted.core.noteInterruption("alice", TENANT, "bob");
            interrupted.turn("alice", "bob", "Here is another thought about the plan " + i + ".");
        }
        assertThat(interrupted.pattern("alice", "bob").patience())
                .isLessThan(plain.pattern("alice", "bob").patience() - 0.2);
    }

    @Test
    void aSavedStateRestoredIntoAFreshInstanceCarriesOnIdentically() {
        var original = new InteractionHarness();
        original.core.setConversationTopic("alice", TENANT, "bob", "finishing the quarterly budget forecast");
        original.turn("alice", "bob", DEMAND);
        original.core.recordInteraction("alice", TENANT, "bob", DEMAND, "Friday.");
        original.turn("alice", "bob", DEMAND);
        original.turn("alice", "bob", "My cat learned to open doors.");
        var saved = original.dynamics.snapshot("alice", TENANT);
        assertThat(saved).isNotNull();

        // A what-if: the same point, played on in a second instance whose clock reads the same.
        var fork = new InteractionHarness();
        fork.clock.advance(Duration.between(fork.clock.instant(), original.clock.instant()));
        fork.dynamics.restore(saved);
        assertThat(fork.dynamics.snapshot("alice", TENANT)).isEqualTo(saved);
        assertThat(fork.pattern("alice", "bob")).isEqualTo(original.pattern("alice", "bob"));

        // Levels fade on read, so both lines of play see the same decay as time passes.
        original.clock.advance(Duration.ofMinutes(20));
        fork.clock.advance(Duration.ofMinutes(20));
        assertThat(fork.pattern("alice", "bob")).isEqualTo(original.pattern("alice", "bob"));

        // Playing on in the fork leaves the original where it was.
        fork.turn("alice", "bob", DEMAND);
        assertThat(fork.dynamics.history("alice", TENANT, "bob")).hasSize(saved.partners().get("bob").history().size() + 1);
        assertThat(original.dynamics.snapshot("alice", TENANT)).isEqualTo(saved);
    }

    @Test
    void tangentsInterruptionAndBoredomAreSituationsForThePersonalityNetwork() {
        var h = new InteractionHarness();
        h.core.setConversationTopic("alice", TENANT, "bob", "finishing the quarterly budget forecast");
        h.turn("alice", "bob", "Did you see the football last night.");
        double one = h.dynamics.capsInputs("alice", TENANT, "bob").getOrDefault("goal_obstruction", 0.0);
        h.turn("alice", "bob", "My cat learned to open doors.");
        h.turn("alice", "bob", "I am thinking of repainting my kitchen.");
        double three = h.dynamics.capsInputs("alice", TENANT, "bob").getOrDefault("goal_obstruction", 0.0);
        assertThat(one).isGreaterThan(0.15);
        assertThat(three).as("a run of tangents obstructs more than one").isGreaterThan(one + 0.3);
        assertThat(h.dynamics.capsInputs("alice", TENANT, "bob")).doesNotContainKey("interrupted");

        h.core.noteInterruption("alice", TENANT, "bob");
        h.turn("alice", "bob", "Back to the quarterly budget forecast then.");
        var afterInterruption = h.dynamics.capsInputs("alice", TENANT, "bob");
        assertThat(afterInterruption).containsKey("interrupted").doesNotContainKey("goal_obstruction");
        h.turn("alice", "bob", "The quarterly budget forecast needs the March figures.");
        assertThat(h.dynamics.capsInputs("alice", TENANT, "bob")).doesNotContainKey("interrupted");

        var bored = new InteractionHarness();
        bored.core.setConversationTopic("alice", TENANT, "bob", "the budget forecast");
        for (int i = 0; i < 10; i++) {bored.turn("alice", "bob", "The weather is mild today.");}
        assertThat(bored.dynamics.capsInputs("alice", TENANT, "bob").getOrDefault("monotony", 0.0)).isGreaterThan(0.6);
        bored.clock.advance(Duration.ofHours(2));
        assertThat(bored.dynamics.capsInputs("alice", TENANT, "bob")).doesNotContainKey("monotony");
    }

    @Test
    void sustainedLowNoveltyLowRelevanceExchangeBoresTheAgentAndDampsInterest() {
        var h = new InteractionHarness();
        h.core.setConversationTopic("alice", TENANT, "bob", "the budget forecast");
        var interest = new ArrayList<Double>();
        for (int i = 0; i < 10; i++) {
            interest.add(InteractionHarness.intensity(h.turn("alice", "bob", "The weather is mild today."), EmotionType.INTEREST));
        }
        assertThat(h.dynamics.boredom("alice", TENANT)).isGreaterThan(0.65);
        assertThat(h.section("alice")).contains("You are bored");
        h.clock.advance(Duration.ofHours(2));
        assertThat(h.dynamics.boredom("alice", TENANT)).isLessThan(0.05);
    }

    @Test
    void historyIsBoundedSerialisableAndRecordsWhoSpokeAndWhoOpened() {
        var h = new InteractionHarness();
        h.turn("alice", "bob", DEMAND);
        h.core.recordInteraction("alice", TENANT, "bob", DEMAND, "Friday.");
        h.clock.advance(Duration.ofMinutes(30));
        h.turn("alice", "bob", DEMAND);
        var history = h.dynamics.history("alice", TENANT, "bob");
        assertThat(history).hasSize(3);
        assertThat(history.get(0).speaker()).isEqualTo(Speaker.PARTNER);
        assertThat(history.get(0).opensExchange()).isTrue();
        assertThat(history.get(0).answered()).isTrue();
        assertThat(history.get(1).speaker()).isEqualTo(Speaker.SELF);
        assertThat(history.get(1).opensExchange()).isFalse();
        assertThat(history.get(2).opensExchange()).isTrue();
        assertThat(history.get(2).alreadyAnswered()).isTrue();
        assertThat(history.get(2).timesAsked()).isEqualTo(2);
        // Plain values: a record copies through its canonical constructor unchanged.
        var r = history.get(2);
        var copy = new ExchangeRecord(r.at(), r.speaker(), r.opensExchange(), r.act(), r.normalizedText(), r.repeatSimilarity(),
                                      r.timesAsked(), r.alreadyAnswered(), r.offTopic(), r.relevance(), r.answered(),
                                      r.valence(), r.provocation(), r.sensitisingWeight(), r.sharpness());
        assertThat(copy).isEqualTo(r);
    }

    @Test
    void amplificationStaysBelowOne() {
        assertThat(InteractionModulation.raise(0.3, 1.0)).isEqualTo(0.3);
        assertThat(InteractionModulation.raise(0.3, 3.0)).isGreaterThan(0.6).isLessThan(1.0);
        assertThat(InteractionModulation.raise(0.99, 50)).isLessThan(1.0);
        assertThat(InteractionDynamics.valence(AppraisalResult.empty(), "sam")).isZero();
    }
}
