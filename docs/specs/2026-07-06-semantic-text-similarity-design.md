# Semantic Text Field Similarity in CbrSimilarityScorer

**Issue:** casehubio/neocortex#106
**Date:** 2026-07-06
**Status:** Approved

## Problem

`CbrSimilarityScorer.localSimilarity()` hardcodes similarity functions per `FeatureField` type. `FeatureField.Text` fields use exact match (1.0/0.0), which is inadequate for longer text values where semantic similarity matters.

The root cause is deeper: similarity functions aren't pluggable. #106 (text embeddings), #107 (categorical similarity tables), and #108 (per-field configuration) are all symptoms. This design solves #106 and establishes the override mechanism that #107 and #108 will use.

## Design

### Approach: Per-field override map on `score()`

Add a `Map<String, LocalSimilarityFunction>` parameter to `CbrSimilarityScorer.score()`. The scorer checks overrides by field name first, falls back to the existing type-based default. Store implementations build the map at query time based on available capabilities (e.g., `EmbeddingModel` presence).

Rejected alternatives:
- **Type-level strategy on `CbrFeatureSchema`** — turns the schema from a data declaration into a behavior carrier. Doesn't support per-field overrides without additional complexity.
- **CDI-managed scorer** — pulls CDI into `memory-api`, violating Tier 1 purity.

### 1. `LocalSimilarityFunction` — functional interface in `memory-api`

```java
@FunctionalInterface
public interface LocalSimilarityFunction {
    double compute(Object queryValue, Object caseValue);

    LocalSimilarityFunction EXACT_MATCH = (q, c) -> q.equals(c) ? 1.0 : 0.0;
}
```

Contract: returns similarity in [0, 1]. Pure Java, Tier 1 clean. Serves as the extension point for all three issues (#106, #107, #108).

### 2. `FeatureField.Text` — opt-out via `semantic` flag

```java
record Text(String name, boolean semantic) implements FeatureField {
    public Text { Objects.requireNonNull(name, "name"); }
    public Text(String name) { this(name, true); }
    public Text exactMatch() { return new Text(name, false); }
}
```

- `FeatureField.text("description")` — `semantic=true`, auto-upgrades to embedding similarity when `EmbeddingModel` is available.
- `FeatureField.text("label").exactMatch()` — `semantic=false`, keeps exact match regardless.
- Existing callers via `FeatureField.text("name")` get `semantic=true` automatically.

Factory method unchanged: `static FeatureField text(String name) { return new Text(name); }`

### 3. `CbrSimilarityScorer` — new 5-arg `score()` overload

```java
public static double score(Map<String, Object> queryFeatures,
                           Map<String, Object> caseFeatures,
                           Map<String, Double> weights,
                           CbrFeatureSchema schema,
                           Map<String, LocalSimilarityFunction> overrides)
```

Existing 4-arg signature becomes a convenience method delegating with `Map.of()`.

The `localSimilarity` dispatch:

```java
private static double localSimilarity(FeatureField field, Object queryVal, Object caseVal,
                                       Map<String, LocalSimilarityFunction> overrides) {
    LocalSimilarityFunction override = overrides.get(field.name());
    if (override != null) return override.compute(queryVal, caseVal);

    if (field instanceof FeatureField.Numeric n) {
        return numericSimilarity(n, queryVal, caseVal);
    }
    return queryVal.equals(caseVal) ? 1.0 : 0.0;
}
```

### 4. `EmbeddingTextSimilarity` — implementation in `memory-qdrant`

```java
public class EmbeddingTextSimilarity implements LocalSimilarityFunction {
    private final EmbeddingModel model;
    private final Map<String, Embedding> cache = new HashMap<>();

    public EmbeddingTextSimilarity(EmbeddingModel model) {
        this.model = Objects.requireNonNull(model);
    }

    @Override
    public double compute(Object queryValue, Object caseValue) {
        Embedding queryEmb = embed((String) queryValue);
        Embedding caseEmb = embed((String) caseValue);
        return Math.max(0.0, CosineSimilarity.between(queryEmb, caseEmb));
    }

    private Embedding embed(String text) {
        return cache.computeIfAbsent(text, t -> model.embed(TextSegment.from(t)).content());
    }
}
```

- Caches embeddings by text string — query text embedded once, reused across all N case comparisons.
- Single instance shared across all semantic Text fields in one query.
- Clamps negative cosine to 0.0 — consistent with the scorer's [0, 1] range.
- Not CDI-managed — created per query by the store, discarded after.

### 5. Store wiring

**QdrantCbrCaseMemoryStore** — builds overrides when EmbeddingModel is present:

```java
private Map<String, LocalSimilarityFunction> buildTextOverrides(CbrFeatureSchema schema) {
    if (embeddingModel == null) return Map.of();
    EmbeddingTextSimilarity textSim = new EmbeddingTextSimilarity(embeddingModel);
    Map<String, LocalSimilarityFunction> overrides = new HashMap<>();
    for (FeatureField field : schema.fields()) {
        if (field instanceof FeatureField.Text t && t.semantic()) {
            overrides.put(field.name(), textSim);
        }
    }
    return overrides.isEmpty() ? Map.of() : Collections.unmodifiableMap(overrides);
}
```

Called in `retrieveSimilar()` before the scoring loop.

**InMemoryCbrCaseMemoryStore** — no changes. Continues using the 4-arg `score()`.

## Testing

1. **`CbrSimilarityScorerTest`** (memory-api) — override mechanism with lambdas:
   - Override replaces default text behavior
   - Override for one field, default for others
   - Empty overrides preserves existing behavior

2. **`EmbeddingTextSimilarityTest`** (memory-qdrant) — unit test with deterministic stub `EmbeddingModel`:
   - Identical texts → similarity 1.0
   - Different texts → similarity < 1.0
   - Query embedding cached across calls
   - Negative cosine clamped to 0.0

3. **`CbrCaseMemoryStoreContractTest`** (memory-testing) — unchanged. Uses Categorical fields.

4. **`QdrantCbrCaseMemoryStoreTest`** (memory-qdrant) — integration test with Testcontainers Qdrant + stub EmbeddingModel verifying end-to-end semantic text ranking.

## Module changes

| Module | Changes |
|--------|---------|
| `memory-api` | New `LocalSimilarityFunction`. `FeatureField.Text` gains `semantic` + `exactMatch()`. `CbrSimilarityScorer` gains 5-arg `score()`. |
| `memory-qdrant` | New `EmbeddingTextSimilarity`. `QdrantCbrCaseMemoryStore.retrieveSimilar()` builds overrides. |
| `memory-cbr-inmem` | No changes. |
| `memory-testing` | No changes. |

## Performance

Per-query cost for N candidates with K semantic Text fields:
- K embed calls for query text (cached → effectively 1 per unique value)
- N × K embed calls for case text values
- Typical N=50, K=1: ~51 embedding calls at ~1-5ms each (ONNX local) = 50-250ms

Acceptable for CBR queries (not a hot path). Batch embedding is a future optimization if needed.

## Future extensibility

- **#107 (categorical similarity tables):** `LocalSimilarityFunction` backed by a lookup table. Same overrides map.
- **#108 (per-field configuration):** Configuration layer populating the overrides map. No mechanism changes.
