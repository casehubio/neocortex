# CBR Outcome Feedback to Habit System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #1262 — Cross-system feedback from CBR outcome learning
**Issue group:** #1262

**Goal:** Add two indirect feedback pathways from CBR outcome learning to the habit system: formation speed modulation (consolidation time) and arousal threshold modulation (render time).

**Architecture:** Store a `context-outcome-ema` property on BEHAVIORAL subgraph nodes, updated per consolidation pass from `ClassificationOutcomeEvaluator.evaluate()` successRate. Formation speed scales the boosted strength input before the EMA update. Arousal threshold lowers the effective arousal onset at render time. Both are gated by a single opt-in toggle.

**Tech Stack:** Java 21, Quarkus 3.32.2, SmallRye Config

## Global Constraints

- Feature is opt-in: `casehub.mindmap.consolidation.behavioral.outcome-feedback-enabled=false` by default
- All new config parameters are design choices — no literature values
- Backward compatibility: absent `context-outcome-ema` = no modulation = existing behaviour preserved
- Property name constant: `context-outcome-ema` stored on BEHAVIORAL nodes alongside existing `strength`, `situation-fingerprint` etc.
- Module boundaries: formation speed changes in `mindmap-intelligence`, arousal threshold changes in `cognition`

---

## Batch 1: Config and formation speed pathway

### Task 1: Extend BehavioralSynthesisConfig with outcome feedback parameters

**Files:**
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisConfig.java`
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java` (constructor reads new config)

**Interfaces:**
- Produces: `BehavioralSynthesisConfig.outcomeFeedbackEnabled()` → boolean, `outcomeEmaRetention()` → double, `cautionFloor()` → double

- [ ] **Step 1: Add three new methods to BehavioralSynthesisConfig**

Use `ide_insert_member` to add after `displacementDecay()`:

```java
@WithDefault("false")
boolean outcomeFeedbackEnabled();

@WithDefault("0.8")
double outcomeEmaRetention();

@WithDefault("0.5")
double cautionFloor();
```

- [ ] **Step 2: Read new config in BehavioralSynthesisPhase constructor**

In the CDI constructor (line 128), add fields and read from config:

```java
private final boolean outcomeFeedbackEnabled;
private final double outcomeEmaRetention;
private final double cautionFloor;
```

In the CDI constructor body:
```java
this.outcomeFeedbackEnabled = c != null && c.outcomeFeedbackEnabled();
this.outcomeEmaRetention    = c != null ? c.outcomeEmaRetention() : 0.8;
this.cautionFloor           = c != null ? c.cautionFloor() : 0.5;
```

In the test constructor (line 178), add defaults:
```java
this.outcomeFeedbackEnabled = false;
this.outcomeEmaRetention    = 0.8;
this.cautionFloor           = 0.5;
```

- [ ] **Step 3: Add a test constructor overload that accepts outcome feedback params**

After the existing test constructors, add:

```java
public BehavioralSynthesisPhase(MindMapStore store,
                                CapsEngine capsEngine,
                                SituationClassifier classifier,
                                int maxPerPass,
                                CbrRecordStore cbrRecordStore,
                                io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults effectiveDefaults,
                                io.casehub.neocortex.cognition.situational.SituationalSnapshotAccessor snapshotAccessor,
                                boolean outcomeFeedbackEnabled,
                                double outcomeEmaRetention,
                                double cautionFloor) {
    this(store, capsEngine, classifier, maxPerPass, cbrRecordStore, effectiveDefaults, snapshotAccessor);
    // Override the defaults set by the delegated constructor — requires fields to be non-final
}
```

Note: the existing fields are final. The simplest approach is to make `outcomeFeedbackEnabled`, `outcomeEmaRetention`, `cautionFloor` non-final and assign in both constructors. Or add a package-private setter used by tests. Follow the pattern used by `setClock()` (line 206) — a volatile field with a setter.

- [ ] **Step 4: Verify compilation**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml compile -pl . -Dstyle.color=never`
Expected: BUILD SUCCESS

- [ ] **Step 5: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisConfig.java
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java
git commit -m "feat(config): add outcome feedback parameters to BehavioralSynthesisConfig Refs #1262"
```

### Task 2: Formation speed modulation in createOrStrengthenAttractor

**Files:**
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java`
- Modify: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhaseTest.java`

