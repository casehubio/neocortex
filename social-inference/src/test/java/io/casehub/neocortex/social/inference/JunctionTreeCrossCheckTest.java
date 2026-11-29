package io.casehub.neocortex.social.inference;

import io.quarkmind.inference.bayes.BayesNetwork;
import io.quarkmind.inference.bayes.BayesNetworkBuilder;
import io.quarkmind.perception.EvidenceFusionEngine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The enumerated joint agrees with exact junction-tree inference (inference-bayes) on a small game whose
 * constraint "exactly two traitors among the four players other than the faithful observer X" is encoded as a deterministic child of all four role variables.
 */
class JunctionTreeCrossCheckTest {

    private static final List<String> FOUR = List.of("A", "B", "C", "D");

    private static BayesNetwork network() {
        LikelihoodTable t = LikelihoodTable.defaults();
        double c = t.conferred().tt();
        double[] count = new double[16 * 2];
        for (int row = 0; row < 16; row++) {
            int traitors = Integer.bitCount(row);
            count[row * 2] = traitors == 2 ? 1.0 : 0.0;
            count[row * 2 + 1] = traitors == 2 ? 0.0 : 1.0;
        }
        double max = Math.max(1.0, c);
        double s = t.silent().t();
        double sMax = Math.max(1.0, s); // keep both rows valid probabilities whichever way silence points
        return BayesNetworkBuilder.create("cross-check")
                .variable("A", "F", "T").prior(0.7, 0.3)
                .variable("B", "F", "T").prior(0.7, 0.3)
                .variable("C", "F", "T").prior(0.7, 0.3)
                .variable("D", "F", "T").prior(0.7, 0.3)
                .variable("Count", "TWO", "OTHER").given("A", "B", "C", "D").cpt(count)
                // Conferring is symmetric, so the CPT row order of its two parents does not matter.
                .variable("ConfBC", "YES", "NO").given("B", "C")
                .cpt(1.0 / max, 1 - 1.0 / max, 1.0 / max, 1 - 1.0 / max, 1.0 / max, 1 - 1.0 / max, c / max, 1 - c / max)
                .variable("SilentB", "YES", "NO").given("B")
                .cpt(1.0 / sMax, 1 - 1.0 / sMax, s / sMax, 1 - s / sMax)
                .build();
    }

    private static double junctionTree(String target, boolean murderD) {
        EvidenceFusionEngine e = new EvidenceFusionEngine();
        e.initialize(network(), target);
        e.setEvidence("Count", new double[]{1, 0});
        e.setEvidence("ConfBC", new double[]{1, 0});
        e.setEvidence("SilentB", new double[]{1, 0});
        if (murderD) {
            e.setEvidence("D", new double[]{1, 0});
        }
        e.update();
        return e.marginalize()[1];
    }

    @Test
    void enumerationMatchesJunctionTree() {
        GameSetup setup = new GameSetup(List.of("X", "A", "B", "C", "D"), 2);
        SocialMind m = new SocialMind(setup, ObserverKnowledge.faithful("X"), InferenceParameters.ideal());
        m.witness(SocialEvent.conferred(1, 1, "B", "C", List.of("X")));
        m.witness(SocialEvent.silent(1, 2, "B"));
        for (String p : FOUR) {
            assertThat(m.roleBeliefs().pTraitor(p)).as(p).isCloseTo(junctionTree(p, false), within(1e-9));
        }
        m.witness(SocialEvent.murdered(1, 3, "D"));
        for (String p : FOUR) {
            assertThat(m.roleBeliefs().pTraitor(p)).as(p + " after murder").isCloseTo(junctionTree(p, true), within(1e-9));
        }
    }
}
