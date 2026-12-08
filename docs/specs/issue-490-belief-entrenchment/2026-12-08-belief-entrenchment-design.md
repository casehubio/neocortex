# Belief Entrenchment — Repeated Revision Cycles Increase Resistance

**Issue:** casehubio/neocortex#490
**Date:** 2026-12-08
**Branch:** issue-490-belief-entrenchment

## Problem

`BeliefRevisionPhase` applies symmetric decay: each contradiction reduces belief confidence by `beliefDecayPerContradiction * contradictionStrength`, regardless of how many times the belief has been revised. A belief revised 5 times is just as easy to revise a 6th time as the first. Reinforcement is similarly flat at +0.05 per supporting evidence.

In human cognition, repeated revision cycles entrench patterns. Each time a lesson is re-learned, the cognitive system resists future revision more strongly, and confirming evidence for the established pattern has greater impact.

## Design

### Revision Count Tracking

Each belief node (`Belieflike` trait) and schema node (`cognitive-schema` subgraph) tracks its revision history via node properties:

| Property | Type | Description |
|----------|------|-------------|
| `revision-count` | String (integer) | Number of times beliefs about this subject have been revised. Inherited across supersession chains. |

**Inheritance rule:** When `BeliefRevisionPhase` creates a revised belief node (superseding the old one), the new node's `revision-count` is set to the old node's `revision-count` + 1. If the old node has no `revision-count` property, it defaults to 0 (the first revision sets the new node to 1).

This is the only new state. No new tables, no new SPIs, no new stores. The supersession chain already provides the full revision history; the count is a denormalized summary for formula efficiency.

### Resistance Formula

The decay formula in `BeliefRevisionPhase.processAgent()` (line 238) changes from:

```java
double effectiveDecay = config.beliefDecayPerContradiction() * c.contradictionStrength;
```

to:

```java
int revisionCount = readRevisionCount(beliefNode);
double effectiveDecay = config.beliefDecayPerContradiction() * c.contradictionStrength
        / (1.0 + revisionCount * resistanceFactor);
```

Where `resistanceFactor` is resolved per-agent from `CognitiveDefaults` via `CognitiveDefaultsRegistry` (see Personality Derivation below). `BeliefRevisionPhase` gains an `Instance<CognitiveDefaultsRegistry>` injection — graceful degradation when unresolvable. When no `CognitiveDefaults` are available for the agent (or no registry on classpath), `resistanceFactor` falls back to `config.defaultResistanceFactor()` (default 0.3).

**Effect:** At `revisionCount=0`, decay is unchanged. At `revisionCount=5` with `resistanceFactor=0.3`, decay is reduced to `1 / 2.5 = 40%` of base. The formula never reaches zero — strong enough evidence can always revise a belief.

### Reinforcement Scaling

The reinforcement formula in `BeliefRevisionPhase.processAgent()` (line 269) changes from:

```java
double reinforced = Math.min(currentConfidence + config.beliefReinforcementStep(), 1.0);
```

to:

```java
int revisionCount = readRevisionCount(beliefNode);
double scaledStep = config.beliefReinforcementStep()
        * (1.0 + revisionCount * config.reinforcementScale());
double reinforced = Math.min(currentConfidence + scaledStep, 1.0);
```

**Effect:** At `revisionCount=0`, reinforcement is unchanged (+0.05). At `revisionCount=5` with `reinforcementScale=0.1`, reinforcement is `0.05 * 1.5 = 0.075`. Pattern-confirmed beliefs harden faster through ordinary evidence.

### Schema Entrenchment

The same mechanism applies to `processAgentSchemas()` (line 298 onwards). When a schema's contradiction count reaches the `schemaMinContradictions` threshold, the decay applied to the schema's confidence uses the same resistance formula. Schema nodes track `revision-count` identically to belief nodes.

The existing `schemaMinContradictions` threshold (default 3) remains as an independent gate — entrenchment reduces how much each contradiction moves the needle, while the threshold controls how many contradictions are needed before any action is taken. Both apply.

### Personality-Mediated Resistance Factor

A new derivation method in `CognitiveDerivationEngine`:

```java
static double deriveBeliefResistanceFactor(
        List<PersonalityFacet> facets, Ctx ctx) {
    double value = 0.3; // neutral baseline — design choice
    value = term(facets, RIGID_PERFECTIONISM, +0.4, "beliefResistanceFactor", value, ctx);
    value = term(facets, PERSEVERATION,       +0.3, "beliefResistanceFactor", value, ctx);
    value = term(facets, SUSPICIOUSNESS,      +0.2, "beliefResistanceFactor", value, ctx);
    return Math.max(0.1, Math.min(0.6, value));
}
```

