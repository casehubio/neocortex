# Habit vs. Deliberation: Dual-Process Action Selection — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #597 — Habit vs. deliberation: dual-process action selection (Daw et al. 2005)
**Issue group:** #597

**Goal:** Add situation-fingerprinted habit reliability computation that modulates BehavioralPromptSection rendering between automatic, pull-toward, and deliberative framing based on how established a behavioral response is for the current situation.

**Architecture:** BehavioralSynthesisPhase (consolidation) persists a situation-fingerprint property on BEHAVIORAL nodes. At prompt rendering time, HabitReliabilityComputer computes a [0,1] reliability score from cosine similarity × experience depth × strength × arousal gate. BehavioralPromptSection renders habits with three-band framing (automatic/pull/tendency).

**Tech Stack:** Java 21, Quarkus, existing CAPS/MindMap/cognition infrastructure

## Global Constraints

- Java 21 source compiled on Java 26 JVM
- `HabitConfig.enabled` defaults to `false` — fingerprints are always written, rendering is gated
- All thresholds are design choices requiring calibration in longitudinal tests
- No new modules — changes span `mindmap-intelligence` and `cognition`
- EmergentLint applies: prompt text describes the character's state, never instructs

---

## Batch 1: Foundation — HabitConfig and HabitReliabilityComputer

### Task 1: HabitConfig record + HabitReliabilityComputer with unit tests

**Files:**
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitConfig.java`
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputer.java`
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/habit/ArousalContext.java`
- Create: `cognition/src/test/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputerTest.java`
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionDefaultBeans.java` — add HabitConfig @DefaultBean producer

**Interfaces:**
- Produces: `HabitConfig` — record with `enabled`, `habitThreshold`, `arousalOnset`, `arousalWidth`, `automaticBand`, `pullBand`, `fingerprintRetention`; `defaults()` factory
- Produces: `ArousalContext` — record with `currentArousal`, `baselineArousal`
- Produces: `HabitReliabilityComputer.parseFingerprint(String) → Map<String, Double>` — parses `nodeId:value|nodeId:value` format
- Produces: `HabitReliabilityComputer.cosineSimilarity(Map<String, Double>, Map<String, Double>) → double`
- Produces: `HabitReliabilityComputer.compute(Map<String, Double> currentVector, String storedFingerprint, int sourceCount, double strength, ArousalContext arousal, HabitConfig config) → double`

- [ ] **Step 1: Write HabitConfig record**

```java
package io.casehub.neocortex.cognition.habit;

public record HabitConfig(
    boolean enabled,
    int habitThreshold,
    double arousalOnset,
    double arousalWidth,
    double automaticBand,
    double pullBand,
    double fingerprintRetention
) {
    public static HabitConfig defaults() {
        return new HabitConfig(false, 10, 0.3, 0.3, 0.7, 0.3, 0.85);
    }
}
```

- [ ] **Step 2: Write ArousalContext record**

```java
package io.casehub.neocortex.cognition.habit;

public record ArousalContext(double currentArousal, double baselineArousal) {
    public double delta() { return currentArousal - baselineArousal; }
}
```

- [ ] **Step 3: Write failing tests for HabitReliabilityComputer**

