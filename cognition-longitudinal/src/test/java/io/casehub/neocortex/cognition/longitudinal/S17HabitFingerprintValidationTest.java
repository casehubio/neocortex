package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.ClassificationContext;
import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.engine.CapsTopologyLoader;
import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.habit.HabitReliabilityComputer;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 17: empirical validation of habit fingerprint limitations.
 *
 * Four experiments testing the boundaries of the fingerprint system:
 * (1) sparsity sensitivity, (2) classifier consistency / EMA convergence,
 * (3) contextual granularity, (4) batch effects on CAPS settling.
 *
 * Refs #1267
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S17HabitFingerprintValidationTest {

    static final HabitConfig HABIT_ON = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    // ---- Experiment 1: Sparsity sensitivity ----

    @Test @Order(1)
    void sparsitySensitivity_cosineSimilarityDiscriminatesSecondaryActivations() {
        var variantA = new LinkedHashMap<String, Double>();
        variantA.put("physical_threat", 0.8);
        variantA.put("powerlessness", 0.4);
        variantA.put("social_threat", 0.3);

        var variantB = new LinkedHashMap<String, Double>();
        variantB.put("physical_threat", 0.8);
        variantB.put("agency_granted", 0.4);
        variantB.put("mastery", 0.3);

        var variantC = new LinkedHashMap<String, Double>();
        variantC.put("physical_threat", 0.8);
        variantC.put("betrayal", 0.5);
        variantC.put("exclusion", 0.4);
        variantC.put("punishment", 0.3);

        var dominantOnly = Map.of("physical_threat", 0.8);

        double simAB = HabitReliabilityComputer.cosineSimilarity(variantA, variantB);
        double simAC = HabitReliabilityComputer.cosineSimilarity(variantA, variantC);
        double simBC = HabitReliabilityComputer.cosineSimilarity(variantB, variantC);
        double simDomA = HabitReliabilityComputer.cosineSimilarity(dominantOnly, variantA);
        double simDomB = HabitReliabilityComputer.cosineSimilarity(dominantOnly, variantB);

        System.out.printf("""
                === Experiment 1: Sparsity Sensitivity ===
                Dominant-only vs variant A (2 secondaries): %.4f
                Dominant-only vs variant B (2 secondaries): %.4f
                Variant A vs B (same dominant, different 2 secondaries): %.4f
                Variant A vs C (2 vs 3 secondaries, all different): %.4f
                Variant B vs C (2 vs 3 secondaries, all different): %.4f
                %n""", simDomA, simDomB, simAB, simAC, simBC);

        double range = Math.max(simAB, Math.max(simAC, simBC))
                     - Math.min(simAB, Math.min(simAC, simBC));
        System.out.printf("Similarity range across variants: %.4f%n", range);

        assertThat(simAB)
                .as("Vectors with same dominant but different secondaries should not be identical")
                .isLessThan(1.0);

        assertThat(simAB)
                .as("Same dominant + different secondaries: measuring discrimination level")
                .isGreaterThan(0.0);
    }

    @Test @Order(2)
    void sparsitySensitivity_scalingSecondaryMagnitude() {
        var base = new LinkedHashMap<String, Double>();
        base.put("physical_threat", 0.8);
        base.put("powerlessness", 0.4);

        var lowSecondary = new LinkedHashMap<String, Double>();
        lowSecondary.put("physical_threat", 0.8);
        lowSecondary.put("betrayal", 0.15);

        var midSecondary = new LinkedHashMap<String, Double>();
        midSecondary.put("physical_threat", 0.8);
        midSecondary.put("betrayal", 0.4);

        var highSecondary = new LinkedHashMap<String, Double>();
        highSecondary.put("physical_threat", 0.8);
        highSecondary.put("betrayal", 0.7);

        double simLow = HabitReliabilityComputer.cosineSimilarity(base, lowSecondary);
        double simMid = HabitReliabilityComputer.cosineSimilarity(base, midSecondary);
        double simHigh = HabitReliabilityComputer.cosineSimilarity(base, highSecondary);

        System.out.printf("""
                === Experiment 1b: Secondary Magnitude Scaling ===
                Base (powerlessness=0.4) vs low secondary (betrayal=0.15): %.4f
                Base (powerlessness=0.4) vs mid secondary (betrayal=0.4):  %.4f
                Base (powerlessness=0.4) vs high secondary (betrayal=0.7): %.4f
                %n""", simLow, simMid, simHigh);

        assertThat(simHigh)
                .as("Higher secondary magnitude should produce more differentiation")
                .isLessThanOrEqualTo(simLow);
    }

    // ---- Experiment 2: Classifier consistency / EMA convergence ----

    @Test @Order(3)
    void classifierConsistency_emaSmoothsNoisyClassifications() {
        var trueVector = new LinkedHashMap<String, Double>();
        trueVector.put("physical_threat", 0.80);
        trueVector.put("powerlessness", 0.40);
        trueVector.put("social_threat", 0.30);

        double retention = 0.85;
        var rng = new Random(42);

        var firstNoisy = perturbVector(trueVector, 0.15, rng);
        String fingerprint = LongitudinalConsolidationAccess.serializeFingerprint(firstNoisy);

        double[] similarities = new double[20];
        for (int i = 0; i < 20; i++) {
            var noisy = perturbVector(trueVector, 0.15, rng);
            fingerprint = LongitudinalConsolidationAccess.emaUpdateFingerprint(fingerprint, noisy, retention);
            var parsed = HabitReliabilityComputer.parseFingerprint(fingerprint);
            similarities[i] = HabitReliabilityComputer.cosineSimilarity(parsed, trueVector);
        }

        System.out.println("=== Experiment 2: EMA Convergence Under Noise ===");
        System.out.println("Similarity to true vector after each pass:");
        for (int i = 0; i < similarities.length; i++) {
            System.out.printf("  Pass %2d: %.4f%n", i + 1, similarities[i]);
        }
        System.out.printf("  After  5 passes: %.4f%n", similarities[4]);
        System.out.printf("  After 10 passes: %.4f%n", similarities[9]);
        System.out.printf("  After 20 passes: %.4f%n", similarities[19]);

        assertThat(similarities[9])
                .as("After 10 EMA passes with ±15%% noise, fingerprint should be close to true vector")
                .isGreaterThan(0.95);
    }

    @Test @Order(4)
    void classifierConsistency_emaResistsOutlierSpike() {
        var trueVector = new LinkedHashMap<String, Double>();
        trueVector.put("physical_threat", 0.80);
        trueVector.put("powerlessness", 0.40);
        trueVector.put("social_threat", 0.30);

        double retention = 0.85;
        String fingerprint = LongitudinalConsolidationAccess.serializeFingerprint(trueVector);
        for (int i = 0; i < 10; i++) {
            fingerprint = LongitudinalConsolidationAccess.emaUpdateFingerprint(fingerprint, trueVector, retention);
        }
        double preSpike = HabitReliabilityComputer.cosineSimilarity(
                HabitReliabilityComputer.parseFingerprint(fingerprint), trueVector);

        var outlier = new LinkedHashMap<String, Double>();
        outlier.put("mastery", 0.9);
        outlier.put("competence_recognition", 0.7);
        outlier.put("agency_granted", 0.5);
        fingerprint = LongitudinalConsolidationAccess.emaUpdateFingerprint(fingerprint, outlier, retention);
        double postSpike = HabitReliabilityComputer.cosineSimilarity(
                HabitReliabilityComputer.parseFingerprint(fingerprint), trueVector);

        fingerprint = LongitudinalConsolidationAccess.emaUpdateFingerprint(fingerprint, trueVector, retention);
        double postRecovery = HabitReliabilityComputer.cosineSimilarity(
                HabitReliabilityComputer.parseFingerprint(fingerprint), trueVector);

        System.out.printf("""
                === Experiment 2b: Outlier Spike Resistance ===
                Pre-spike similarity to true: %.4f
                Post-spike (1 outlier):       %.4f
                Post-recovery (1 true after): %.4f
                Spike damage (drop):          %.4f
                %n""", preSpike, postSpike, postRecovery, preSpike - postSpike);

        assertThat(postSpike)
                .as("A single outlier should not destroy a stable fingerprint (retention=0.85)")
                .isGreaterThan(0.70);
        assertThat(postRecovery)
                .as("One true observation after a spike should partially recover")
                .isGreaterThan(postSpike);
    }

    // ---- Experiment 3: Contextual granularity ----

    @Test @Order(5)
    void granularity_classifierCannotDistinguishSocialContext() {
        var topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        var classifier = new RuleBasedSituationClassifier(topology);

        var strangerResult = classifier.classify(
                "A stranger mocked you in front of everyone",
                Map.of(), ClassificationContext.NONE);
        var friendResult = classifier.classify(
                "Your best friend mocked you in front of everyone",
                Map.of(), ClassificationContext.NONE);

        var strangerMap = toActivationMap(strangerResult);
        var friendMap = toActivationMap(friendResult);

        double similarity = HabitReliabilityComputer.cosineSimilarity(strangerMap, friendMap);

        System.out.printf("""
                === Experiment 3: Contextual Granularity ===
                Stranger mocking activations: %s
                Friend mocking activations:   %s
                Cosine similarity: %.4f
                %n""", strangerMap, friendMap, similarity);

        System.out.printf("Classification-level discrimination: %s%n",
                similarity >= 0.99 ? "CONFIRMED LIMITATION — identical vectors"
                        : similarity >= 0.90 ? "PARTIAL — slight keyword differences"
                        : "UNEXPECTED — good discrimination");
    }

    @Test @Order(6)
    void granularity_fingerprintCannotDiscriminateWithoutAdditionalSignals() {
        var pStranger = Scenarios.pipeline(Profiles.NEUTRAL, null);
        pStranger.core.setHabitConfig(HABIT_ON);
        var pFriend = Scenarios.pipeline(Profiles.NEUTRAL, null);
        pFriend.core.setHabitConfig(HABIT_ON);

        trainOnContext(pStranger, "A stranger mocked you", 10, 20);
        trainOnContext(pFriend, "Your best friend mocked you", 10, 20);

        var strangerFp = findFingerprint(pStranger, "social_threat");
        var friendFp = findFingerprint(pFriend, "social_threat");

        System.out.printf("""
                === Experiment 3b: Pipeline-Level Fingerprint Discrimination ===
                Stranger context fingerprint: %s
                Friend context fingerprint:   %s
                %n""", strangerFp.orElse("NONE"), friendFp.orElse("NONE"));

        if (strangerFp.isPresent() && friendFp.isPresent()) {
            var sFp = HabitReliabilityComputer.parseFingerprint(strangerFp.get());
            var fFp = HabitReliabilityComputer.parseFingerprint(friendFp.get());
            double fpSimilarity = HabitReliabilityComputer.cosineSimilarity(sFp, fFp);

            System.out.printf("Fingerprint cosine similarity: %.4f%n", fpSimilarity);
            System.out.printf("Granularity finding: %s%n",
                    fpSimilarity >= 0.99
                            ? "CONFIRMED — fingerprints identical, additional signals needed"
                            : fpSimilarity >= 0.90
                            ? "PARTIAL — minor fingerprint differences from EMA noise"
                            : "UNEXPECTED — fingerprints discriminate contexts");
        }
    }

    // ---- Experiment 4: Batch effects on CAPS settling ----

    @Test @Order(7)
    void batchEffects_singlePassVsMultiPass() {
        // Batched: threat + social in same day, consolidated together
        var pBatched = Scenarios.pipeline(Profiles.NEUTRAL, null);
        pBatched.core.setHabitConfig(HABIT_ON);
        var expBatched = LongitudinalConsolidationAccess.experienceConsolidation(pBatched.memory, pBatched.mindMap);
        var behBatched = new BehavioralSynthesisPhase(pBatched.mindMap, pBatched.caps,
                new RuleBasedSituationClassifier(pBatched.caps.topology()), 20, pBatched.cbr, pBatched.defaults);
        expBatched.setClock(pBatched.clock);
        behBatched.setClock(pBatched.clock);

        // Sequential: threat-only days then social-only days, consolidated separately
        var pSequential = Scenarios.pipeline(Profiles.NEUTRAL, null);
        pSequential.core.setHabitConfig(HABIT_ON);
        var expSeq = LongitudinalConsolidationAccess.experienceConsolidation(pSequential.memory, pSequential.mindMap);
        var behSeq = new BehavioralSynthesisPhase(pSequential.mindMap, pSequential.caps,
                new RuleBasedSituationClassifier(pSequential.caps.topology()), 20, pSequential.cbr, pSequential.defaults);
        expSeq.setClock(pSequential.clock);
        behSeq.setClock(pSequential.clock);

        // Batched pipeline: mixed threat + social each day
        for (int day = 0; day < 10; day++) {
            for (int k = 0; k < 10; k++) {
                pBatched.clock.advance(Duration.ofMinutes(30));
                pBatched.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "You are attacked by a man with a weapon (" + (day * 20 + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "attacker")));
            }
            for (int k = 0; k < 10; k++) {
                pBatched.clock.advance(Duration.ofMinutes(30));
                pBatched.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "Mara mocked you in front of everyone (" + (day * 20 + 10 + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "mara")));
            }
            for (var phase : List.of(expBatched, behBatched)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }

        // Sequential pipeline: 10 threat-only days, then 10 social-only days
        for (int day = 0; day < 10; day++) {
            for (int k = 0; k < 10; k++) {
                pSequential.clock.advance(Duration.ofMinutes(30));
                pSequential.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "You are attacked by a man with a weapon (" + (day * 10 + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "attacker")));
            }
            for (var phase : List.of(expSeq, behSeq)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }
        for (int day = 0; day < 10; day++) {
            for (int k = 0; k < 10; k++) {
                pSequential.clock.advance(Duration.ofMinutes(30));
                pSequential.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        "Mara mocked you in front of everyone (" + (day * 10 + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "mara")));
            }
            for (var phase : List.of(expSeq, behSeq)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }

        var batchedNodes = findBehavioralNodes(pBatched);
        var sequentialNodes = findBehavioralNodes(pSequential);

        // Collect distinct dominant inputs
        var batchedDominants = batchedNodes.stream()
                .map(n -> n.property("dominant-input").orElse("?"))
                .collect(Collectors.toSet());
        var sequentialDominants = sequentialNodes.stream()
                .map(n -> n.property("dominant-input").orElse("?"))
                .collect(Collectors.toSet());

        System.out.printf("""
                === Experiment 4: Batch Effects ===
                Batched pipeline:    %d behavioral nodes, dominants: %s
                Sequential pipeline: %d behavioral nodes, dominants: %s
                %n""", batchedNodes.size(), batchedDominants,
                sequentialNodes.size(), sequentialDominants);

        // Print per-dominant-input summary (deduplicated)
        for (String dominant : sequentialDominants) {
            long seqCount = sequentialNodes.stream()
                    .filter(n -> dominant.equals(n.property("dominant-input").orElse(null))).count();
            long batchCount = batchedNodes.stream()
                    .filter(n -> dominant.equals(n.property("dominant-input").orElse(null))).count();
            double seqMaxStrength = sequentialNodes.stream()
                    .filter(n -> dominant.equals(n.property("dominant-input").orElse(null)))
                    .mapToDouble(n -> Double.parseDouble(n.property("strength").orElse("0")))
                    .max().orElse(0);
            double batchMaxStrength = batchedNodes.stream()
                    .filter(n -> dominant.equals(n.property("dominant-input").orElse(null)))
                    .mapToDouble(n -> Double.parseDouble(n.property("strength").orElse("0")))
                    .max().orElse(0);
            System.out.printf("  %s: sequential=%d nodes (max %.4f), batched=%d nodes (max %.4f)%n",
                    dominant, seqCount, seqMaxStrength, batchCount, batchMaxStrength);
        }

        System.out.printf("Batch effect finding: %s%n",
                sequentialDominants.size() > batchedDominants.size()
                        ? "CONFIRMED — sequential produces more diverse dominant inputs than batched"
                        : sequentialDominants.equals(batchedDominants)
                        ? "ACCEPTABLE — same dominant input diversity in both"
                        : "UNEXPECTED");

        // Classification-aware batching (#1277): batched pipeline must produce
        // at least the same dominant-input diversity as sequential.
        org.assertj.core.api.Assertions.assertThat(batchedDominants)
                .as("batched pipeline should produce same dominant-input diversity as sequential")
                .containsAll(sequentialDominants);
    }

    @Test @Order(8)
    void batchEffects_extremeBatchDoesNotSuppressMinorContexts() {
        var p = Scenarios.pipeline(Profiles.NEUTRAL, null);
        p.core.setHabitConfig(HABIT_ON);
        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 40, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);

        String[] contexts = {
                "You are attacked by a man with a weapon",
                "Mara mocked you in front of everyone",
                "You failed the important exam",
                "You were welcomed warmly and praised"
        };
        String[] subjects = {"attacker", "mara", "exam", "group"};
        int[] counts = {20, 20, 20, 5};

        for (int day = 0; day < 10; day++) {
            for (int ctx = 0; ctx < contexts.length; ctx++) {
                for (int k = 0; k < counts[ctx]; k++) {
                    p.clock.advance(Duration.ofMinutes(15));
                    p.memory.store(MemoryInput.of(
                            Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                            LongRunPipeline.TENANT,
                            contexts[ctx] + " (" + (day * 65 + ctx * 20 + k) + ")")
                            .withAttributes(Map.of("event-type", "observation", "subject", subjects[ctx])));
                }
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }

        var nodes = findBehavioralNodes(p);
        System.out.printf("""
                === Experiment 4b: Extreme Batch (4 contexts, unequal counts) ===
                Total behavioral nodes: %d
                """, nodes.size());
        for (var n : nodes) {
            System.out.printf("  %s: strength=%.4f, sources=%s%n",
                    n.property("dominant-input").orElse("?"),
                    Double.parseDouble(n.property("strength").orElse("0")),
                    n.property("source-count").orElse("?"));
        }

        var dominants = nodes.stream()
                .map(n -> n.property("dominant-input").orElse(""))
                .collect(Collectors.toSet());
        System.out.printf("Dominant inputs present: %s%n", dominants);
        System.out.printf("Batch effect finding: %s%n",
                dominants.size() >= 3
                        ? "ACCEPTABLE — most contexts produce distinct attractors"
                        : "CONCERNING — batching suppresses context diversity");

        // Classification-aware batching (#1277): with 4 distinct contexts,
        // at least 3 dominant inputs should emerge.
        org.assertj.core.api.Assertions.assertThat(dominants)
                .as("4-context batch should produce at least 3 distinct dominant inputs")
                .hasSizeGreaterThanOrEqualTo(3);
    }

    // ---- Helpers ----

    private static Map<String, Double> perturbVector(Map<String, Double> base, double maxPerturbation,
                                                      Random rng) {
        var perturbed = new LinkedHashMap<String, Double>();
        for (var e : base.entrySet()) {
            double perturbation = 1.0 + (rng.nextDouble() * 2 - 1) * maxPerturbation;
            perturbed.put(e.getKey(), Math.max(0, Math.min(1, e.getValue() * perturbation)));
        }
        return perturbed;
    }

    private static Map<String, Double> toActivationMap(ClassificationResult result) {
        var map = new LinkedHashMap<String, Double>();
        for (var act : result.activations()) {
            map.put(act.nodeId(), act.confidence());
        }
        return map;
    }

    private static void trainOnContext(LongRunPipeline p, String text, int days, int perDay) {
        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);

        for (int day = 0; day < days; day++) {
            for (int k = 0; k < perDay; k++) {
                p.clock.advance(Duration.ofMinutes(30));
                p.memory.store(MemoryInput.of(
                        Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                        LongRunPipeline.TENANT,
                        text + " in front of everyone (" + (day * perDay + k) + ")")
                        .withAttributes(Map.of("event-type", "observation", "subject", "mocker")));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
        }
    }

    private static Optional<String> findFingerprint(LongRunPipeline p, String dominantInput) {
        return p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL))
                .stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .filter(n -> dominantInput.equals(n.property("dominant-input").orElse(null)))
                .findFirst()
                .flatMap(n -> n.property(BehavioralSynthesisPhase.SITUATION_FINGERPRINT));
    }

    private static List<MindMapNode> findBehavioralNodes(LongRunPipeline p) {
        return p.mindMap.search(
                MindMapQuery.of(LongRunPipeline.TENANT, 100)
                        .withType(SubgraphTypes.BEHAVIORAL))
                .stream()
                .filter(n -> n.traits().contains("CapsGenerated"))
                .filter(n -> AGENT.equals(n.property("agent-id").orElse(null)))
                .toList();
    }
}
