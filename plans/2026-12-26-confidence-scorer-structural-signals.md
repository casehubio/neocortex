# Confidence Scorer Structural Signals Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `docs/specs/issue-1445-confidence-scorer-refac/2026-12-26-confidence-scorer-structural-signals-design.md`
**Focal issue:** #1434 — F12: Confidence scorer refactoring — structural signals over LLM self-calibration
**Issue group:** #1434

**Goal:** Replace LLM-assigned confidence values in the graduation scorer with structural evidence computed from entity mention counts and relationship counts in the MindMap graph.

**Architecture:** Enrich `GraduationContext` (memory-api) with two new fields (`mentionCount`, `relationshipCount`). Refactor `DefaultGraduationScorer` to compute a structural evidence score from these fields instead of `memory.confidence().value()`. Wire `ExperienceConsolidationPhase` to compute the structural signals from `CaseMemoryStore` and `MindMapStore` and pass them through.

**Tech Stack:** Java 21, Quarkus 3.39.3, SmallRye Config

## Global Constraints

- Provenance label: `engineering choice` — this is a scoring heuristic, not a claim about cognition
- `GraduationContext` is in `memory-api` (cross-module record) — backward-compatible constructors required
- `DefaultGraduationScorer` is `@DefaultBean` — a host scorer bean replaces it
- Formative scoring, gate-exempt memories, and capacity modulation are unchanged

---

## Batch 1: Record Enrichment + Scorer Refactoring

### Task 1: Enrich GraduationContext with structural signal fields

**Files:**
- Modify: `memory-api/src/main/java/io/casehub/neocortex/memory/experience/GraduationContext.java`

**Interfaces:**
- Produces: `GraduationContext(int corroboratingCount, int textSimilarityCount, int mentionCount, int relationshipCount, String tenantId, String agentId)` — canonical constructor. Backward-compatible 4-arg, 3-arg, and 2-arg constructors delegate with mentionCount=0, relationshipCount=0.

- [ ] **Step 1: Add mentionCount and relationshipCount to the record**

Replace the record declaration with the enriched version. The canonical constructor gains two fields between `textSimilarityCount` and `tenantId`. All existing constructors delegate to the new canonical constructor with 0 defaults:

```java
public record GraduationContext(int corroboratingCount, int textSimilarityCount,
                                 int mentionCount, int relationshipCount,
                                 String tenantId, String agentId) {
    public GraduationContext(int corroboratingCount, int textSimilarityCount,
                             String tenantId, String agentId) {
        this(corroboratingCount, textSimilarityCount, 0, 0, tenantId, agentId);
    }

    public GraduationContext(int corroboratingCount, int textSimilarityCount,
                             String tenantId) {
        this(corroboratingCount, textSimilarityCount, 0, 0, tenantId, null);
    }

    public GraduationContext(int corroboratingCount, String tenantId) {
        this(corroboratingCount, 0, 0, 0, tenantId, null);
    }
}
```

- [ ] **Step 2: Verify compilation**

Run: `mvn compile -pl memory-api -q`
Expected: BUILD SUCCESS. All existing callers use the backward-compatible constructors and are unaffected.

- [ ] **Step 3: Run memory-api tests**

Run: `mvn test -pl memory-api -q`
Expected: All tests pass.

- [ ] **Step 4: Commit**

```bash
git add memory-api/src/main/java/io/casehub/neocortex/memory/experience/GraduationContext.java
git commit -m "feat: enrich GraduationContext with mentionCount and relationshipCount

Refs #1434"
```

### Task 2: Refactor DefaultGraduationScorer to use structural evidence

**Files:**
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationConfig.java`
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorer.java`
- Modify: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorerTest.java`
- Modify: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorerCapacityTest.java`

**Interfaces:**
- Consumes: `GraduationContext.mentionCount()`, `GraduationContext.relationshipCount()` from Task 1
- Produces: `DefaultGraduationScorer.computeEvidence(int mentionCount, int relationshipCount)` — computes structural evidence score [0,1] from counts + config. `DefaultGraduationScorer.expected(double evidence, int n, double rc)` — unchanged signature, parameter `c` renamed to `evidence`.

- [ ] **Step 1: Add evidence config to ExperienceConsolidationConfig**

Add four fields for structural evidence weights and saturation thresholds:

```java
@WithDefault("0.5") double evidenceEdgeWeight();
@WithDefault("0.5") double evidenceMentionWeight();
@WithDefault("5")   int evidenceEdgeSaturation();
@WithDefault("10")  int evidenceMentionSaturation();
```

- [ ] **Step 2: Write failing tests for structural evidence scoring**

In `DefaultGraduationScorerTest`, add new tests that verify the scorer uses `mentionCount` and `relationshipCount` from `GraduationContext` instead of `memory.confidence().value()`. Use the 6-arg `GraduationContext` constructor to pass structural signals.

Create a scorer with known config values for testing. Add a package-private constructor:

```java
DefaultGraduationScorer(int minCorroboration, double edgeWeight, double mentionWeight,
                         int edgeSaturation, int mentionSaturation) {
    this(minCorroboration, null, edgeWeight, mentionWeight, edgeSaturation, mentionSaturation);
}
```

New test methods:

```java
private final DefaultGraduationScorer scorer = new DefaultGraduationScorer(3,
        0.5, 0.5, 5, 10);

@Test
void mentionCountRaisesEvidence() {
    // 5 mentions at saturation 10 → mentionScore = 0.5; evidence = 0.5 * 0.5 = 0.25
    var ctx = new GraduationContext(3, 0, 5, 0, "t1", null);
    double score = scorer.score(memory(0.9), ctx);
    assertEquals(DefaultGraduationScorer.expected(0.25, 3, 1.0), score, 1e-12);
}

@Test
void relationshipCountRaisesEvidence() {
    // 3 relationships at saturation 5 → edgeScore = 0.6; evidence = 0.5 * 0.6 = 0.3
    var ctx = new GraduationContext(3, 0, 0, 3, "t1", null);
    double score = scorer.score(memory(0.9), ctx);
    assertEquals(DefaultGraduationScorer.expected(0.3, 3, 1.0), score, 1e-12);
}

@Test
void combinedMentionAndRelationshipEvidence() {
    // 5 mentions + 3 relationships → evidence = 0.5*0.6 + 0.5*0.5 = 0.55
    var ctx = new GraduationContext(3, 0, 5, 3, "t1", null);
    double score = scorer.score(memory(0.9), ctx);
    assertEquals(DefaultGraduationScorer.expected(0.55, 3, 1.0), score, 1e-12);
}

@Test
void zeroStructuralEvidenceWithCorroboration() {
    // Novel entity: mentionCount=0, relationshipCount=0 → evidence=0
    var ctx = new GraduationContext(3, 0, 0, 0, "t1", null);
    double score = scorer.score(memory(0.9), ctx);
    assertEquals(DefaultGraduationScorer.expected(0.0, 3, 1.0), score, 1e-12);
}

@Test
void saturationCapsEvidence() {
    // 20 mentions + 10 relationships → both saturated → evidence = 0.5 + 0.5 = 1.0
    var ctx = new GraduationContext(3, 0, 20, 10, "t1", null);
    double score = scorer.score(memory(0.9), ctx);
    assertEquals(DefaultGraduationScorer.expected(1.0, 3, 1.0), score, 1e-12);
}

@Test
void confidenceValueIgnored() {
    // Same structural context, different confidence values → same score
    var ctx = new GraduationContext(3, 0, 5, 3, "t1", null);
    double scoreHigh = scorer.score(memory(0.9), ctx);
    double scoreLow = scorer.score(memory(0.1), ctx);
    assertEquals(scoreHigh, scoreLow, 1e-12);
}
```

- [ ] **Step 3: Run tests to verify they fail**

Run: `mvn test -pl mindmap-intelligence -Dtest=DefaultGraduationScorerTest -q`
Expected: New tests FAIL (scorer still uses memory.confidence().value()).

- [ ] **Step 4: Refactor DefaultGraduationScorer implementation**

Replace the scorer's use of `memory.confidence().value()` with structural evidence computed from `GraduationContext.mentionCount()` and `GraduationContext.relationshipCount()`.

Full updated class:

```java
@DefaultBean
@ApplicationScoped
public class DefaultGraduationScorer implements GraduationScorer {

    private final int minCorroboration;
    private final Instance<EffectiveCognitiveDefaults> registryInstance;
    private final double edgeWeight;
    private final double mentionWeight;
    private final int edgeSaturation;
    private final int mentionSaturation;

    @Inject
    DefaultGraduationScorer(Instance<ExperienceConsolidationConfig> config,
                             Instance<EffectiveCognitiveDefaults> registryInstance) {
        var c = config.isResolvable() ? config.get() : null;
        this.minCorroboration  = c != null ? c.minCorroboration()        : 2;
        this.edgeWeight        = c != null ? c.evidenceEdgeWeight()      : 0.5;
        this.mentionWeight     = c != null ? c.evidenceMentionWeight()   : 0.5;
        this.edgeSaturation    = c != null ? c.evidenceEdgeSaturation()  : 5;
        this.mentionSaturation = c != null ? c.evidenceMentionSaturation() : 10;
        this.registryInstance  = registryInstance;
    }

    DefaultGraduationScorer(int minCorroboration, Instance<EffectiveCognitiveDefaults> registryInstance,
                             double edgeWeight, double mentionWeight,
                             int edgeSaturation, int mentionSaturation) {
        this.minCorroboration  = minCorroboration;
        this.registryInstance  = registryInstance;
        this.edgeWeight        = edgeWeight;
        this.mentionWeight     = mentionWeight;
        this.edgeSaturation    = edgeSaturation;
        this.mentionSaturation = mentionSaturation;
    }

    DefaultGraduationScorer(int minCorroboration, Instance<EffectiveCognitiveDefaults> registryInstance) {
        this(minCorroboration, registryInstance, 0.5, 0.5, 5, 10);
    }

    DefaultGraduationScorer(int minCorroboration, double edgeWeight, double mentionWeight,
                             int edgeSaturation, int mentionSaturation) {
        this(minCorroboration, null, edgeWeight, mentionWeight, edgeSaturation, mentionSaturation);
    }

    DefaultGraduationScorer(int minCorroboration) {
        this(minCorroboration, null);
    }

    DefaultGraduationScorer() {
        this(3, null);
    }

    static final double DOUBT_RETAINED = 0.75;

    // Provenance: engineering choice — structural evidence replaces LLM self-calibration (F12).
    double computeEvidence(int mentionCount, int relationshipCount) {
        double edgeScore = Math.min(1.0, (double) relationshipCount / edgeSaturation);
        double mentionScore = Math.min(1.0, (double) mentionCount / mentionSaturation);
        return edgeWeight * edgeScore + mentionWeight * mentionScore;
    }

    static double expected(double evidence, int n, double rc) {
        return (1.0 - (1.0 - evidence) * Math.pow(DOUBT_RETAINED, n)) * (0.5 + 0.5 * rc);
    }

    @Override
    public double score(Memory memory, GraduationContext context) {
        if (FormativeScoring.isFormative(memory)) {
            return FormativeScoring.score(memory);
        }

        double evidence = computeEvidence(context.mentionCount(), context.relationshipCount());
        double support;
        if (context.corroboratingCount() == Integer.MAX_VALUE) {
            support = evidence;
        } else {
            int effectiveCorroboration = Math.max(context.corroboratingCount(),
                                                   context.textSimilarityCount());
            if (effectiveCorroboration < minCorroboration) { return 0.0; }
            support = 1.0 - (1.0 - evidence) * Math.pow(DOUBT_RETAINED, effectiveCorroboration);
        }
        double rc = Math.max(0.0, Math.min(1.0,
                resolveRelationalComplexity(context.tenantId(), context.agentId())));
        return Math.max(0.0, Math.min(1.0, support * (0.5 + 0.5 * rc)));
    }

    private double resolveRelationalComplexity(String tenantId, String agentId) {
        if (agentId == null || registryInstance == null || !registryInstance.isResolvable()) {
            return 1.0;
        }
        var cap = registryInstance.get().restingFor(tenantId, agentId).capacityConfig();
        return cap != null ? cap.relationalComplexityOrDefault() : 1.0;
    }
}
```

Remove `NEUTRAL_CONFIDENCE` — no longer needed. Remove the import of `Memory.confidence()` usage.

- [ ] **Step 5: Update existing tests in DefaultGraduationScorerTest**

The existing tests that use `memory.confidence().value()` need updating. The key change: confidence values in `memory(double confidence)` no longer affect the score. Update tests to pass structural signals via the 6-arg GraduationContext and verify against `expected(computedEvidence, n, rc)`.

Update the helper scorer to use the new constructor:
```java
private final DefaultGraduationScorer scorer = new DefaultGraduationScorer(3,
        0.5, 0.5, 5, 10);
```