**Interfaces:**
- Consumes: `BehavioralSynthesisConfig.outcomeFeedbackEnabled()`, `cautionFloor()`, `outcomeEmaRetention()` from Task 1
- Produces: `context-outcome-ema` property written to BEHAVIORAL nodes; formation modulation applied to `newStrength` computation

- [ ] **Step 1: Write failing test — formation speed modulated by outcome EMA**

In `BehavioralSynthesisPhaseTest`, add a test that:
1. Creates a BEHAVIORAL attractor node with `context-outcome-ema=0.5` and `dominant-input=physical_threat` and `agent-id=agent-1`
2. Runs the phase with outcome feedback enabled
3. Asserts the resulting strength is lower than when `context-outcome-ema=1.0`

```java
@Test
void outcomeFeedback_badOutcomesSlowFormation() {
    // Setup: graduated node classified as physical_threat
    // Create existing BEHAVIORAL node with context-outcome-ema=0.5
    // Run phase
    // Assert strength < strength when ema=1.0
}
```

The exact test body depends on the existing test helper patterns in `BehavioralSynthesisPhaseTest`. Use the existing test setup pattern (store, capsEngine, classifier stubs).

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -Dtest=BehavioralSynthesisPhaseTest#outcomeFeedback_badOutcomesSlowFormation -pl . -Dstyle.color=never`
Expected: FAIL (no modulation code exists yet)

- [ ] **Step 3: Implement formation speed modulation**

In `BehavioralSynthesisPhase.run()`, before the partition loop (around line 288):
- Read `context-outcome-ema` from existing BEHAVIORAL nodes matching this partition's dominant-input + agent-id
- If absent or if `outcomeFeedbackEnabled` is false, default to 1.0

In `createOrStrengthenAttractor()` (around line 439), between the boost computation and the EMA update:
```java
double outcomeModulation = outcomeFeedbackEnabled
    ? cautionFloor + outcomeEma * (1 - cautionFloor)
    : 1.0;
double modulatedStrength = boostedStrength * outcomeModulation;
double newStrength = Math.min(1.0,
    currentStrength * emaRetention + modulatedStrength * (1 - emaRetention));
```

Pass `outcomeEma` as a parameter to `createOrStrengthenAttractor()`.

- [ ] **Step 4: Implement EMA write after CBR outcome recording**

In `BehavioralSynthesisPhase.run()`, after the existing CBR outcome recording loop (after line 369):
```java
if (outcomeFeedbackEnabled && cbrRecordStore != null) {
    CbrOutcome outcome = ...; // already computed above
    double successRate = outcome.successRate();
    // Update context-outcome-ema on all BEHAVIORAL nodes with this dominant-input + agent-id
    store.search(MindMapQuery.of(tenantId, 2000).withType(SubgraphTypes.BEHAVIORAL)
                 .withPropertyFilter("agent-id", agentId)
                 .withPropertyFilter("dominant-input", dominantInput))
         .stream()
         .filter(n -> n.traits().contains("CapsGenerated"))
         .forEach(n -> {
             double oldEma = n.property("context-outcome-ema")
                              .map(Double::parseDouble).orElse(1.0);
             double newEma = oldEma * outcomeEmaRetention
                             + successRate * (1 - outcomeEmaRetention);
             store.updateNode(n.id(),
                 NodeUpdate.empty().withPropertiesToSet(
                     Map.of("context-outcome-ema", String.valueOf(newEma))),
                 tenantId);
         });
}
```

Note: the `outcome` variable is already computed inside the partition loop. Restructure to lift it before the EMA write, or recompute — the evaluation is a cheap pure function.

- [ ] **Step 5: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -Dtest=BehavioralSynthesisPhaseTest#outcomeFeedback_badOutcomesSlowFormation -pl . -Dstyle.color=never`
Expected: PASS

- [ ] **Step 6: Write test — toggle disabled means no modulation and no EMA writes**

```java
@Test
void outcomeFeedback_disabledToggle_noModulationNoEmaWrite() {
    // Setup: graduated node, outcome feedback disabled (default)
    // Run phase
    // Assert: no context-outcome-ema property written
    // Assert: strength is same as without the feature
}
```

- [ ] **Step 7: Run test, verify pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -Dtest=BehavioralSynthesisPhaseTest#outcomeFeedback_disabledToggle_noModulationNoEmaWrite -pl . -Dstyle.color=never`
Expected: PASS

- [ ] **Step 8: Write test — absent property defaults to no modulation**