```java
package io.casehub.neocortex.cognition.habit;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class HabitReliabilityComputerTest {

    private static final HabitConfig CONFIG = HabitConfig.defaults();

    @Test
    void parseFingerprint_roundTrip() {
        var map = Map.of("physical_threat", 0.80, "powerlessness", 0.55);
        String serialized = "physical_threat:0.80|powerlessness:0.55";
        assertEquals(map, HabitReliabilityComputer.parseFingerprint(serialized));
    }

    @Test
    void parseFingerprint_null_returnsEmpty() {
        assertTrue(HabitReliabilityComputer.parseFingerprint(null).isEmpty());
    }

    @Test
    void parseFingerprint_empty_returnsEmpty() {
        assertTrue(HabitReliabilityComputer.parseFingerprint("").isEmpty());
    }

    @Test
    void cosineSimilarity_identicalVectors() {
        var v = Map.of("a", 0.8, "b", 0.6);
        assertEquals(1.0, HabitReliabilityComputer.cosineSimilarity(v, v), 0.001);
    }

    @Test
    void cosineSimilarity_orthogonalVectors() {
        var a = Map.of("x", 1.0);
        var b = Map.of("y", 1.0);
        assertEquals(0.0, HabitReliabilityComputer.cosineSimilarity(a, b), 0.001);
    }

    @Test
    void cosineSimilarity_proportionalVectors() {
        var a = Map.of("a", 0.8, "b", 0.6);
        var b = Map.of("a", 0.4, "b", 0.3);
        assertEquals(1.0, HabitReliabilityComputer.cosineSimilarity(a, b), 0.001);
    }

    @Test
    void cosineSimilarity_emptyVector_returnsZero() {
        assertEquals(0.0, HabitReliabilityComputer.cosineSimilarity(Map.of(), Map.of("a", 1.0)), 0.001);
    }

    @Test
    void compute_noExperience_zeroReliability() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 0, 0.5, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void compute_fullHabit_highReliability() {
        var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80|powerlessness:0.55", 15, 0.85, arousal, CONFIG);
        assertTrue(result > 0.7, "Expected automatic band, got " + result);
    }

    @Test
    void compute_highArousal_suppressesHabit() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.9, 0.1);
        double result = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 15, 0.85, arousal, CONFIG);
        assertEquals(0.0, result, 0.01);
    }

    @Test
    void compute_baselineRelativeArousal_anxiousCharacter() {
        var current = Map.of("physical_threat", 0.8);
        var calmArousal = new ArousalContext(0.5, 0.1);
        var anxiousArousal = new ArousalContext(0.5, 0.5);
        double calmResult = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 15, 0.85, calmArousal, CONFIG);
        double anxiousResult = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 15, 0.85, anxiousArousal, CONFIG);
        assertTrue(anxiousResult > calmResult,
            "Anxious character (baseline 0.5) at arousal 0.5 should have higher habit reliability than calm character (baseline 0.1) at arousal 0.5");
    }

    @Test
    void compute_nullFingerprint_zeroReliability() {
        var current = Map.of("physical_threat", 0.8);
        var arousal = new ArousalContext(0.1, 0.1);
        double result = HabitReliabilityComputer.compute(
            current, null, 15, 0.85, arousal, CONFIG);
        assertEquals(0.0, result, 0.001);
    }

    @Test
    void smoothstep_belowRange_zero() {
        assertEquals(0.0, HabitReliabilityComputer.smoothstep(-0.5), 0.001);
    }

    @Test
    void smoothstep_aboveRange_one() {
        assertEquals(1.0, HabitReliabilityComputer.smoothstep(1.5), 0.001);
    }

    @Test
    void smoothstep_midpoint() {
        assertEquals(0.5, HabitReliabilityComputer.smoothstep(0.5), 0.001);
    }
}
```

- [ ] **Step 4: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=HabitReliabilityComputerTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation failure — classes don't exist

- [ ] **Step 5: Implement HabitReliabilityComputer**

```java
package io.casehub.neocortex.cognition.habit;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HabitReliabilityComputer {

    private HabitReliabilityComputer() {}

    public static Map<String, Double> parseFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) return Collections.emptyMap();
        var result = new LinkedHashMap<String, Double>();
        for (String part : fingerprint.split("\\|")) {
            int colon = part.lastIndexOf(':');
            if (colon > 0 && colon < part.length() - 1) {
                result.put(part.substring(0, colon), Double.parseDouble(part.substring(colon + 1)));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
        double dot = 0, normA = 0, normB = 0;
        for (var e : a.entrySet()) {
            normA += e.getValue() * e.getValue();
            Double bv = b.get(e.getKey());
            if (bv != null) dot += e.getValue() * bv;
        }
        for (double v : b.values()) normB += v * v;
        return (normA == 0 || normB == 0) ? 0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public static double smoothstep(double x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        return x * x * (3 - 2 * x);
    }

    public static double compute(Map<String, Double> currentVector, String storedFingerprint,
                                  int sourceCount, double strength,
                                  ArousalContext arousal, HabitConfig config) {
        Map<String, Double> fingerprint = parseFingerprint(storedFingerprint);
        if (fingerprint.isEmpty()) return 0.0;

        double contextMatch = cosineSimilarity(currentVector, fingerprint);
        double experienceDepth = Math.min(1.0, sourceCount / (double) config.habitThreshold());
        double arousalGate = 1.0 - smoothstep((arousal.delta() - config.arousalOnset()) / config.arousalWidth());

        return contextMatch * experienceDepth * strength * arousalGate;
    }
}
```