Update `belowCorroborationThreshold_returnsZero`:
```java
@Test
void belowCorroborationThreshold_returnsZero() {
    assertEquals(0.0, scorer.score(memory(0.9),
        new GraduationContext(2, 0, 5, 3, "t1", null)));
}
```

Update `atCorroborationThreshold_combinesEvidenceWithCorroboration`:
```java
@Test
void atCorroborationThreshold_combinesEvidenceWithCorroboration() {
    double evidence = scorer.computeEvidence(5, 3);
    assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.9),
        new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
}
```

Update `aboveCorroborationThreshold_moreCorroborationRaisesTheScore`:
```java
@Test
void aboveCorroborationThreshold_moreCorroborationRaisesTheScore() {
    double evidence = scorer.computeEvidence(5, 3);
    assertEquals(DefaultGraduationScorer.expected(evidence, 5, 1.0), scorer.score(memory(0.8),
        new GraduationContext(5, 0, 5, 3, "t1", null)), 1e-12);
    assertTrue(scorer.score(memory(0.8), new GraduationContext(5, 0, 5, 3, "t1", null))
               > scorer.score(memory(0.8), new GraduationContext(3, 0, 5, 3, "t1", null)));
}
```

Update `nullConfidence_returnsSameAsWithConfidence` (rename — confidence is now irrelevant):
```java
@Test
void nullConfidence_scoresFromStructuralEvidence() {
    var mem = new Memory("m1", Subject.of("person", "alice"),
        new MemoryDomain("experience"), "t1", null,
        "text", Map.of(), Instant.now(),
        null, null, null, null, null, Set.of());
    double evidence = scorer.computeEvidence(5, 3);
    assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0),
        scorer.score(mem, new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
}
```

Update `zeroCorroboration_returnsZero`:
```java
@Test
void zeroCorroboration_returnsZero() {
    assertEquals(0.0, scorer.score(memory(0.9),
        new GraduationContext(0, 0, 5, 3, "t1", null)));
}
```

Update text similarity tests to use 6-arg constructor with structural signals:
```java
@Test
void textSimilarityAboveThreshold_countsAsCorroboration() {
    double evidence = scorer.computeEvidence(5, 3);
    assertEquals(DefaultGraduationScorer.expected(evidence, 4, 1.0), scorer.score(memory(0.9),
                                   new GraduationContext(1, 4, 5, 3, "t1", null)), 1e-12);
}

@Test
void textSimilarityBelowThreshold_returnsZero() {
    assertEquals(0.0, scorer.score(memory(0.9),
                                   new GraduationContext(1, 2, 5, 3, "t1", null)));
}

@Test
void bothBelowThreshold_returnsZero() {
    assertEquals(0.0, scorer.score(memory(0.9),
                                   new GraduationContext(2, 2, 5, 3, "t1", null)));
}

@Test
void eitherAboveThreshold_passes() {
    double evidence = scorer.computeEvidence(5, 3);
    assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.7),
                                   new GraduationContext(3, 0, 5, 3, "t1", null)), 1e-12);
    assertEquals(DefaultGraduationScorer.expected(evidence, 3, 1.0), scorer.score(memory(0.7),
                                   new GraduationContext(0, 3, 5, 3, "t1", null)), 1e-12);
}
```

Formative tests are unchanged — they bypass the formula entirely.

- [ ] **Step 6: Update DefaultGraduationScorerCapacityTest**

Update `scorerWithCapacity` to use the new constructor:
```java
private DefaultGraduationScorer scorerWithCapacity(double relationalComplexity) {
    var capacity = new CognitiveCapacityConfig(relationalComplexity, null, null);
    var defaults = CognitiveDefaults.empty(AGENT).withCapacityConfig(capacity);
    var registry = EffectiveCognitiveDefaults.forTesting(defaults);
    return new DefaultGraduationScorer(3, stubInstance(registry));
}
```

This still works because the 2-arg constructor `(int, Instance)` delegates to defaults (edgeWeight=0.5, mentionWeight=0.5, etc).

Update all test methods that create `GraduationContext` to use the 6-arg constructor with mentionCount=5, relationshipCount=3 (providing non-zero structural evidence):