| Facet | Coefficient | Rationale |
|-------|-------------|-----------|
| Rigid Perfectionism | +0.4 | General cognitive inflexibility; strongest driver of perseverative belief maintenance |
| Perseveration | +0.3 | Inability to shift from established patterns; directly relates to resistance to belief change |
| Suspiciousness | +0.2 | Resistance to externally-sourced contradiction; distrusts evidence that challenges existing views |

**Range:** [0.1, 0.6]. A maximally rigid character (all three facets at 1.0) gets ~0.6 — at 5 revisions, decay is 25% of base. A maximally flexible character (all at 0.0) gets ~0.1 — at 5 revisions, decay is still 67% of base. The baseline (0.3), coefficients, and clamp range are design choices.

The derived value is stored as a new field `beliefResistanceFactor` on `CognitiveDefaults`.

### Config Changes

`BeliefRevisionConfig` gains two fields:

| Field | Default | Description |
|-------|---------|-------------|
| `defaultResistanceFactor` | `0.3` | Fallback when no per-agent `CognitiveDefaults` are available |
| `reinforcementScale` | `0.1` | Multiplier for revision-count-scaled reinforcement step |

The existing 4-arg and 6-arg constructors are preserved. A new canonical constructor includes all 8 fields.

### Data Flow

```
ConsolidationScheduler
  → BeliefRevisionPhase.run(tenantId, subgraphPriority)
    → processAgent(agentId, tenantId)
      → detectContradictions(beliefs, evidence)  [LLM — unchanged]
      → for each contradiction:
          readRevisionCount(beliefNode)           [NEW: read property]
          resolve resistanceFactor                [NEW: from CognitiveDefaults or config fallback]
          effectiveDecay = base * strength / (1 + count * factor)  [CHANGED]
          if newConfidence < threshold:
            create revised node with count + 1    [NEW: inherit + increment]
            supersede old node                    [unchanged]
          else:
            update confidence                     [unchanged]
      → for each non-contradicted belief:
          readRevisionCount(beliefNode)           [NEW]
          scaledStep = step * (1 + count * scale) [CHANGED]
          update confidence                       [unchanged]
    → processAgentSchemas(agentId, tenantId)      [same changes]
```

### What Does NOT Change

- LLM contradiction detection prompt and parsing — untouched
- Supersession mechanics (`mindMapStore.supersede()`) — untouched
- Evidence cursor tracking — untouched
- DispositionSignalWriter and schema disposition signals — untouched
- Dissonance detection (separate phase, `@Priority(17)`) — untouched
- Confidence decay on read (`UseDependentConfidenceDecay`) — orthogonal, continues to operate independently

## Files Changed

| File | Change |
|------|--------|
| `cognition-api/.../BeliefRevisionConfig.java` | Add `defaultResistanceFactor` and `reinforcementScale` fields |
| `cognition/.../BeliefRevisionPhase.java` | Modified decay and reinforcement formulas; revision count read/write |
| `cognitive-index/.../CognitiveDerivationEngine.java` | New `deriveBeliefResistanceFactor()` method |
| `cognitive-index/.../CognitiveDefaults.java` | New `beliefResistanceFactor` field (nullable Double, null = use config default) |
| `cognition/.../CognitionDefaultBeans.java` | Wire new config fields with defaults |

## Testing

- **Unit tests in BeliefRevisionPhase:** Verify decay reduces with increasing revision count. Verify reinforcement scales with revision count. Verify revision count inherits across supersession.
- **Unit test for deriveBeliefResistanceFactor:** Neutral profile → 0.3. Max rigid → ~0.6. Max flexible → ~0.1. Clamp enforced.
- **CognitiveDefaults round-trip:** Verify the new field serializes/deserializes from YAML profiles.
- **Longitudinal test:** Extend cognition-longitudinal with a scenario: repeated trust→betrayal cycles should show increasing resistance to trust restoration and faster reinforcement of distrust.

## References

- `cognition/src/main/java/io/casehub/neocortex/cognition/belief/BeliefRevisionPhase.java` — current symmetric decay (line 238), flat reinforcement (line 269)
- `cognition-api/src/main/java/io/casehub/neocortex/cognition/belief/BeliefRevisionConfig.java` — current config record
- `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/CognitiveDerivationEngine.java` — PID-5 derivation pattern (lines 947-1028)
- `mindmap-api/src/main/java/io/casehub/neocortex/mindmap/NodeActivity.java` — node property conventions
- Issue casehubio/neocortex#489 — belief revision caching (cursor-based evidence filtering)
- Issue casehubio/neocortex#490 — this issue