```java
@Test
void outcomeFeedback_absentProperty_noModulation() {
    // Setup: graduated node, outcome feedback enabled, but BEHAVIORAL node has no context-outcome-ema
    // Run phase
    // Assert: strength computed as if outcomeModulation = 1.0
    // Assert: context-outcome-ema IS written (first write)
}
```

- [ ] **Step 9: Run test, verify pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -Dtest=BehavioralSynthesisPhaseTest#outcomeFeedback_absentProperty_noModulation -pl . -Dstyle.color=never`
Expected: PASS

- [ ] **Step 10: Run full BehavioralSynthesisPhaseTest suite for regression**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -Dtest=BehavioralSynthesisPhaseTest -pl . -Dstyle.color=never`
Expected: All tests PASS

- [ ] **Step 11: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java
git add mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhaseTest.java
git commit -m "feat(habit): formation speed modulation from CBR outcome EMA Refs #1262"
```

## Batch 2: Arousal threshold pathway

### Task 3: Extend HabitConfig and HabitReliabilityComputer with onset modulation

**Files:**
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitConfig.java`
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputer.java`
- Modify: `cognition/src/test/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputerTest.java`
- Modify: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/HabitDefaults.java`

**Interfaces:**
- Produces: `HabitConfig.maxOnsetReduction()` → double (default 0.15); `HabitReliabilityComputer.compute()` overload accepting `double contextOutcomeEma`

- [ ] **Step 1: Write failing test — compute with contextOutcomeEma lowers reliability**

In `HabitReliabilityComputerTest`, add:

```java
@Test
void compute_badOutcomeEma_lowersReliabilityUnderArousal() {
    var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
    var arousal = new ArousalContext(0.2, 0);
    var config = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    double goodResult = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80|powerlessness:0.55",
            15, 0.85, arousal, config, 1.0);
    double badResult = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80|powerlessness:0.55",
            15, 0.85, arousal, config, 0.0);

    assertTrue(goodResult > badResult,
            "Bad outcome EMA should lower reliability: good=" + goodResult + " bad=" + badResult);
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f cognition/pom.xml test -Dtest=HabitReliabilityComputerTest#compute_badOutcomeEma_lowersReliabilityUnderArousal -pl . -Dstyle.color=never`
Expected: FAIL (overload doesn't exist)

- [ ] **Step 3: Add maxOnsetReduction to HabitConfig**

Add a 7th field `maxOnsetReduction` to the record. Update `defaults()` to include `0.15`. Update `withOverrides()` to merge from `HabitDefaults`. Add `maxOnsetReduction` to `HabitDefaults` as a nullable `Double`.

HabitConfig becomes:
```java
public record HabitConfig(
        boolean enabled,
        int habitThreshold,
        double arousalOnset,
        double arousalWidth,
        double automaticBand,
        double pullBand,
        double maxOnsetReduction
) {
    public static HabitConfig defaults() {
        return new HabitConfig(false, 10, 0.3, 0.3, 0.7, 0.3, 0.15);
    }
    // withOverrides updated to include maxOnsetReduction
}
```

HabitDefaults becomes:
```java
public record HabitDefaults(
    Integer habitThreshold,
    Double arousalOnset,
    Double arousalWidth,
    Double maxOnsetReduction
) {
    public static HabitDefaults empty() {
        return new HabitDefaults(null, null, null, null);
    }
}
```

- [ ] **Step 4: Fix all compilation errors from the record change**

Adding a field to a record changes every constructor call site. Use `ide_find_references` on `HabitConfig` to find all call sites and update them. The existing 6-arg calls need a 7th argument (`0.15` for default, or the appropriate value).

Similarly for `HabitDefaults` — find all `new HabitDefaults(...)` calls and add the 4th argument.

- [ ] **Step 5: Add compute overload to HabitReliabilityComputer**

Add a new overload that accepts `contextOutcomeEma`:

```java
public static double compute(Map<String, Double> currentVector, String storedFingerprint,
                              int sourceCount, double strength,
                              ArousalContext arousal, HabitConfig config,
                              double contextOutcomeEma) {
    Map<String, Double> fingerprint = parseFingerprint(storedFingerprint);
    if (fingerprint.isEmpty()) return 0.0;

    double contextMatch = cosineSimilarity(currentVector, fingerprint);
    double experienceDepth = Math.min(1.0, sourceCount / (double) config.habitThreshold());
    double effectiveOnset = config.arousalOnset()
        - (1 - contextOutcomeEma) * config.maxOnsetReduction();
    double arousalGate = 1.0 - smoothstep(
        (arousal.delta() - effectiveOnset) / config.arousalWidth());

    return contextMatch * experienceDepth * strength * arousalGate;
}
```

The existing 6-arg `compute()` delegates to the new overload with `contextOutcomeEma = 1.0`.

- [ ] **Step 6: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f cognition/pom.xml test -Dtest=HabitReliabilityComputerTest#compute_badOutcomeEma_lowersReliabilityUnderArousal -pl . -Dstyle.color=never`
Expected: PASS

- [ ] **Step 7: Write test — contextOutcomeEma=1.0 matches existing behaviour**

```java
@Test
void compute_goodOutcomeEma_matchesExistingBehaviour() {
    var current = Map.of("physical_threat", 0.8, "powerlessness", 0.6);
    var arousal = new ArousalContext(0.2, 0);
    var config = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    double withEma = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80|powerlessness:0.55",
            15, 0.85, arousal, config, 1.0);
    double without = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80|powerlessness:0.55",
            15, 0.85, arousal, config);

    assertEquals(withEma, without, 1e-9,
            "contextOutcomeEma=1.0 should match the no-arg overload");
}
```

- [ ] **Step 8: Write test — zero arousal means no onset effect**

```java
@Test
void compute_zeroArousal_outcomeEmaHasNoEffect() {
    var current = Map.of("physical_threat", 0.8);
    var arousal = new ArousalContext(0, 0);
    var config = new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);

    double good = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 15, 0.85, arousal, config, 1.0);
    double bad = HabitReliabilityComputer.compute(
            current, "physical_threat:0.80", 15, 0.85, arousal, config, 0.0);

    assertEquals(good, bad, 1e-9,
            "At zero arousal, outcome EMA should have no effect on reliability");
}
```

- [ ] **Step 9: Run full test suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f cognition/pom.xml test -Dtest=HabitReliabilityComputerTest -pl . -Dstyle.color=never`
Expected: All tests PASS

- [ ] **Step 10: Commit**

```bash
git add cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitConfig.java
git add cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputer.java
git add cognition/src/test/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputerTest.java
git add cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/HabitDefaults.java
git commit -m "feat(habit): add maxOnsetReduction to HabitConfig and compute overload Refs #1262"
```

### Task 4: Wire arousal threshold modulation in BehavioralPromptSection

**Files:**
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSection.java`
- Modify: `cognition/src/test/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSectionTest.java`

**Interfaces:**
- Consumes: `HabitReliabilityComputer.compute(currentVector, fingerprint, sourceCount, strength, arousal, config, contextOutcomeEma)` from Task 3
- Consumes: `context-outcome-ema` property on BEHAVIORAL nodes from Task 2

- [ ] **Step 1: Write failing test — bad outcome EMA lowers rendered reliability**

In `BehavioralPromptSectionTest`, add a test that:
1. Creates BEHAVIORAL nodes with `context-outcome-ema=0.3` property
2. Renders the habit path
3. Asserts the rendered output uses a lower reliability band than the same node without the property

```java
@Test
void renderHabitPath_badOutcomeEma_lowersBand() {
    // Setup: BEHAVIORAL node with high strength, situation-fingerprint, and context-outcome-ema=0.3
    // Create matching tick-time classification vector
    // Create arousal context with moderate arousal (e.g., 0.2)
    // Render
    // Assert: output contains pull-toward framing (not automatic)
}
```

- [ ] **Step 2: Run test to verify it fails**

Expected: FAIL (BehavioralPromptSection doesn't read context-outcome-ema yet)

- [ ] **Step 3: Implement arousal threshold modulation in renderHabitPath**

In `BehavioralPromptSection.renderHabitPath()`, around line 136 where `HabitReliabilityComputer.compute()` is called:

1. Read `context-outcome-ema` from the BEHAVIORAL node:
```java
double contextOutcomeEma = node.property("context-outcome-ema")
    .map(Double::parseDouble).orElse(1.0);
```

2. Call the new 7-arg compute overload:
```java
double reliability = HabitReliabilityComputer.compute(
    currentVector, fingerprint, sourceCount, strength, arousal,
    effectiveConfig, contextOutcomeEma);
```

- [ ] **Step 4: Run test to verify it passes**

Expected: PASS

- [ ] **Step 5: Write test — absent property means no modulation**

```java
@Test
void renderHabitPath_absentOutcomeEma_noModulation() {
    // Setup: BEHAVIORAL node WITHOUT context-outcome-ema property
    // Render
    // Assert: reliability matches existing behaviour (as if ema=1.0)
}
```

- [ ] **Step 6: Run full BehavioralPromptSectionTest suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f cognition/pom.xml test -Dtest=BehavioralPromptSectionTest -pl . -Dstyle.color=never`
Expected: All tests PASS

- [ ] **Step 7: Commit**

```bash
git add cognition/src/main/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSection.java
git add cognition/src/test/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSectionTest.java
git commit -m "feat(habit): arousal threshold modulation from context-outcome-ema Refs #1262"
```

## Batch 3: Integration and documentation

### Task 5: Full-module regression and pipeline defaults

**Files:**
- Modify: `cognition/src/main/resources/cognitive-pipeline-defaults.properties` (add outcome feedback defaults)
- Test: existing test suites across both modules

**Interfaces:**
- Consumes: all previous tasks

- [ ] **Step 1: Add outcome feedback parameters to pipeline defaults**

In `cognitive-pipeline-defaults.properties`, add:

```properties
# CBR outcome feedback to habit system (§4, §5 of #1262 design)
# Formation speed: bad outcomes cap asymptotic strength at cautionFloor ratio.
# Arousal threshold: bad outcomes lower the arousal onset for deliberation switching.
casehub.mindmap.consolidation.behavioral.outcome-feedback-enabled=false
casehub.mindmap.consolidation.behavioral.outcome-ema-retention=0.8
casehub.mindmap.consolidation.behavioral.caution-floor=0.5
```

Note: `maxOnsetReduction` lives on `HabitConfig` (already has defaults via `HabitConfig.defaults()`), not in pipeline properties.

- [ ] **Step 2: Run mindmap-intelligence module tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f mindmap-intelligence/pom.xml test -pl . -Dstyle.color=never`
Expected: All tests PASS

- [ ] **Step 3: Run cognition module tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn -f cognition/pom.xml test -pl . -Dstyle.color=never`
Expected: All tests PASS

- [ ] **Step 4: Run full project build**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install -DskipTests=false -Dstyle.color=never`
Expected: BUILD SUCCESS

- [ ] **Step 5: Commit**

```bash
git add cognition/src/main/resources/cognitive-pipeline-defaults.properties
git commit -m "feat(config): add outcome feedback defaults to pipeline properties Refs #1262"
```

### Task 6: Update contributor guide and CLAUDE.md

**Files:**
- Modify: `docs/guides/contributor-guide.md` (mention outcome feedback in cognition section)
- Modify: `CLAUDE.md` (update BehavioralSynthesisPhase and HabitConfig descriptions)

**Interfaces:**
- Consumes: all previous tasks

- [ ] **Step 1: Update contributor guide**

Add a paragraph under the cognition/habit section explaining the two feedback pathways, their config parameters, and the toggle.

- [ ] **Step 2: Update CLAUDE.md**

Update the `BehavioralSynthesisConfig` description to mention `outcomeFeedbackEnabled`, `outcomeEmaRetention`, `cautionFloor`. Update the `HabitConfig` description to mention `maxOnsetReduction`. Update the `BehavioralSynthesisPhase` description to mention context-outcome-ema property writes and formation speed modulation. Update the `BehavioralPromptSection` description to mention arousal onset modulation from context-outcome-ema.

- [ ] **Step 3: Commit**

```bash
git add docs/guides/contributor-guide.md CLAUDE.md
git commit -m "docs: document CBR outcome feedback pathways Refs #1262"
```

## References

- `docs/specs/issue-1262-cbr-outcome-feedback/2026-12-05-cbr-outcome-feedback-design.md` — design spec
- `docs/specs/issue-1262-cbr-outcome-feedback/decisions.md` — 7 validated decisions
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java` — formation integration point
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/BehavioralSynthesisConfig.java` — config interface
- `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitReliabilityComputer.java` — arousal gate formula
- `cognition/src/main/java/io/casehub/neocortex/cognition/habit/HabitConfig.java` — habit config record
- `cognition/src/main/java/io/casehub/neocortex/cognition/prompt/BehavioralPromptSection.java` — arousal integration point
- `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/HabitDefaults.java` — per-agent override record
- `cognition/src/test/java/io/casehub/neocortex/cognition/habit/OutcomeFeedbackSpikeTest.java` — spike validation
- GitHub #1262 — focal issue
- GitHub #597 — parent (habit/deliberation dual-process)
