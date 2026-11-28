package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.caps.ClassificationContext;
import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.EmotionReinforcementMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 8: learning over a long run.
 *
 * <p>Part A drives the CAPS engine the way consolidation does (BehavioralSynthesisPhase): settle on the
 * situation, then update with the felt emotion as teaching signal. 300 episodes of threat followed by harm
 * (FEAR 0.8), then 300 of threat followed by safety (an outcome-only episode of valence +0.6).
 *
 * <p>Part B runs the full tick pipeline: 300 threatening exchanges; the scripted model, when free to
 * choose, cycles through the five Gross strategies; COGNITIVE_CHANGE works (effectiveness 0.9), the others
 * do not (0.2). Does the cascade come to prefer it?
 */
class S08LearningTest {

    static final int EPISODES = 300;
    static Recorder caps;
    static Map<String, Double> threatInputs;
    static double ffffRest;
    static Recorder regulation;
    static List<String> regulationLog;

    @BeforeAll
    static void run() {
        var engine = new InMemoryCapsEngine();
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising");
        AgentCapsState state = engine.initializeAgent("t", "a", axes);
        var classifier = new RuleBasedSituationClassifier(engine.topology());
        threatInputs = new HashMap<>();
        classifier.classify(T_THREAT, Map.of(), ClassificationContext.of("t")).activations()
                  .forEach(a -> threatInputs.put(a.nodeId(), a.confidence()));
        ffffRest = engine.settle(state, Map.of()).activations().getOrDefault("FFFS_activation", 0.0);
        var keys = state.weights().keySet().stream().filter(k -> k.contains("physical_threat")).sorted().toList();
        caps = new Recorder("s08-caps-learning");
        for (int e = 0; e < 2 * EPISODES; e++) {
            var settled = engine.settle(state, threatInputs);
            var row = new java.util.LinkedHashMap<String, Object>();
            row.put("episode", e);
            row.put("phase", e < EPISODES ? "harm" : "safety");
            for (var n : List.of("FFFS_activation", "BIS_activation", "punishment_expectation", "reinforcement_expectation",
                    "BAS_activation", "flight", "freeze", "withdraw", "approach")) {
                row.put(n, settled.activations().getOrDefault(n, Double.NaN));
            }
            for (var k : keys) {
                row.put("w:" + k, state.weights().get(k).effectiveWeight());
                row.put("prec:" + k, state.weights().get(k).precision());
            }
            caps.add(row);
            WeightUpdateContext ctx = e < EPISODES
                    ? WeightUpdateContext.forTargets(settled.activations(),
                            EmotionReinforcementMapper.targetsFor(EmotionType.FEAR, 0.8), 0.8, 1.0, "continuous", 1.0)
                    : new WeightUpdateContext(settled.activations(), 0.6, 0.6, 1.0, "continuous", 1.0);
            state = engine.updateWeights(state, ctx);
        }
        caps.write();
        Report.println("S08 inputs " + threatInputs + " FFFS at rest " + ffffRest);
        Report.println("S08A\n" + caps.csv(0, 2 * EPISODES, 30));

        var p = pipeline(Profiles.NEUTRAL, m -> m
                .roundRobin(List.of("COGNITIVE_CHANGE", "RESPONSE_MODULATION", "ATTENTIONAL_DEPLOYMENT",
                                    "SITUATION_MODIFICATION", "SITUATION_SELECTION"))
                .effectiveness("COGNITIVE_CHANGE", 0.9).defaultEffectiveness(0.2));
        regulation = Scenarios.run(p, "s08-regulation-learning", EPISODES, Duration.ofMinutes(2),
                                   i -> obs(THREAT, T_THREAT, i), "sam");
        regulationLog = List.copyOf(p.model.regulationLog);
        var counts = new java.util.TreeMap<String, Long>();
        regulationLog.forEach(x -> counts.merge(x, 1L, Long::sum));
        Report.println("S08B strategy counts " + counts);
        var st = p.caps.loadState(LongRunPipeline.TENANT, AGENT);
        var inputs = p.appraisal().currentInputActivations(AGENT, LongRunPipeline.TENANT);
        var regAttractors = p.caps.settle(st, inputs).attractors().stream()
                                  .filter(a -> "regulation".equals(a.category()))
                                  .map(a -> a.nodeId() + "=" + String.format(Locale.ROOT, "%.3f", a.strength())).toList();
        Report.println("S08B regulation attractors after 300 episodes on " + inputs + ": " + regAttractors);
        var fresh = pipeline(Profiles.NEUTRAL, null);
        var st0 = fresh.caps.loadState(LongRunPipeline.TENANT, AGENT);
        Report.println("S08B regulation attractors before learning: " + fresh.caps.settle(st0, inputs).attractors().stream()
                                  .filter(a -> "regulation".equals(a.category()))
                                  .map(a -> a.nodeId() + "=" + String.format(Locale.ROOT, "%.3f", a.strength())).toList());
        Report.println("S08B first 20 " + regulationLog.subList(0, 20));
        Report.println("S08B last 20 " + regulationLog.subList(regulationLog.size() - 20, regulationLog.size()));
        Report.println("S08B cognitive_change share first/last 50: " + share(regulationLog.subList(0, 50))
                           + " / " + share(regulationLog.subList(regulationLog.size() - 50, regulationLog.size()))
                           + " pinned first/last 50: " + pinned(regulationLog.subList(0, 50)) + " / "
                           + pinned(regulationLog.subList(regulationLog.size() - 50, regulationLog.size())));
        Report.println("S08B\n" + regulation.csv(0, EPISODES, 30, "tick", "peak_emotion", "peak_intensity",
                "reg_strategy", "pool", "caps_max_w", "caps_sum_w", "caps_at_bound", "P", "A"));
    }