```java
@Test
void capacityModulatesGraduationScore() {
    var scorer  = scorerWithCapacity(0.55);
    var context = new GraduationContext(5, 0, 5, 3, TENANT, AGENT);

    double score = scorer.score(memoryWithConfidence(0.8, AGENT), context);
    double evidence = new DefaultGraduationScorer(3).computeEvidence(5, 3);
    assertThat(score).isCloseTo(DefaultGraduationScorer.expected(evidence, 5, 0.55), offset(1e-9));
    assertThat(score).isLessThan(scorerWithCapacity(1.0).score(memoryWithConfidence(0.8, AGENT), context));
}
```

Apply similar updates to all other tests in this class. The calibration tests at the bottom need re-verification: an ordinary observation at the default gate with lowest capacity must still graduate. With evidence from mentionCount=5, relationshipCount=3 (evidence=0.55), gate=3: `expected(0.55, 3, 0.55) = (1 - 0.45 * 0.75^3) * 0.775 ≈ 0.63`. That exceeds threshold 0.5. Verify this in the test.

For `gateExemptMemoriesGetNoCorroborationBonus`:
```java
@Test
void gateExemptMemoriesGetNoCorroborationBonus() {
    var scorer = new DefaultGraduationScorer(3, null);
    double evidence = scorer.computeEvidence(5, 3);
    assertThat(scorer.score(memoryWithConfidence(0.3, AGENT),
            new GraduationContext(Integer.MAX_VALUE, 0, 5, 3, TENANT, AGENT)))
            .isCloseTo(evidence, offset(1e-9));
}
```

For `ordinaryCorroboratedObservationGraduatesAtTheLowestDerivedCapacity` and `ordinaryObservationAtTheDefaultGateOfTwoGraduatesAtTheLowestDerivedCapacity`: these tests must work with realistic structural evidence. Use mentionCount=5, relationshipCount=0 (a referenced but not-yet-connected entity) for the "ordinary observation" scenario.

- [ ] **Step 7: Run all scorer tests**

Run: `mvn test -pl mindmap-intelligence -Dtest="DefaultGraduationScorerTest,DefaultGraduationScorerCapacityTest" -q`
Expected: All tests PASS.

- [ ] **Step 8: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationConfig.java
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorer.java
git add mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorerTest.java
git add mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorerCapacityTest.java
git commit -m "feat: replace LLM confidence with structural evidence in graduation scorer

Refs #1434"
```

## Batch 2: Phase Wiring

### Task 3: Wire ExperienceConsolidationPhase to supply structural signals

**Files:**
- Modify: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationPhase.java`
- Modify: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/CapacityLearningRateIntegrationTest.java` (update GraduationContext constructors)

**Interfaces:**
- Consumes: `GraduationContext(int, int, int, int, String, String)` from Task 1, `CaseMemoryStore.scan()` for mention cache, `MindMapStore.neighbors()` for relationship count, `MindMapStore.resolveNode()` for entity lookup.

- [ ] **Step 1: Add mention cache to ExperienceConsolidationPhase**

Add a `buildMentionCache(String tenantId)` method, following the same pattern as `ConfidenceCalibrationPhase.buildMentionCache()`. Add it as a private method:

```java
private Map<String, Integer> buildMentionCache(String tenantId) {
    Map<String, Integer> cache = new HashMap<>();
    String cursor = null;
    while (true) {
        var request = new MemoryScanRequest(tenantId, "experience",
                null, null, 500, cursor);
        List<Memory> page = memoryStore.scan(request);
        if (page.isEmpty()) break;
        for (Memory mem : page) {
            for (String key : new String[]{"related-entities", "related_entities", "mentioned-entities"}) {
                String value = mem.attributes().getOrDefault(key, "");
                if (value.isBlank()) continue;
                for (String part : value.split(",")) {
                    String name = part.strip().toLowerCase(java.util.Locale.ROOT);
                    if (!name.isEmpty()) {
                        cache.merge(name, 1, Integer::sum);
                    }
                }
            }
        }
        cursor = page.getLast().memoryId();
    }
    return cache;
}
```

- [ ] **Step 2: Add relationship count lookup helper**

Add a private method to look up the entity's existing edge count in the graph:

```java
private int entityRelationshipCount(String entityName, String tenantId) {
    if (entityName == null || entityName.isBlank()) return 0;
    MindMapNode resolved = mindMapStore.resolveNode(entityName, null, tenantId);
    if (resolved == null) return 0;
    return mindMapStore.neighbors(resolved.id(), tenantId).size();
}
```

- [ ] **Step 3: Wire mention cache into runWithOutcome**

In `runWithOutcome()`, build the mention cache once at the top (before the graduation loop), and pass both counts to the GraduationContext constructor in the graduation loop.

At the top of `runWithOutcome`, after variable declarations but before processing:
```java
Map<String, Integer> mentionCache = buildMentionCache(tenantId);
```

Update the GraduationContext construction at the existing location (around line 325-328). Extract the entity name from `Identity.anchor` and look up both counts:

```java
String entityName = identity != null ? identity.anchor() : null;
int mentions = entityName != null
        ? mentionCache.getOrDefault(entityName.toLowerCase(java.util.Locale.ROOT), 0) : 0;
