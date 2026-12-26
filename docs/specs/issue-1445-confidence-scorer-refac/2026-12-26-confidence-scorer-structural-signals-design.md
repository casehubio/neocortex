# F12: Confidence Scorer Refactoring — Structural Signals Over LLM Self-Calibration

**Issue:** #1434 (parent: #1432)
**Date:** 2026-12-26
**Provenance:** engineering choice

## Problem

`DefaultGraduationScorer` uses `memory.confidence().value()` as the base evidence in its noisy-OR formula. This value comes from the LLM's STATED/INFERRED/SPECULATED taxonomy — an LLM self-calibrating its own certainty. Audit finding F12 established that this is unreliable: LLMs cannot accurately assess their own certainty, so a "STATED" entity might be hallucinated while a "SPECULATED" one might be correct.

The scorer already uses two structural signals (corroboration count and text similarity count). The confidence value `c` is the only remaining LLM-dependent input.

## Design

### Formula Change

**Current formula:**
```
c = memory.confidence().value()   // LLM-assigned, unreliable
support = 1 - (1 - c) * 0.75^n
score = support * (0.5 + 0.5 * rc)
```

**New formula:**
```
evidence = w_e * min(1, relationshipCount / edgeSaturation)
         + w_m * min(1, mentionCount / mentionSaturation)
support = 1 - (1 - evidence) * 0.75^n
score = support * (0.5 + 0.5 * rc)
```

Where:
- `relationshipCount` — number of edges this entity already has in the MindMap graph. 0 for first-time graduation (the neutral, correct case for a novel entity).
- `mentionCount` — number of memories across the entire corpus that reference this entity (via `related_entities` attribute). Measures how widely the entity appears across the agent's experience.
- `w_e`, `w_m` — weights for edge and mention signals. Default: 0.5, 0.5. Configurable.
- `edgeSaturation`, `mentionSaturation` — count at which the signal saturates to 1.0. Default: 5, 10 (aligned with ConfidenceCalibrationPhase). Configurable.
- `n` — corroboration count (unchanged).
- `rc` — relational complexity (unchanged).

### Behavior at Boundaries

| Scenario | evidence | support (n=3) | Behavior |
|----------|----------|---------------|----------|
| Novel entity, first mention (rel=0, mention=1) | 0.05 | 0.60 | Low — needs more corroboration or mentions |
| Entity mentioned in 5 memories (rel=0, mention=5) | 0.25 | 0.72 | Moderate — breadth compensates for no graph presence |
| Established entity (rel=3, mention=5) | 0.55 | 0.81 | Strong — both graph connectivity and mention breadth |
| Well-connected entity (rel=5, mention=10) | 1.0 | 1.0 | Maximum evidence |
| Gate-exempt (Integer.MAX_VALUE) | — | evidence directly | No corroboration applied (unchanged) |

### What Stays the Same

- **Corroboration gate:** `n < minCorroboration → 0`. Still the primary filter.
- **Capacity modulation:** `0.5 + 0.5 * rc`. Cattell's investment theory unchanged.
- **Formative memory bypass:** `FormativeScoring.isFormative()` → exempt.
- **Gate-exempt memories:** `Integer.MAX_VALUE` corroboration → no gate, evidence used directly.
- **Noisy-OR structure:** Each corroboration removes 25% of remaining doubt. `DOUBT_RETAINED = 0.75` unchanged.

### GraduationContext Record Change

```java
// memory-api: GraduationContext.java
public record GraduationContext(
    int corroboratingCount,
    int textSimilarityCount,
    int mentionCount,        // NEW: entity mentions across memory corpus
    int relationshipCount,   // NEW: edges to other nodes in the graph
    String tenantId,
    String agentId
) {
    // Backward-compatible constructors for existing callers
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
// Note: backward-compatible constructors default mentionCount=0, relationshipCount=0.
// This gives evidence=0, which is correct for test harnesses and callers that
// don't have structural data — the corroboration gate is the primary filter.
```

### ExperienceConsolidationPhase Changes

The phase already has access to `MindMapStore` and `CaseMemoryStore`. Two additions:

1. **Mention count cache:** Build a `Map<String, Integer>` of entity name → mention count across all experience memories at the start of the phase. Scans `subject`, `goal`, `target`, `result`, `capability`, `related-entities`, `related_entities`, and `mentioned-entities` attributes — these are the fields that `Identity.anchorOf()` resolves from, plus entity lists. For compound anchors (`capability:subject`), `lookupMentions` falls back to checking both halves.

2. **Relationship count:** For each memory being graduated, look up the entity's existing edges via `store.neighbors(nodeId, tenantId).size()`. For novel entities with no existing node, this is 0.

Both values are passed to the new `GraduationContext` constructor.

### Configuration

Add to `ExperienceConsolidationConfig`:
```java
@WithDefault("0.5") double evidenceEdgeWeight();
@WithDefault("0.5") double evidenceMentionWeight();
@WithDefault("5")   int evidenceEdgeSaturation();
@WithDefault("10")  int evidenceMentionSaturation();
```

`DefaultGraduationScorer` reads these from config. The ConfidenceCalibrationPhase already has similar config — the defaults here are aligned but independent, since graduation and calibration serve different purposes.

### Test Changes

**DefaultGraduationScorerTest:** Update all existing tests. Memory confidence values in test setups become irrelevant to the score. Add tests for:
- Mention count effects on evidence
- Relationship count effects on evidence
- Combined mention + relationship evidence
- Zero structural evidence (novel entity) behavior
- Saturation behavior at high counts

**DefaultGraduationScorerCapacityTest:** Update `expected()` calls to use structural evidence instead of confidence values. Calibration tests (ordinary observation graduates at lowest capacity) need re-verification with the new formula defaults.

**ExperienceConsolidationPhase tests:** Verify mention cache is built and relationship counts are passed through.

## Out of Scope

- Removing the `Confidence` type or `ConfidenceOrigin` enum — these are used elsewhere (MindMap nodes, ConfidenceCalibrationPhase).
- Changing `ConfidenceCalibrationPhase` — it operates on graduated nodes, not memories.
- Changing the `GraduationScorer` interface — it still takes `(Memory, GraduationContext)`.

## References

- `mindmap-intelligence/.../DefaultGraduationScorer.java` — current scorer implementation
- `memory-api/.../GraduationContext.java` — context record to enrich
- `mindmap-intelligence/.../ConfidenceCalibrationPhase.java:147-162` — structural evidence formula precedent
- `mindmap-intelligence/.../ExperienceConsolidationPhase.java:325-328` — where GraduationContext is built
- `docs/specs/issue-1414-pipeline-design-audit/2026-12-21-pipeline-design-audit.md:159-160` — F12 finding
- Issue #1434 — this issue
- Issue #1432 — parent epic (pipeline audit follow-up)
