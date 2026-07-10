# Temporal Case Representation — Design Spec

**Issue:** casehubio/neocortex#91
**Date:** 2026-07-10
**Status:** Draft

## Problem

CBR cases currently represent point-in-time snapshots — flat features (Categorical, Numeric, Text) and structured fields (CategoricalList, NestedObject, ObjectList). Real-world cases often involve sequences over time: an economy trajectory across a game, a patient's vitals over days, a manufacturing process's sensor readings. "Find cases where the trajectory evolved like this" requires comparing ordered sequences, not fixed values.

## Decision

Extend the `FeatureField` sealed hierarchy with two new variants for temporal data. Temporal sequences are features — they live in `CbrCase.features()`, are schema-validated, and participate in weighted similarity scoring alongside flat features. No new modules, no new SPIs, no new `CbrCase` subtypes.

### Alternatives considered

**New CbrCase subtype (`TemporalCbrCase`):** Rejected — temporal data is a kind of feature, not a kind of case. A game case naturally has both flat features (race, mmr) and temporal features (economy curve). Forcing a choice between "feature-vector case" and "temporal case" is a false dichotomy.

**Sequence embeddings:** Deferred — requires a trained encoder per domain, ties to ONNX infrastructure (#77), and is lossy. Can be added later as an additional retrieval leg. The hybrid fusion infrastructure already supports multiple legs.

**Qdrant server-side sequence filtering:** Deferred — marginal benefit when candidate sets are already filtered by tenant/caseType/features/notBefore. Adds complexity for limited gain.

## Design

### 1. New FeatureField variants

Two new sealed permits on `FeatureField`:

#### TimeSeries

```java
record TimeSeries(String name, List<FeatureField> innerFields,
                  String timestampField) implements FeatureField
```

An ordered sequence of observations over time. Each observation is a `Map<String, Object>` validated against `innerFields` — reusing the same flat-field whitelist that `NestedObject` and `ObjectList` enforce (only Categorical, Numeric, Text inner fields; no nesting, no SimilaritySpec on inner fields, no semantic Text).

`timestampField` names one of the `innerFields` that serves as the ordering axis. Must refer to a `Numeric` inner field. Observations are stored in ascending timestamp order — enforced at store-time validation.

Store value: `List<Map<String, Object>>`.

#### DiscreteSequence

```java
record DiscreteSequence(String name) implements FeatureField
```

An ordered `List<String>` of categorical labels. No inner schema — just a sequence of tokens.

Store value: `List<String>`.

#### Relationship to ObjectList

`ObjectList` is an unordered set queried via `HasMatch` filters (any-element-matching). `TimeSeries` is ordered — position matters, queried via sequence similarity (DTW). `DiscreteSequence` is ordered — queried via edit distance. Different semantics, different query paths.

#### Schema example

```java
CbrFeatureSchema.of("starcraft-game",
    FeatureField.categorical("race"),
    FeatureField.numeric("mmr", 0, 8000),
    FeatureField.timeSeries("economyCurve", "minute",
        FeatureField.numeric("minute", 0, 30),
        FeatureField.numeric("economy", 0, 500),
        FeatureField.numeric("army", 0, 200),
        FeatureField.categorical("posture")
    ),
    FeatureField.discreteSequence("phaseProgression")
);
```

### 2. Validation

#### Store-time (`CbrFeatureValidator.validateStoreFeatures`)

**TimeSeries:**
- Value must be `List<Map<String, Object>>`
- Each observation validated against `innerFields` (same logic as NestedObject/ObjectList inner validation)
- Timestamp field must be present in every observation
- Observations must be in ascending timestamp order — reject if any observation has a timestamp ≤ its predecessor
- Empty list is valid (no observations yet)

**DiscreteSequence:**
- Value must be `List<String>`
- Empty list is valid

#### Query-time (`CbrFeatureValidator.validateQueryFeatures`)

Both temporal field types are allowed in query features (unlike structured fields which throw). The query value has the same shape as the store value — a full sequence compared via similarity algorithms.

- TimeSeries query: `List<Map<String, Object>>`, same validation as store (ascending timestamps)
- DiscreteSequence query: `List<String>`

#### Filter validation (`CbrFeatureValidator.validateFilters`)

Temporal fields do not support `CbrFilter` predicates. Attempting to use Contains/ContainsAll/ContainsAny/HasMatch on a TimeSeries or DiscreteSequence field throws `IllegalArgumentException`.

### 3. Similarity algorithms

Two pure-Java implementations in `memory-api`. No external dependencies.

#### DTW (Dynamic Time Warping) — for TimeSeries

Standard DTW with Euclidean distance on multi-dimensional observations.

- Only `Numeric` inner fields participate in distance computation. Categorical and Text inner fields are structural metadata — ignored by DTW.
- Distance between two observations: Euclidean distance across all shared numeric inner fields, each normalized by the field's `[min, max]` range (fields with different scales contribute equally).
- Cost matrix: standard O(n×m) dynamic programming. No windowing constraint (full matrix).
- Normalization: DTW distance divided by `max(n, m)` for length independence.
- Similarity: `1.0 / (1.0 + normalizedDtwDistance)` — maps distance ∈ [0, ∞) to similarity ∈ (0, 1]. Zero distance → 1.0.

#### Edit Distance — for DiscreteSequence

Standard Levenshtein distance with uniform costs (insert = delete = substitute = 1).

- O(n×m) dynamic programming.
- Similarity: `1.0 - (editDistance / max(n, m))`. Zero edits → 1.0. Both empty → 1.0.

#### Integration into CbrSimilarityScorer

New branches in `localSimilarity()`:

```java
case FeatureField.TimeSeries ts -> dtwSimilarity(ts, queryVal, caseVal, overrides)
case FeatureField.DiscreteSequence ds -> editDistanceSimilarity(queryVal, caseVal, overrides)
```

Three-level precedence applies:
1. Caller-provided `LocalSimilarityFunction` override (if present)
2. No SimilaritySpec for temporal fields in this iteration (reserved for future: windowed DTW, weighted edit distance)
3. Type default: DTW for TimeSeries, edit distance for DiscreteSequence

#### Performance

For 1000 cases × 50 time steps × 5 numeric fields per observation:
- DTW: ~50×50 = 2,500 cells × 1000 candidates = 2.5M cells. Each cell: 5 normalized subtractions + sqrt. Estimate: < 50ms.
- Pre-filtering by tenant, caseType, flat features, notBefore reduces candidates before temporal scoring runs.

### 4. CbrQuery interaction

Temporal features go in `CbrQuery.features()` alongside flat features. No new fields on `CbrQuery`.

```java
CbrQuery.of(tenantId, domain, "starcraft-game", Map.of(
    "race", "Terran",
    "mmr", 4500,
    "economyCurve", List.of(
        Map.of("minute", 1, "economy", 30, "army", 0, "posture", "MACRO"),
        Map.of("minute", 3, "economy", 45, "army", 5, "posture", "MACRO"),
        Map.of("minute", 5, "economy", 62, "army", 12, "posture", "AGGRESSIVE")
    ),
    "phaseProgression", List.of("MACRO", "MACRO", "AGGRESSIVE", "ALL_IN")
), 10);
```

Weights apply normally:
```java
query.withWeight("economyCurve", 3.0).withWeight("race", 0.5)
```

Retrieval modes:
- `FEATURE_ONLY`: DTW/edit distance run client-side against matching candidates. Primary path for temporal similarity.
- `SEMANTIC_ONLY`: Temporal fields irrelevant — pure vector search on `problem()`.
- `HYBRID`: Temporal fields participate in the composite feature score, fused with semantic vector score.

### 5. Storage

#### Qdrant payload (`CbrPointBuilder`)

No changes needed. `CbrPointBuilder` already handles `List<Map>` via `toListValue`/`toStructValue` and `List<String>` via `toListValue`. Values flow through the existing `features()` map serialization path as prefixed payload fields (`f_<name>`).

#### Qdrant reconstruction (`QdrantCbrCaseMemoryStore`)

`reconstructCase` must handle temporal feature values — deserializing `List<Map>` and `List<String>` from Qdrant payload back into `features()`. The `_features_json` payload field already stores the full features map as JSON; reconstruction reads from that, so no structural changes needed.

`CbrQueryTranslator` — reject filters on temporal fields (same validation as `CbrFeatureValidator.validateFilters`).

#### In-memory backend

No code changes. Delegates to `CbrSimilarityScorer` and `CbrFeatureValidator` which gain the new field type handling.

### 6. Module impact

| Module | Changes |
|--------|---------|
| `memory-api` | `FeatureField` — add TimeSeries, DiscreteSequence. `CbrFeatureValidator` — validation for new types. `CbrSimilarityScorer` — DTW and edit distance + new localSimilarity branches. New: `DtwSimilarity`, `EditDistanceSimilarity` utility classes. |
| `memory-testing` | `CbrCaseMemoryStoreContractTest` — ~25 new tests. Unit tests for DTW and edit distance. |
| `memory-cbr-inmem` | No code changes (delegates to scorer/validator). |
| `memory-qdrant` | Reconstruction handles temporal values. Filter rejection for temporal fields. |

No new modules.

## Out of scope

- **SimilaritySpec for temporal fields** — windowed DTW, weighted edit distance, approximate DTW. Deferred to #92.
- **Sequence embeddings** — encoding sequences into vectors for Qdrant-native search. Future enhancement.
- **Temporal-specific CbrFilter variants** — "sequence contains subsequence". Model via flat features if needed.
- **Qdrant payload indexing for temporal fields** — no per-observation indexes. Temporal fields scored client-side.
- **Alignment path extraction** — DTW can produce the optimal alignment path for explainability. Listed in #92 acceptance criteria. DTW implementation here computes cost matrix; path extraction adds without API change.

## Contract tests

~25 new tests in `CbrCaseMemoryStoreContractTest`:

**Schema and validation:**
- `temporal_timeSeries_schemaCreation`
- `temporal_discreteSequence_schemaCreation`
- `temporal_timeSeries_validation_storeAscendingTimestamps`
- `temporal_timeSeries_validation_storeNonAscending_rejected`
- `temporal_timeSeries_validation_missingTimestampField_rejected`
- `temporal_timeSeries_validation_innerFieldTypes`
- `temporal_timeSeries_validation_emptyList_accepted`
- `temporal_discreteSequence_validation_storeListOfStrings`
- `temporal_discreteSequence_validation_storeWrongType_rejected`
- `temporal_filter_onTemporalField_rejected`

**Similarity and retrieval:**
- `temporal_timeSeries_identicalSequences_scorePerfect`
- `temporal_timeSeries_differentSequences_scoredByDtw`
- `temporal_timeSeries_variableLength_handledByDtw`
- `temporal_timeSeries_singleObservation_degenerateDtw`
- `temporal_discreteSequence_identicalSequences_scorePerfect`
- `temporal_discreteSequence_oneSubstitution_scoreLessThanPerfect`
- `temporal_discreteSequence_completelyDifferent_scoreNearZero`
- `temporal_discreteSequence_emptyVsNonEmpty_scoreZero`
- `temporal_discreteSequence_bothEmpty_scorePerfect`

**Integration:**
- `temporal_mixedFlatAndTemporal_weightedScoring`
- `temporal_weightOverride_temporalFieldDominates`
- `temporal_flatFeatureFilter_reducesCandidatesBeforeDtw`

**Round-trip:**
- `temporal_timeSeries_storeAndRetrieve_roundTrip`
- `temporal_discreteSequence_storeAndRetrieve_roundTrip`
- `temporal_coexistsWithStructuredFields`