int relationships = entityName != null
        ? entityRelationshipCount(entityName, tenantId) : 0;
GraduationContext context = key != null
        ? new GraduationContext(cluster.size() - 1,
                                textSimilarity != null ? cluster.size() - 1 : 0,
                                mentions, relationships,
                                tenantId, memoryAgentId)
        : new GraduationContext(Integer.MAX_VALUE, 0, mentions, relationships,
                                tenantId, memoryAgentId);
```

- [ ] **Step 4: Update safeScore helper**

The `safeScore` method at line 711-718 also creates a GraduationContext. Update it to accept and pass structural signals. Since `safeScore` is called from `strengthen()` which already has the entity node, pass the relationship count directly:

```java
private double safeScore(Memory memory, int n, String tenantId,
                          int mentionCount, int relationshipCount) {
    try {
        String agentId = memory.subject() != null ? memory.subject().id() : null;
        return scorer.score(memory, new GraduationContext(n - 1,
                textSimilarity != null ? n - 1 : 0,
                mentionCount, relationshipCount, tenantId, agentId));
    } catch (RuntimeException e) {
        return 0.0;
    }
}
```

Update the call site in `strengthen()` to pass the node's neighbor count and mention count from the cache. The `strengthen` method has the existing node, so relationship count comes from `mindMapStore.neighbors(node.id(), tenantId).size()`. Mention count comes from the cache — `strengthen` needs access to it. Add the mention cache as a parameter to `strengthen`, or store it as a field during the pass.

The simplest approach: store the mention cache as a field set at the start of `runWithOutcome` and cleared at the end:

```java
private Map<String, Integer> mentionCache = Map.of();
```

Set it at the start of `runWithOutcome`:
```java
this.mentionCache = buildMentionCache(tenantId);
```

Clear at the end:
```java
this.mentionCache = Map.of();
```

Then `strengthen` and `safeScore` can read from the field.

- [ ] **Step 5: Update CapacityLearningRateIntegrationTest**

This test at line 44 and 67 creates `new GraduationContext(5, 0, TENANT, AGENT)`. These use the backward-compatible 4-arg constructor which defaults mentionCount=0, relationshipCount=0. That gives evidence=0, which changes the test expectations. Update to pass structural signals:

```java
var context = new GraduationContext(5, 0, 5, 3, TENANT, AGENT);
```

Update expected values to match the new formula.

- [ ] **Step 6: Run the full mindmap-intelligence test suite**

Run: `mvn test -pl mindmap-intelligence -q`
Expected: All tests PASS.

- [ ] **Step 7: Run PipelineFlowTest**

Run: `mvn test -pl cognition -Dtest=PipelineFlowTest -q`
Expected: PASS. This validates no wiring was broken by the changes.

- [ ] **Step 8: Run full build**

Run: `mvn clean install -q`
Expected: BUILD SUCCESS across all modules.

- [ ] **Step 9: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationPhase.java
git add mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/CapacityLearningRateIntegrationTest.java
git commit -m "feat: wire structural signals through ExperienceConsolidationPhase

Build mention cache from memory corpus and relationship count from MindMap
graph. Both signals flow through GraduationContext to the scorer, replacing
LLM-assigned confidence as the evidence base.

Refs #1434"
```

## References

- `docs/specs/issue-1445-confidence-scorer-refac/2026-12-26-confidence-scorer-structural-signals-design.md` — design spec
- `memory-api/src/main/java/io/casehub/neocortex/memory/experience/GraduationContext.java` — context record
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultGraduationScorer.java` — scorer implementation
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationPhase.java:325-328` — GraduationContext construction
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ConfidenceCalibrationPhase.java:124-145` — mention cache precedent
- `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/ExperienceConsolidationConfig.java` — config interface
- GitHub #1434 — focal issue
- GitHub #1432 — parent epic
