package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;

import static io.casehub.neocortex.cognition.interaction.InteractionHarness.DEMAND;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.NEUTRAL_REMARK;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.angerFamily;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The bounded forms of the interaction mechanisms: irritation and patience approach their limits
 * with diminishing steps, the anger amplifiers share one bounded gain, and a neutral remark is not
 * turned into anger however irritated and impatient the agent is.
 */
class BoundedInteractionDynamicsTest {

    @Test
    void irritationKeepsRisingOverFiftyProvocationsButStaysClearOfTheCeiling() {
        var h = new InteractionHarness();
        var irritation = new ArrayList<Double>();
        var patience = new ArrayList<Double>();
        for (int i = 0; i < 50; i++) {
            h.turn("alice", "bob", DEMAND, Duration.ofMinutes(1));
            irritation.add(h.pattern("alice", "bob").partnerIrritation());
            patience.add(h.pattern("alice", "bob").patience());
        }
        System.out.printf("[bounded] partner irritation at 1/5/10/20/50: %.3f %.3f %.3f %.3f %.3f; patience %.3f %.3f %.3f %.3f %.3f%n",
                          irritation.get(0), irritation.get(4), irritation.get(9), irritation.get(19), irritation.get(49),
                          patience.get(0), patience.get(4), patience.get(9), patience.get(19), patience.get(49));
        for (int i = 1; i < 50; i++) {
            assertThat(irritation.get(i)).as("irritation after %d", i + 1)
                                         .isGreaterThanOrEqualTo(irritation.get(i - 1) - 1e-9).isLessThan(1.0);
            assertThat(patience.get(i)).as("patience after %d", i + 1).isGreaterThan(0.0);
        }
        assertThat(irritation.get(49)).isGreaterThan(irritation.get(4)).isLessThan(0.9);
        assertThat(patience.get(49)).isLessThan(patience.get(4)).isGreaterThan(0.0);
    }

    @Test
    void theAmplifiersShareOneBoundedGain() {
        assertThat(InteractionModulation.sharedExtra(0.0, 0.0, 0.0)).isZero();
        assertThat(InteractionModulation.sharedExtra(0.6)).isCloseTo(0.6, org.assertj.core.data.Offset.offset(1e-12));
        assertThat(InteractionModulation.sharedExtra(1.0, 1.0, 0.5)).isLessThanOrEqualTo(InteractionModulation.AMPLIFICATION_HEADROOM);
        assertThat(InteractionModulation.sharedExtra(0.5, 0.5)).isGreaterThan(0.5).isLessThan(1.0);
        // Relative to the emotion's own intensity: a faint emotion stays faint at the largest gain.
        double gain = 1.0 + InteractionModulation.AMPLIFICATION_HEADROOM;
        assertThat(InteractionModulation.raise(0.05, gain)).isLessThan(0.1);
        assertThat(InteractionModulation.raise(0.56, gain)).isLessThan(0.81);
    }

    @Test
    void standingAngerStaysBoundedOverThreeHundredProvocations() {
        // The floor on anger from standing irritation (finding 23) is bounded by the act's provocation and below 1.
        var h = new InteractionHarness();
        double strongest = 0.0;
        for (int i = 0; i < 300; i++) {
            AppraisalResult r = h.turn("alice", "bob", DEMAND, Duration.ofMinutes(1));
            for (var e : r.emotions()) {
                assertThat(e.intensity()).as("turn %d %s", i + 1, e.type()).isFinite().isBetween(0.0, 0.999);
            }
            strongest = Math.max(strongest, angerFamily(r));
        }
        System.out.printf("[bounded] 300 demands: strongest anger-family %.3f%n", strongest);
        assertThat(h.pattern("alice", "bob").effectiveIrritation()).isLessThan(1.0);
        assertThat(strongest).isLessThan(0.999);
    }

    @Test
    void aNeutralRemarkRepeatedAfterAStreamOfProvocationsNeverBecomesAnger() {
        var h = new InteractionHarness();
        for (int i = 0; i < 30; i++) {h.turn("alice", "bob", DEMAND, Duration.ofMinutes(1));}
        assertThat(h.pattern("alice", "bob").effectiveIrritation()).as("irritated going in").isGreaterThan(0.3);
        double strongest = 0.0;
        double last = Double.NaN;
        for (int i = 0; i < 50; i++) {
            AppraisalResult r = h.turn("alice", "bob", NEUTRAL_REMARK, Duration.ofMinutes(1));
            strongest = Math.max(strongest, angerFamily(r));
            last = r.emotions().stream().mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
        }
        System.out.printf("[bounded] neutral remark after provocation: strongest anger-family %.3f, last felt %.3f%n",
                          strongest, last);
        // Bound: at most a mild annoyance, below the intensity regulation acts on (0.3); and
        // repetition habituates it to (almost) nothing.
        assertThat(strongest).isLessThan(0.3);
        assertThat(last).isLessThan(0.05);
    }
}