- [ ] **Step 6: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=HabitReliabilityComputerTest`
Expected: all 13 tests PASS

- [ ] **Step 7: Add HabitConfig @DefaultBean producer to CognitionDefaultBeans**

Add a producer method alongside existing config producers:
```java
@Produces @DefaultBean @Singleton
HabitConfig habitConfig() { return HabitConfig.defaults(); }
```

- [ ] **Step 8: Commit**

```bash
git add cognition/src/main/java/io/casehub/neocortex/cognition/habit/ \
       cognition/src/test/java/io/casehub/neocortex/cognition/habit/
git commit -m "feat(cognition): add HabitConfig, ArousalContext and HabitReliabilityComputer

Introduces the habit reliability formula: cosine similarity of situation
fingerprint × experience depth × response strength × baseline-relative
arousal gate. Pure static utility with no dependencies.

Refs #597"
```

---

## Batch 2: Consolidation — Fingerprint storage in BehavioralSynthesisPhase

### Task 2: Persist situation-fingerprint property during consolidation

**Files:**
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java`
- Modify: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhaseTest.java`

**Interfaces:**
- Consumes: none from Batch 1 (fingerprint serialization is inline)
- Produces: `situation-fingerprint` property on BEHAVIORAL MindMap nodes (sorted pipe-delimited `nodeId:value` pairs)

- [ ] **Step 1: Write failing test — fingerprint stored on new BEHAVIORAL node**

Add to `BehavioralSynthesisPhaseTest`:

```java
@Test
void run_storesFingerprint_onNewAttractorNode() {
    // Arrange: seed a graduated experience node with known classification
    // that settles to a known attractor (e.g., physical_threat → freeze)
    seedGraduatedExperience("physical_threat:0.80|powerlessness:0.60", "freeze");
    
    // Act
    phase.run(TENANT_ID, List.of());
    
    // Assert: BEHAVIORAL node has situation-fingerprint property
    var nodes = findBehavioralNodes("freeze");
    assertFalse(nodes.isEmpty(), "Expected a BEHAVIORAL node for freeze");
    var node = nodes.get(0);
    String fingerprint = node.properties().get("situation-fingerprint");
    assertNotNull(fingerprint, "Expected situation-fingerprint property");
    assertTrue(fingerprint.contains("physical_threat:"), "Fingerprint should contain physical_threat");
    assertTrue(fingerprint.contains("powerlessness:"), "Fingerprint should contain powerlessness");
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=BehavioralSynthesisPhaseTest#run_storesFingerprint_onNewAttractorNode`
Expected: FAIL — no `situation-fingerprint` property

- [ ] **Step 3: Implement fingerprint persistence in BehavioralSynthesisPhase**

Three changes to `BehavioralSynthesisPhase`:

**3a. Retain per-experience ClassificationResults.** In the classification loop (lines ~237-262), retain individual `ClassificationResult` objects alongside the merged `experienceActivations`. Store as `Map<String/*experienceNodeId*/, Map<String, Double>>` mapping each experience to its classification vector.

**3b. Serialize fingerprint.** Add a helper method:
```java
private String serializeFingerprint(Map<String, Double> activations) {
    return activations.entrySet().stream()
        .filter(e -> e.getValue() >= 0.1)
        .sorted(Map.Entry.comparingByKey())
        .map(e -> e.getKey() + ":" + String.format(Locale.ROOT, "%.2f", e.getValue()))
        .collect(Collectors.joining("|"));
}
```

**3c. Write fingerprint property.** In the create-or-update attractor node section (lines ~389-460):
- When **creating** a new node: set `situation-fingerprint` to the serialized activation vector for the matching dominant-input classifications (averaged if multiple)
- When **updating** an existing node: EMA-update the fingerprint component-wise with retention from `HabitConfig.fingerprintRetention()` (default 0.85). Inject `HabitConfig` or use a default retention constant.

For EMA update of fingerprint:
```java
private String emaUpdateFingerprint(String stored, Map<String, Double> incoming, double retention) {
    Map<String, Double> current = new LinkedHashMap<>();
    if (stored != null && !stored.isEmpty()) {
        for (String part : stored.split("\\|")) {
            int colon = part.lastIndexOf(':');
            if (colon > 0) current.put(part.substring(0, colon),
                Double.parseDouble(part.substring(colon + 1)));
        }
    }
    Map<String, Double> updated = new LinkedHashMap<>(current);
    for (var e : current.entrySet()) {
        Double inc = incoming.get(e.getKey());
        updated.put(e.getKey(), inc != null
            ? e.getValue() * retention + inc * (1 - retention)
            : e.getValue() * retention);
    }
    for (var e : incoming.entrySet()) {
        if (!current.containsKey(e.getKey())) {
            updated.put(e.getKey(), e.getValue() * (1 - retention));
        }
    }
    updated.values().removeIf(v -> v < 0.01);
    return serializeFingerprint(updated);
}
```

**3d. Per-experience sourcing.** For each BEHAVIORAL node being created/updated, select only the individual classifications whose dominant-input matches the node's `dominant-input` property. Average their activation vectors if multiple match. Use this averaged vector for the fingerprint EMA update.

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=BehavioralSynthesisPhaseTest#run_storesFingerprint_onNewAttractorNode`
Expected: PASS

- [ ] **Step 5: Write failing test — fingerprint EMA-updated on existing node**

```java
@Test
void run_emaUpdatesFingerprint_onExistingAttractorNode() {
    // Arrange: seed two batches of experiences with slightly different secondary activations
    seedGraduatedExperience("physical_threat:0.80|powerlessness:0.60", "freeze");
    phase.run(TENANT_ID, List.of());
    
    // Second batch with different secondary context
    seedGraduatedExperience("physical_threat:0.80|rejection:0.40", "freeze");
    phase.run(TENANT_ID, List.of());
    
    // Assert: fingerprint reflects EMA blend of both
    var node = findBehavioralNodes("freeze").get(0);
    String fingerprint = node.properties().get("situation-fingerprint");
    assertTrue(fingerprint.contains("physical_threat:"), "Should retain dominant");
    // Both secondary terms should be present (one decayed, one emerging)
}
```

- [ ] **Step 6: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=BehavioralSynthesisPhaseTest#run_emaUpdatesFingerprint_onExistingAttractorNode`
Expected: PASS

- [ ] **Step 7: Write failing test — per-experience fingerprint sourcing**

```java
@Test
void run_fingerprintUsesPerExperienceDominantInput_notBatchComposite() {
    // Arrange: two experiences in one batch with DIFFERENT dominant inputs
    // e.g., one physical_threat-dominated, one rejection-dominated
    seedGraduatedExperience("physical_threat:0.80|powerlessness:0.40", "freeze");
    seedGraduatedExperience("rejection:0.70|social_isolation:0.50", "withdraw");
    phase.run(TENANT_ID, List.of());
    
    // Assert: freeze node's fingerprint contains physical_threat but NOT rejection
    var freezeNode = findBehavioralNodes("freeze").get(0);
    String freezeFingerprint = freezeNode.properties().get("situation-fingerprint");
    assertTrue(freezeFingerprint.contains("physical_threat:"));
    assertFalse(freezeFingerprint.contains("rejection:"),
        "freeze fingerprint should not contain rejection — that's withdraw's context");
}
```

- [ ] **Step 8: Run all BehavioralSynthesisPhase tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=BehavioralSynthesisPhaseTest`
Expected: all tests PASS (new + existing)

- [ ] **Step 9: Commit**

```bash
git add mindmap-intelligence/
git commit -m "feat(mindmap-intelligence): persist situation-fingerprint on BEHAVIORAL nodes

BehavioralSynthesisPhase now stores a situation-fingerprint property on
each BEHAVIORAL attractor node — the CAPS input activation vector that
characterises the situations producing this response. EMA-updated with
retention 0.85 on each consolidation pass. Per-experience sourcing
ensures each node's fingerprint reflects only the situations matching
its dominant-input, not the batch composite.

Refs #597"
```

---

## Batch 3: Rendering — Situation-aware BehavioralPromptSection

### Task 3: Accessors — freshInputActivations and ArousalContext

**Files:**
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/AppraisalTickParticipant.java`
- Modify: `cognition/src/test/java/io/casehub/neocortex/cognition/appraisal/AppraisalTickParticipantTest.java`

**Interfaces:**
- Produces: `AppraisalTickParticipant.freshInputActivations(String agentId, String tenantId) → Optional<Map<String, Double>>`

- [ ] **Step 1: Write failing test for freshInputActivations**

Add to `AppraisalTickParticipantTest`:

```java
@Test
void freshInputActivations_returnsEmpty_whenNoFreshAppraisal() {
    // No tick has run
    var result = participant.freshInputActivations(AGENT_ID, TENANT_ID);
    assertTrue(result.isEmpty());
}

@Test
void freshInputActivations_returnsActivations_afterFreshAppraisal() {
    // Run a tick with an observation that triggers appraisal
    runTickWithObservation("attacked by an enemy");
    var result = participant.freshInputActivations(AGENT_ID, TENANT_ID);
    assertTrue(result.isPresent());
    assertFalse(result.get().isEmpty());
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=AppraisalTickParticipantTest#freshInputActivations*`
Expected: compilation failure

- [ ] **Step 3: Implement freshInputActivations**

Add to `AppraisalTickParticipant`:

```java
public Optional<Map<String, Double>> freshInputActivations(String agentId, String tenantId) {
    var state = agentState(agentId, tenantId);
    if (state == null || state.freshResult == null) return Optional.empty();
    var activations = state.inputActivations;
    if (activations == null || activations.isEmpty()) return Optional.empty();
    return Optional.of(Collections.unmodifiableMap(activations));
}
```

This returns the raw unfaded input activations only when `freshResult` is non-null (a fresh appraisal ran this tick), not the faded `currentInputActivations` which decays over time.

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=AppraisalTickParticipantTest`
Expected: all tests PASS

- [ ] **Step 5: Commit**

```bash
git add cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/ \
       cognition/src/test/java/io/casehub/neocortex/cognition/appraisal/
git commit -m "feat(cognition): add freshInputActivations accessor to AppraisalTickParticipant

Returns unfaded CAPS input activations only when a fresh appraisal ran
on this tick. Used by the habit rendering path — habit matching needs
the classification as it was at appraisal time, not decayed.

Refs #597"
```

### Task 4: BehavioralPromptSection two-path rendering + CognitionCore wiring

**Files:**
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSection.java`
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java`
- Modify: `cognition/src/test/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSectionTest.java`

**Interfaces:**
- Consumes: `HabitReliabilityComputer.compute()` from Task 1
- Consumes: `HabitReliabilityComputer.parseFingerprint()` from Task 1
- Consumes: `AppraisalTickParticipant.freshInputActivations()` from Task 3
- Consumes: `HabitConfig` from Task 1
- Consumes: `ArousalContext` from Task 1

- [ ] **Step 1: Write failing test — habit framing at automatic band**

Add to `BehavioralPromptSectionTest`:

```java
@Test
void render_habitAutomatic_whenHighReliability() {
    // Arrange: BEHAVIORAL node with strong fingerprint match, high strength,
    // high source-count, calm arousal
    var node = createBehavioralNode("freeze", "physical_threat",
        Map.of("strength", "0.85", "source-count", "15",
               "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55"));
    setPromptEligible(node, false); // Not in tendency top-K
    
    // Current classification matches the fingerprint
    setFreshActivations(Map.of("physical_threat", 0.80, "powerlessness", 0.60));
    setArousal(0.1, 0.1); // calm
    enableHabits();
    
    // Act
    var sections = section.renderPromptSections(renderContext);
    
    // Assert
    String text = sectionsText(sections);
    assertTrue(text.contains("without thinking") || text.contains("automatic"),
        "High reliability should render with automatic framing, got: " + text);
}
```

- [ ] **Step 2: Write failing test — habit framing at pull-toward band**

```java
@Test
void render_habitPullToward_whenModerateReliability() {
    var node = createBehavioralNode("freeze", "physical_threat",
        Map.of("strength", "0.60", "source-count", "5",
               "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55"));
    setFreshActivations(Map.of("physical_threat", 0.75, "rejection", 0.40));
    setArousal(0.1, 0.1);
    enableHabits();
    
    var sections = section.renderPromptSections(renderContext);
    String text = sectionsText(sections);
    assertTrue(text.contains("familiar pull") || text.contains("pull toward"),
        "Moderate reliability should render pull-toward framing, got: " + text);
}
```

- [ ] **Step 3: Write failing test — arousal suppresses habits**

```java
@Test
void render_noHabit_whenHighArousal() {
    var node = createBehavioralNode("freeze", "physical_threat",
        Map.of("strength", "0.85", "source-count", "15",
               "situation-fingerprint", "physical_threat:0.80"));
    setFreshActivations(Map.of("physical_threat", 0.80));
    setArousal(0.9, 0.1); // highly aroused above baseline
    enableHabits();
    
    var sections = section.renderPromptSections(renderContext);
    String text = sectionsText(sections);
    assertFalse(text.contains("without thinking"),
        "High arousal should suppress automatic framing");
}
```

- [ ] **Step 4: Write failing test — competition group capping**

```java
@Test
void render_competitionCapped_whenStrongerCompetitorPromptEligible() {
    // "flight" is prompt-eligible with higher strength
    var flightNode = createBehavioralNode("flight", "physical_threat",
        Map.of("strength", "0.90", "source-count", "20",
               "prompt-eligible", "true"));
    // "freeze" has a habit match but is in the same competition group (defensive_direction)
    var freezeNode = createBehavioralNode("freeze", "physical_threat",
        Map.of("strength", "0.85", "source-count", "15",
               "situation-fingerprint", "physical_threat:0.80"));
    setFreshActivations(Map.of("physical_threat", 0.80));
    setArousal(0.1, 0.1);
    setCompetitionGroups(Map.of("freeze", Set.of("approach", "cautious_approach",
        "withdraw", "fight", "flight", "freeze", "fawn"),
        "flight", Set.of("approach", "cautious_approach",
        "withdraw", "fight", "flight", "freeze", "fawn")));
    enableHabits();
    
    var sections = section.renderPromptSections(renderContext);
    String text = sectionsText(sections);
    assertTrue(text.contains("pull") && text.contains("flight"),
        "Competition-capped habit should be pull-toward with winner mentioned");
    assertFalse(text.contains("without thinking"),
        "Competition-capped habit should never be automatic");
}
```

- [ ] **Step 5: Write failing test — deduplication between paths**

```java
@Test
void render_habitFramingTakesPrecedence_overTendencyFraming() {
    // Node is both prompt-eligible (tendency) and habit-matched
    var node = createBehavioralNode("freeze", "physical_threat",
        Map.of("strength", "0.85", "source-count", "15",
               "situation-fingerprint", "physical_threat:0.80",
               "prompt-eligible", "true"));
    setFreshActivations(Map.of("physical_threat", 0.80));
    setArousal(0.1, 0.1);
    enableHabits();
    
    var sections = section.renderPromptSections(renderContext);
    String text = sectionsText(sections);
    // Should use habit framing, not tendency framing
    assertTrue(text.contains("without thinking") || text.contains("automatic"),
        "Habit framing should take precedence over tendency framing");
    // Should not render twice
    long freezeCount = text.lines().filter(l -> l.contains("freeze")).count();
    assertTrue(freezeCount <= 2, "freeze should not be rendered more than once in the section");
}
```

- [ ] **Step 6: Run all new tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=BehavioralPromptSectionTest`
Expected: compilation failures or assertion failures on new tests

- [ ] **Step 7: Extend BehavioralPromptSection constructor**

Add three new constructor parameters following the established injection pattern:
```java
// Classification accessor: agentId, tenantId → Optional<Map<String, Double>>
private final BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor;
// Mood accessor: agentId, tenantId → Optional<ArousalContext>
private final BiFunction<String, String, Optional<ArousalContext>> arousalAccessor;
// Competition groups: capsNodeId → Set<capsNodeId> of competitors
private final Supplier<Map<String, Set<String>>> competitionGroupAccessor;
private final HabitConfig habitConfig;
```

- [ ] **Step 8: Implement habit rendering path in BehavioralPromptSection.render()**

In the `renderPromptSections` method, after the existing tendency-rendering Path 1:

```java
// Path 2 — Habit rendering (gated)
if (habitConfig.enabled()) {
    classificationAccessor.apply(context.agentId(), context.tenantId())
        .ifPresent(currentVector -> {
            // Find dominant input(s) from current classification
            String dominantInput = currentVector.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
            if (dominantInput == null) return;
            
            // Query BEHAVIORAL nodes matching dominant input for this agent
            var query = MindMapQuery.builder()
                .tenant(context.tenantId())
                .subgraph("BEHAVIORAL")
                .traits(Set.of("CapsGenerated"))
                .propertyFilter("agent-id", context.agentId())
                .propertyFilter("dominant-input", dominantInput)
                .build();
            var habitNodes = mindMapStore.search(query);
            
            // Compute reliability for each
            ArousalContext arousal = arousalAccessor.apply(context.agentId(), context.tenantId())
                .orElse(new ArousalContext(0, 0));
            
            Map<String, Double> reliabilities = new LinkedHashMap<>();
            Map<String, MindMapNode> bestByOutput = new LinkedHashMap<>();
            
            for (var node : habitNodes) {
                String capsNodeId = node.properties().get("caps-node-id");
                int sourceCount = Integer.parseInt(
                    node.properties().getOrDefault("source-count", "0"));
                double strength = Double.parseDouble(
                    node.properties().getOrDefault("strength", "0"));
                String fingerprint = node.properties().get("situation-fingerprint");
                
                double reliability = HabitReliabilityComputer.compute(
                    currentVector, fingerprint, sourceCount, strength, arousal, habitConfig);
                
                if (reliability >= habitConfig.pullBand()) {
                    // Intra-path dedup: keep highest reliability per caps-node-id
                    Double existing = reliabilities.get(capsNodeId);
                    if (existing == null || reliability > existing) {
                        reliabilities.put(capsNodeId, reliability);
                        bestByOutput.put(capsNodeId, node);
                    }
                }
            }
            
            // Competition group capping
            Map<String, Set<String>> groups = competitionGroupAccessor.get();
            
            // Render habit entries
            for (var entry : bestByOutput.entrySet()) {
                String capsNodeId = entry.getKey();
                double reliability = reliabilities.get(capsNodeId);
                MindMapNode node = entry.getValue();
                
                // Check competition: is there a prompt-eligible node in same group
                // with higher strength?
                boolean capped = isCompetitionCapped(capsNodeId, node, groups, tendencyNodes);
                if (capped) {
                    reliability = Math.min(reliability, habitConfig.automaticBand() - 0.01);
                }
                
                // Render with appropriate framing
                renderHabitEntry(builder, capsNodeId, reliability, node, capped, tendencyNodes, groups);
                
                // Mark as rendered for inter-path dedup
                renderedCapsNodeIds.add(capsNodeId);
            }
        });
}
```

- [ ] **Step 9: Implement renderHabitEntry helper**

```java
private void renderHabitEntry(StringBuilder builder, String capsNodeId,
                               double reliability, MindMapNode node,
                               boolean capped, List<MindMapNode> tendencyNodes,
                               Map<String, Set<String>> groups) {
    String response = capsNodeId.replace('_', ' ');
    if (reliability >= habitConfig.automaticBand()) {
        builder.append("Without thinking, you ").append(response)
            .append(" — this is automatic, a pattern from many similar moments.\n");
    } else if (reliability >= habitConfig.pullBand()) {
        if (capped) {
            String winner = findCompetitionWinner(capsNodeId, groups, tendencyNodes);
            builder.append("You feel a pull toward ").append(response)
                .append(", though your stronger tendency is toward ")
                .append(winner.replace('_', ' ')).append(".\n");
        } else {
            builder.append("You feel a familiar pull toward ").append(response)
                .append(" — you've been here before.\n");
        }
    }
}
```

- [ ] **Step 10: Wire accessors in CognitionCore.promptSectionsInternal()**

In `CognitionCore`, modify the `BehavioralPromptSection` construction:

```java
// Classification accessor
BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor =
    appraisalTickParticipant != null
        ? appraisalTickParticipant::freshInputActivations
        : (a, t) -> Optional.empty();

// Mood accessor
BiFunction<String, String, Optional<ArousalContext>> arousalAccessor = (agentId, tenantId) -> {
    var view = agentView(agentId, tenantId);
    if (view == null) return Optional.empty();
    var mood = view.moodState();
    if (mood == null) return Optional.empty();
    return Optional.of(new ArousalContext(mood.arousal(), moodBaseline.arousal()));
};

// Competition group accessor
Supplier<Map<String, Set<String>>> competitionGroupAccessor = () -> {
    if (capsEngine == null) return Map.of();
    return buildCompetitionGroupMap(capsEngine.topology());
};

new BehavioralPromptSection(mindMapStore, gutFeelingParticipant,
    classificationAccessor, arousalAccessor, competitionGroupAccessor, habitConfig);
```

- [ ] **Step 11: Run all tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=BehavioralPromptSectionTest`
Expected: all tests PASS (new + existing)

- [ ] **Step 12: Run full cognition module tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition`
Expected: all tests PASS — existing BehavioralPromptSection behavior unchanged (habit disabled by default)

- [ ] **Step 13: Run full build**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install`
Expected: BUILD SUCCESS

- [ ] **Step 14: Commit**

```bash
git add cognition/
git commit -m "feat(cognition): add habit-aware rendering to BehavioralPromptSection

BehavioralPromptSection now runs two query paths: the existing tendency
path (prompt-eligible nodes, unchanged) and a new habit path (situation-
matched nodes with reliability-based framing). Three rendering bands:
automatic (>0.7), pull-toward (0.3-0.7), deliberative (<0.3).

Competition group capping prevents habit framing from contradicting
stronger tendencies. Inter-path deduplication ensures habit framing takes
precedence when a node appears in both paths.

Feature-gated by HabitConfig.enabled (default false). Fingerprints are
always written during consolidation; rendering is gated.

Refs #597"
```

---

## References

- [2026-11-30-habit-deliberation-dual-process-design.md] — design spec this plan implements
- [BehavioralSynthesisPhase.java] — consolidation-time attractor crystallisation
- [BehavioralPromptSection.java] — prompt rendering for behavioral tendencies
- [AppraisalTickParticipant.java] — tick-time classification data source
- [CognitionCore.java] — pipeline composition and section wiring
- [CognitionDefaultBeans.java] — default bean producers for config records
- [CapsSettler.java:321] — smoothstep reference implementation
- [EmotionMapper.java:62] — smoothstep-shaped ramp reference
- [GitHub #597] — focal issue
