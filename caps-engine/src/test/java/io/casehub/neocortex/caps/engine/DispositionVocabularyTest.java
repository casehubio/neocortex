package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.NodeState;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DispositionVocabularyTest {

    private static CapsTopology topology;

    @BeforeAll
    static void loadTopology() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
    }

    @Test
    void autonomousAndDirectedProduceDifferentRestingActivations() {
        var autonomous = state("autonomous").nodeStates();
        var directed = state("directed").nodeStates();

        assertThat(rest(autonomous, "self_direct")).isGreaterThan(rest(directed, "self_direct"));
        assertThat(rest(autonomous, "self_efficacy")).isGreaterThan(rest(directed, "self_efficacy"));
        assertThat(rest(directed, "depend")).isGreaterThan(rest(autonomous, "depend"));
        assertThat(rest(directed, "comply")).isGreaterThan(rest(autonomous, "comply"));
        assertThat(rest(directed, "other_reliability")).isGreaterThan(rest(autonomous, "other_reliability"));
    }

    @Test
    void autonomousBehavesLikeLegacyIndependent() {
        assertThat(state("autonomous").nodeStates()).isEqualTo(state("independent").nodeStates());
        assertThat(state("high").nodeStates()).isEqualTo(state("independent").nodeStates());
        assertThat(state("directed").nodeStates()).isEqualTo(state("dependent").nodeStates());
        assertThat(state("low").nodeStates()).isEqualTo(state("dependent").nodeStates());
    }

    @Test
    void semiAutonomousAddsNoAutonomyRestingActivation() {
        var semi = state("semi-autonomous").nodeStates();
        assertThat(rest(semi, "self_direct")).isEqualTo(0.0);
        assertThat(rest(semi, "depend")).isEqualTo(0.0);
    }

    @Test
    void legacyTermsMapToCanonicalOnes() {
        assertThat(full("cooperative", "principled", "cautious", "semi-autonomous", "competitive").nodeStates())
                .isEqualTo(full("collaborative", "principled", "conservative", "semi-autonomous", "competing")
                        .nodeStates());
        assertThat(full("collaborative", "principled", "measured", "semi-autonomous", "avoidant").nodeStates())
                .isEqualTo(full("collaborative", "principled", "measured", "semi-autonomous", "avoiding")
                        .nodeStates());
    }

    @Test
    void autonomyIsNullSafeAndCaseInsensitive() {
        assertThat(state("AUTONOMOUS").nodeStates()).isEqualTo(state("autonomous").nodeStates());
    }

    private double rest(Map<String, NodeState> states, String nodeId) {
        return states.getOrDefault(nodeId, NodeState.DEFAULT).restingActivation();
    }

    private AgentCapsState state(String autonomy) {
        return full("collaborative", "principled", "measured", autonomy, "collaborating");
    }

    private AgentCapsState full(String social, String rule, String risk, String autonomy, String conflict) {
        var d = new DispositionAxes(social, rule, risk, autonomy, conflict);
        return new DispositionWeightMapper(topology).initializeWeights("t1", "a1", d);
    }
}
