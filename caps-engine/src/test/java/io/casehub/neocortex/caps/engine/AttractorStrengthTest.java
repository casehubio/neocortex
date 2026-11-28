package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.NodeState;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Attractor strength must be the activation the situation produced, not a constant added after
 * settling. A dispositional resting value used to be added to every output's strength, so the
 * ranking and labels came largely from the constant.
 */
class AttractorStrengthTest {

    private static CapsTopology topology;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
    }

    @Test
    void strengthIsTheSettledActivationAboveTheNoInputLevel() {
        var settler = new CapsSettler(topology);
        var state = new AgentCapsState("a", "t", 0, Map.of(),
                                       Map.of("co_regulation", new NodeState(0.0, 0.4)));
        var inputs = Map.of("target_distress", 0.8);
        var result = settler.settle(state, inputs);
        var baseline = settler.settle(state, Map.of()).activations();

        CapsAttractor co = result.attractors().stream().filter(a -> a.nodeId().equals("co_regulation"))
                                 .findFirst().orElseThrow();
        assertThat(co.strength())
                .isCloseTo(result.activations().get("co_regulation") - baseline.get("co_regulation"), within(1e-9));
    }

    @Test
    void aRestingValueAloneIsNotAnAttractor() {
        // co_regulation is highly accessible but nothing in this situation drives it.
        var settler = new CapsSettler(topology);
        var state = new AgentCapsState("a", "t", 0, Map.of(),
                                       Map.of("co_regulation", new NodeState(0.0, 0.5)));
        var result = settler.settle(state, Map.of("reward", 1.0));
        assertThat(result.attractors()).extracting(CapsAttractor::nodeId).doesNotContain("co_regulation");
        // The highest-ranked attractor is what the situation drives.
        assertThat(result.attractors().stream().max(java.util.Comparator.comparingDouble(CapsAttractor::strength))
                         .orElseThrow().nodeId()).isEqualTo("approach");
    }

    @Test
    void accessibilityMakesANodeMoreResponsiveToTheSameSituation() {
        var settler = new CapsSettler(topology);
        var plain = new AgentCapsState("a", "t", 0, Map.of(), Map.of());
        var accessible = new AgentCapsState("a", "t", 0, Map.of(),
                                            Map.of("co_regulation", new NodeState(0.0, 0.4)));
        var inputs = Map.of("target_distress", 0.8);
        assertThat(strength(settler.settle(accessible, inputs).attractors(), "co_regulation"))
                .isGreaterThan(strength(settler.settle(plain, inputs).attractors(), "co_regulation"));
    }

    @Test
    void zeroInputGivesNoAttractorsForAnyDisposition() {
        var settler = new CapsSettler(topology);
        var mapper = new DispositionWeightMapper(topology);
        for (String social : CapsDispositionTerms.canonicalTerms(CapsDispositionTerms.SOCIAL_ORIENT)) {
            for (String risk : CapsDispositionTerms.canonicalTerms(CapsDispositionTerms.RISK_APPETITE)) {
                for (String conflict : CapsDispositionTerms.canonicalTerms(CapsDispositionTerms.CONFLICT_MODE)) {
                    var state = mapper.initializeWeights("t", "a",
                            new DispositionAxes(social, "strict", risk, "autonomous", conflict));
                    assertThat(settler.settle(state, Map.of()).attractors())
                            .as("%s/%s/%s", social, risk, conflict).isEmpty();
                }
            }
        }
    }

    private static double strength(java.util.List<CapsAttractor> attractors, String node) {
        return attractors.stream().filter(a -> a.nodeId().equals(node)).mapToDouble(CapsAttractor::strength)
                         .findFirst().orElse(0.0);
    }
}