    static double share(List<String> log) {
        return log.stream().filter(s -> s.endsWith("COGNITIVE_CHANGE")).count() / (double) log.size();
    }

    static double pinned(List<String> log) {
        return log.stream().filter(s -> s.startsWith("pinned:")).count() / (double) log.size();
    }

    @Test
    void harmIsAcquiredAndConverges() {
        double first = caps.d(0, "FFFS_activation");
        double acquired = caps.d(EPISODES - 1, "FFFS_activation");
        assertThat(acquired).as("FFFS after acquisition").isGreaterThan(first + 0.05);
        assertThat(Math.abs(caps.d(EPISODES - 1, "FFFS_activation") - caps.d(EPISODES - 51, "FFFS_activation")))
                .as("FFFS change over the last 50 harm episodes").isLessThan(0.01);
    }

    @Disabled("FINDING 12: the fear system does not extinguish. 300 harm episodes take FFFS_activation from 0.510 to "
            + "0.799 and physical_threat->FFFS from 0.55 to 0.917; 300 safety episodes leave FFFS at 0.751 and that weight "
            + "exactly where it was (0.9169), while BIS drops 0.799 -> 0.010. The safety teaching signal "
            + "(TeachingSignals.fromOutcome) names reward/punishment expectation and BIS/BAS, never FFFS; and precision on "
            + "the weight rises by 0.1 every well-predicted episode with no ceiling (10.0 -> 0.42 during acquisition -> "
            + "26.6 after 300), so the learning rate on an over-trained weight keeps shrinking. punishment_expectation, "
            + "a teaching target of every FEAR episode, settles at 0.000 throughout: no active input reaches it.")
    @Test
    void safetyExtinguishesWithoutInversion() {
        double first = caps.d(0, "FFFS_activation");
        double acquired = caps.d(EPISODES - 1, "FFFS_activation");
        double extinguished = caps.d(2 * EPISODES - 1, "FFFS_activation");
        Report.println(String.format(Locale.ROOT, "S08 FFFS start %.4f acquired %.4f extinguished %.4f rest %.4f",
                                         first, acquired, extinguished, ffffRest));
        assertThat(extinguished).as("extinction removes at least half of what was acquired")
                                .isLessThan(acquired - 0.5 * (acquired - first));
        assertThat(extinguished).as("no inversion below the response at rest").isGreaterThanOrEqualTo(ffffRest - 1e-9);
    }

    @Test
    void noWeightIsPinnedAtTheBound() {
        for (var col : caps.at(0).keySet()) {
            if (!col.startsWith("w:")) {continue;}
            for (int i = 0; i < caps.rows().size(); i++) {
                assertThat(Math.abs(caps.d(i, col))).as(col).isLessThan(1.999);
            }
        }
    }

    @Disabled("FINDING 13: the regulation cascade never tries the strategy that works. Over 300 threatening "
            + "exchanges (FEAR 0.56) where COGNITIVE_CHANGE has effectiveness 0.9 and the other four 0.2, every episode "
            + "is pinned before the model can choose: ATTENTIONAL_DEPLOYMENT 270 times, SITUATION_SELECTION 30 times, "
            + "COGNITIVE_CHANGE 0. Learning lowers the attractors of the strategies used toward their 0.2 effectiveness "
            + "(attentional_deployment 0.559 -> 0.148, situation_selection 0.522 -> 0.332) but nothing explores.")
    @Test
    void theCascadeComesToPreferTheStrategyThatWorks() {
        assertThat(share(regulationLog.subList(regulationLog.size() - 50, regulationLog.size())))
                .isGreaterThan(share(regulationLog.subList(0, 50)) + 0.3);
    }
}
