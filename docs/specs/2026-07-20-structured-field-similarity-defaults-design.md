# Structured Field Similarity Defaults

**Issue:** casehubio/neocortex#169
**Date:** 2026-07-20
**Status:** approved

## Problem

`CbrSimilarityScorer.localSimilarity()` returns `0.0` for the four structured
field types — `CategoricalList`, `NumericList`, `NestedObject`, `ObjectList` —
when no `LocalSimilarityFunction` override is provided. This means fields that
are declared in the schema and have values in both query and case contribute
"maximally dissimilar" to the score, which is incorrect. The `return 0.0` was
a gap left by #128, not a design choice.

## Design Principle

The existing three-level precedence chain applies:

1. Caller override (`LocalSimilarityFunction`) — trumps everything
2. Schema-attached `SimilaritySpec` — configures algorithm shape
3. **Type default** — built into `CbrSimilarityScorer`

Flat field types already have type defaults: Categorical → exact match,
Numeric → linear decay, Text → exact match. Structured fields should follow
the same pattern: if a field is in the schema and has values, it participates
in scoring with a sensible default.

## Algorithms

### CategoricalList — Jaccard similarity

```
sim(q, c) = |intersection(q, c)| / |union(q, c)|
```

Values are `StringListVal`. Treated as sets (duplicate-insensitive).

### NumericList — Average nearest-neighbor (linear decay)

```
For each element q_i in query list:
    find case element c_j minimizing |q_i - c_j|
    sim_i = max(0, 1 - |q_i - c_j| / range)
result = average(sim_i)
```

Uses the field's `min`/`max` for normalization — same decay function as the
Numeric type default. Query-centric: measures how well the case covers the
query's values.

### NestedObject — Recursive scoring with uniform weights

```
Extract inner values from StructVal for both query and case.
Build sub-schema from innerFields.
CbrSimilarityScorer.score(queryInner, caseInner, uniformWeights, subSchema)
```

The full precedence chain applies to inner fields — their own SimilaritySpecs
and type defaults participate.

### ObjectList — Greedy best-match with reuse

```
For each query object in StructListVal:
    For each case object:
        recursiveScore(queryObj, caseObj, uniformWeights, innerFieldsAsSchema)
    Take max score across case objects
result = average(maxScores)
```

Best-match with reuse — a single case object can match multiple query objects.
The question is "how well does this case cover my query?" not "can they be
paired 1:1?"

## Edge Cases

| Condition | Result | Rationale |
|-----------|--------|-----------|
| Both lists empty | 1.0 | Identical (no values to differ on) |
| Query empty, case non-empty | 1.0 | Vacuously satisfied |
| Query non-empty, case empty | 0.0 | Case satisfies nothing |
| Identical values | 1.0 | All algorithms produce 1.0 |

## Scope

### In scope

- Four private methods in `CbrSimilarityScorer`
- Four switch branches updated (`return 0.0` → algorithm call)
- Unit tests for all four defaults, edge cases, and precedence chain

### Not in scope

- New `SimilaritySpec` variants for structured fields — deferred until need
- Changes to `FeatureField` records
- Changes to store implementations (algorithms are in the scorer)
- `LocalSimilarityFunction` documentation patterns (separate commit)

## Files Changed

- `memory-api/src/main/java/.../CbrSimilarityScorer.java`
- `memory-api/src/test/java/.../CbrSimilarityScorerTest.java`
