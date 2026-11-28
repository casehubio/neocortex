package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.CompetitionGroup;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Incompatible responses compete (Gray &amp; McNaughton 2000; McClelland &amp; Rumelhart 1981), and
 * approach-avoidance conflict engages the BIS. These tests pin the properties that competition
 * must have: it sharpens without reordering, resolves conflict towards the stronger tendency,
 * raises BIS under conflict, and keeps settling convergent.
 */
class CapsCompetitionTest {

    private static final Set<String> DEFENSIVE = Set.of("cautious_approach", "withdraw", "fight", "flight", "freeze", "fawn");

    private static CapsTopology topology;
    private static CapsTopology additive;
    private static CapsSettler settler;
    private static CapsSettler additiveSettler;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        additive = new CapsTopology(topology.version(), topology.nodes(), topology.connections(),
                                    topology.dispositionModifiers(), topology.distortions(), topology.weightUpdate());
        settler = new CapsSettler(topology);
        additiveSettler = new CapsSettler(additive);
    }

    private static AgentCapsState neutral() {
        return new AgentCapsState("a", "t", 0, Map.of(), Map.of());
    }

    private static CompetitionGroup group(String id) {
        return topology.competitionGroups().stream().filter(g -> g.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void topologyDeclaresCompetitionAmongIncompatibleResponses() {
        assertThat(group("defensive_direction").members()).contains("approach", "flight", "freeze", "fight");
        assertThat(group("motivational_conflict").conflictTarget()).isEqualTo("BIS_activation");
    }

    @Test
    void competitionPreservesTheRankOfTheMembersForSingleInputs() {
        for (String input : List.of("physical_threat", "social_threat", "reward", "punishment", "powerlessness",
                                    "competition", "controlled", "rejection")) {
            var with = settler.settle(neutral(), Map.of(input, 1.0)).activations();
            var without = additiveSettler.settle(neutral(), Map.of(input, 1.0)).activations();
            for (CompetitionGroup g : topology.competitionGroups()) {
                String winnerWith = g.members().stream().max(Comparator.comparingDouble(with::get)).orElseThrow();
                String winnerWithout = g.members().stream().max(Comparator.comparingDouble(without::get)).orElseThrow();
                if (without.get(winnerWithout) > 0.05) {
                    assertThat(winnerWith).as("%s winner under %s", g.id(), input).isEqualTo(winnerWithout);
                }
            }
        }
    }

    @Test
    void conflictingInputsResolveTowardsTheStrongerTendency() {
        var inputs = Map.of("physical_threat", 1.0, "reward", 1.0);
        var with = settler.settle(neutral(), inputs).activations();
        var without = additiveSettler.settle(neutral(), inputs).activations();

        double defensiveWith = DEFENSIVE.stream().mapToDouble(with::get).max().orElseThrow();
        double defensiveWithout = DEFENSIVE.stream().mapToDouble(without::get).max().orElseThrow();
        // Without competition both families are active together (plain superposition).
        assertThat(defensiveWithout / without.get("approach")).isGreaterThan(0.3);
        // With competition the weaker family is suppressed, not co-activated.
        assertThat(with.get("approach")).isGreaterThan(0.25);
        assertThat(defensiveWith / with.get("approach")).isLessThan(0.2);
    }

    @Test
    void approachAvoidanceConflictRaisesBis() {
        double threat = bis(Map.of("physical_threat", 1.0));
        double reward = bis(Map.of("reward", 1.0));
        double both = bis(Map.of("physical_threat", 1.0, "reward", 1.0));

        assertThat(both).isGreaterThan(threat + 0.05).isGreaterThan(reward + 0.05);
        assertThat(SettlingResultConflict.of(settler.settle(neutral(), Map.of("physical_threat", 1.0, "reward", 1.0)),
                                             group("motivational_conflict"))).isGreaterThan(0.0);
    }

    private static double bis(Map<String, Double> inputs) {
        return settler.settle(neutral(), inputs).activations().get("BIS_activation");
    }

    @Test
    void settlingConvergesForManyRandomSituationsAndDispositions() {
        Random random = new Random(20261128L);
        List<String> inputs = topology.nodes().values().stream()
                                      .filter(n -> n.type() == NodeType.INPUT).map(CapsNode::id).toList();
        var mapper = new DispositionWeightMapper(topology);
        List<AgentCapsState> agents = new ArrayList<>();
        for (String risk : CapsDispositionTerms.canonicalTerms(CapsDispositionTerms.RISK_APPETITE)) {
            for (String conflict : CapsDispositionTerms.canonicalTerms(CapsDispositionTerms.CONFLICT_MODE)) {
                agents.add(mapper.initializeWeights("t", "a",
                        new DispositionAxes("collaborative", "strict", risk, "autonomous", conflict)));
            }
        }
        int maxIterations = topology.weightUpdate().maxIterations();
        for (int trial = 0; trial < 300; trial++) {
            Map<String, Double> situation = new HashMap<>();
            int active = 1 + random.nextInt(8);
            for (int i = 0; i < active; i++) {
                situation.put(inputs.get(random.nextInt(inputs.size())), random.nextDouble());
            }
            AgentCapsState agent = agents.get(random.nextInt(agents.size()));
            SettlingResult result = settler.settle(agent, situation);
            assertThat(result.convergence()).as("trial %d %s", trial, situation).isEqualTo(ConvergenceType.CONVERGED);
            assertThat(result.iterations()).as("trial %d", trial).isLessThan(maxIterations / 2);
        }
    }

    @Test
    void learningConvergesOnACompetingOutput() {
        var inputs = Map.of("physical_threat", 1.0, "reward", 1.0);
        Map<String, ConnectionWeight> weights = new HashMap<>();
        for (var c : topology.connections()) {
            weights.put(c.id(), new ConnectionWeight(c.defaultWeight(), 1.0));
        }
        AgentCapsState state = new AgentCapsState("a", "t", 0, Map.copyOf(weights), Map.of());
        var updater = new CapsWeightUpdater(topology);
        for (int i = 0; i < 300; i++) {
            var act = settler.settle(state, inputs).activations();
            state = updater.update(state, WeightUpdateContext.forTargets(act, Map.of("flight", 0.5), 0.5, 1.0, "continuous", 1.0));
        }
        assertThat(settler.settle(state, inputs).activations().get("flight")).isCloseTo(0.5, within(0.05));
    }

    /** Small helper so the conflict formula is exercised through the public static. */
    private static final class SettlingResultConflict {
        static double of(SettlingResult r, CompetitionGroup g) {
            return CapsSettler.conflict(g, r.activations());
        }
    }
}
