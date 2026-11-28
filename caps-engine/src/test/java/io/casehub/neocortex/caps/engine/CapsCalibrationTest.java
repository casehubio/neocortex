package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.CompetitionGroup;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.caps.TeachingSignals;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Behaviour that reinforcement sensitivity theory (Gray &amp; McNaughton 2000) and error-driven
 * learning (Rescorla &amp; Wagner 1972) predict for the species topology, run on the real engine
 * with real dispositions.
 */
class CapsCalibrationTest {

    private static final Set<String> DEFENSIVE = Set.of("cautious_approach", "withdraw", "fight", "flight", "freeze", "fawn");
    private static final Map<String, Double> THREAT = Map.of("physical_threat", 1.0);
    private static final Map<String, Double> REWARD = Map.of("reward", 1.0);
    private static final Map<String, Double> CONFLICT = Map.of("physical_threat", 1.0, "reward", 1.0);

    private static CapsTopology topology;
    private static CapsSettler settler;
    private static CapsWeightUpdater updater;
    private static DispositionWeightMapper mapper;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        settler = new CapsSettler(topology);
        updater = new CapsWeightUpdater(topology);
        mapper = new DispositionWeightMapper(topology);
    }

    private static AgentCapsState agent(String riskAppetite) {
        return mapper.initializeWeights("t", "a",
                new DispositionAxes("collaborative", "principled", riskAppetite, "semi-autonomous", "compromising"));
    }

    private static AgentCapsState measured() {
        return agent("measured");
    }

    private static String defensiveDirectionWinner(SettlingResult r) {
        CompetitionGroup g = topology.competitionGroups().stream()
                                     .filter(x -> x.id().equals("defensive_direction")).findFirst().orElseThrow();
        return g.members().stream().max(Comparator.comparingDouble(m -> r.activations().get(m))).orElseThrow();
    }

    private static List<String> top(SettlingResult r, int n) {
        return r.attractors().stream().sorted(Comparator.comparingDouble(CapsAttractor::strength).reversed())
                .limit(n).map(CapsAttractor::nodeId).toList();
    }

    @Test
    void zeroInputGivesZeroAttractors() {
        for (String risk : List.of("conservative", "measured", "bold")) {
            assertThat(settler.settle(agent(risk), Map.of()).attractors()).as(risk).isEmpty();
        }
    }

    @Test
    void threatSelectsADefensiveResponseAndRewardSelectsApproach() {
        SettlingResult threat = settler.settle(measured(), THREAT);
        SettlingResult reward = settler.settle(measured(), REWARD);

        assertThat(defensiveDirectionWinner(threat)).isIn(DEFENSIVE);
        assertThat(defensiveDirectionWinner(reward)).isEqualTo("approach");
        assertThat(top(threat, 3)).doesNotContainAnyElementsOf(top(reward, 3));
        assertThat(threat.attractors()).extracting(CapsAttractor::nodeId).doesNotContain("approach");
        assertThat(reward.attractors()).extracting(CapsAttractor::nodeId).doesNotContainAnyElementsOf(DEFENSIVE);
    }

    @Test
    void conflictIsResolvedByOneFamilyAndRaisesBis() {
        var conflict = settler.settle(measured(), CONFLICT).activations();
        double approach = Math.max(0.0, conflict.get("approach"));
        double defensive = DEFENSIVE.stream().mapToDouble(conflict::get).max().orElseThrow();
        double winner = Math.max(approach, defensive);
        double loser = Math.min(approach, defensive);
        assertThat(winner).isGreaterThan(0.2);
        assertThat(loser).as("the weaker family is suppressed").isLessThan(0.25 * winner);

        double bisThreat = settler.settle(measured(), THREAT).activations().get("BIS_activation");
        double bisReward = settler.settle(measured(), REWARD).activations().get("BIS_activation");
        assertThat(conflict.get("BIS_activation")).isGreaterThan(bisThreat + 0.05).isGreaterThan(bisReward + 0.05);
    }

    /** How strongly the threat systems respond to the situation (BIS + FFFS above the no-input level). */
    private static double defensiveResponse(AgentCapsState s, Map<String, Double> situation) {
        var on = settler.settle(s, situation).activations();
        var off = settler.settle(s, Map.of()).activations();
        return (on.get("BIS_activation") - off.get("BIS_activation"))
               + (on.get("FFFS_activation") - off.get("FFFS_activation"));
    }

    @Test
    void cautiousDispositionsAreMoreThreatResponsiveThanBoldOnes() {
        for (var situation : List.of(THREAT, Map.of("social_threat", 1.0), Map.of("physical_threat", 0.5, "social_threat", 0.5))) {
            double conservative = defensiveResponse(agent("conservative"), situation);
            double measured = defensiveResponse(agent("measured"), situation);
            double bold = defensiveResponse(agent("bold"), situation);
            assertThat(conservative).as("conservative vs measured under %s", situation).isGreaterThan(measured);
            assertThat(measured).as("measured vs bold under %s", situation).isGreaterThan(bold);
            assertThat(bold).as("bold still responds under %s", situation).isGreaterThan(0.0);
        }
        // Legacy synonyms give the same ordering (single canonicalisation step).
        assertThat(defensiveResponse(agent("cautious"), THREAT)).isEqualTo(defensiveResponse(agent("conservative"), THREAT));
    }

    /** Fear as consolidation teaches it: the threat systems and punishment expectation were engaged. */
    private static final Map<String, Double> FEAR_AT_0_7 = Map.of(
            TeachingSignals.BIS_ACTIVATION, 0.7,
            TeachingSignals.FFFS_ACTIVATION, 0.7,
            TeachingSignals.PUNISHMENT_EXPECTATION, 0.7);

    private static Map<String, Double> afterFear(Map<String, Double> situation, int episodes) {
        AgentCapsState s = measured();
        for (int i = 0; i < episodes; i++) {
            var episode = settler.settle(s, situation).activations();
            s = updater.update(s, WeightUpdateContext.forTargets(episode, FEAR_AT_0_7, 0.7, 1.0, "continuous", 1.0));
        }
        return settler.settle(s, situation).activations();
    }

    @Test
    void repeatedFearUnderThreatDoesNotReduceTheThreatResponse() {
        var start = settler.settle(measured(), THREAT).activations();
        var end = afterFear(THREAT, 30);
        for (String node : List.of("BIS_activation", "FFFS_activation", "punishment_expectation")) {
            assertThat(end.get(node)).as(node).isGreaterThan(start.get(node));
        }
        assertThat(end.get("FFFS_activation")).isCloseTo(0.7, within(0.05));
        // Getting away takes two forms that compete: fleeing and pulling back. A learned
        // expectation of harm strengthens pulling back, so the two are judged together.
        assertThat(end.get("flight") + end.get("withdraw")).as("getting away")
                .isGreaterThan(start.get("flight") + start.get("withdraw"));
        assertThat(end.get("flight")).as("flight is still there").isGreaterThan(0.1);
    }

    @Test
    void threatMetRepeatedlyWithGoodOutcomesExtinguishesTheFearItHadAcquired() {
        var naive = settler.settle(measured(), THREAT).activations();
        AgentCapsState s = measured();
        for (int i = 0; i < 60; i++) {
            var episode = settler.settle(s, THREAT).activations();
            s = updater.update(s, WeightUpdateContext.forTargets(episode, FEAR_AT_0_7, 0.7, 1.0, "continuous", 1.0));
        }
        double acquired = settler.settle(s, THREAT).activations().get("FFFS_activation");
        assertThat(acquired).isGreaterThan(naive.get("FFFS_activation"));
        for (int i = 0; i < 60; i++) {
            var episode = settler.settle(s, THREAT).activations();
            s = updater.update(s, WeightUpdateContext.forTargets(episode, TeachingSignals.fromOutcome(0.6), 0.6, 1.0, "continuous", 1.0));
        }
        var after = settler.settle(s, THREAT).activations();
        double rest = settler.settle(s, Map.of()).activations().get("FFFS_activation");
        assertThat(after.get("FFFS_activation")).as("more than half of what was acquired is gone")
                .isLessThan(acquired - 0.5 * (acquired - naive.get("FFFS_activation")));
        assertThat(after.get("FFFS_activation")).as("not driven below rest").isGreaterThanOrEqualTo(rest - 1e-9);
        assertThat(after.get("punishment_expectation")).isLessThan(0.1);
    }

    @Test
    void precisionStopsRisingAtItsCeiling() {
        AgentCapsState s = measured();
        for (int i = 0; i < 400; i++) {
            var episode = settler.settle(s, THREAT).activations();
            s = updater.update(s, WeightUpdateContext.forTargets(episode, FEAR_AT_0_7, 0.7, 1.0, "continuous", 1.0));
        }
        double ceiling = CapsWeightUpdateConfig.defaults().maxPrecision();
        assertThat(s.weights().values()).allSatisfy(w -> assertThat(w.precision()).isLessThanOrEqualTo(ceiling));
    }

    @Test
    void repeatedFearUnderMixedThreatStrengthensTheDefensiveResponse() {
        // Physical plus social threat: fear also credits social threat -> BIS, so risk assessment
        // (cautious approach) can overtake flight; the defensive response as a whole must grow.
        var situation = Map.of("physical_threat", 1.0, "social_threat", 0.5);
        var start = settler.settle(measured(), situation).activations();
        var end = afterFear(situation, 30);
        assertThat(end.get("BIS_activation")).isGreaterThan(start.get("BIS_activation"));
        assertThat(end.get("FFFS_activation")).isGreaterThan(start.get("FFFS_activation"));
        assertThat(DEFENSIVE.stream().mapToDouble(end::get).max().orElseThrow())
                .isGreaterThan(DEFENSIVE.stream().mapToDouble(start::get).max().orElseThrow());
    }

    @Test
    void aNeutralEpisodeChangesNothing() {
        AgentCapsState s = measured();
        var episode = settler.settle(s, CONFLICT).activations();
        // No outcome information.
        assertThat(updater.update(s, new WeightUpdateContext(episode, 0.8, 0.0, 1.0, "continuous", 1.0)).weights())
                .isEqualTo(s.weights());
        // An outcome that is exactly what the network delivered carries no prediction error.
        Map<String, Double> asDelivered = Map.of(
                TeachingSignals.BIS_ACTIVATION, episode.get("BIS_activation"),
                TeachingSignals.BAS_ACTIVATION, episode.get("BAS_activation"));
        var after = updater.update(s, WeightUpdateContext.forTargets(episode, asDelivered, 0.8, 1.0, "continuous", 1.0));
        Map<String, Double> drift = s.weights().keySet().stream().collect(Collectors.toMap(k -> k,
                k -> Math.abs(after.weights().get(k).excitatory() - s.weights().get(k).excitatory())));
        assertThat(drift.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0)).isLessThan(1e-9);
    }
}
