# CBR Trend Detection Layer — Design Spec

**Issue:** casehubio/neocortex#88
**Date:** 2026-07-14
**Status:** Approved

## Context

Issue #88 was filed before the temporal CBR infrastructure existed. Since then,
the trajectory comparison layer has shipped:

- `FeatureField.TimeSeries` / `DiscreteSequence` — temporal field types in schema
- `DtwSimilarity` — full DTW with Unconstrained / SakoeChibaBand / ItakuraParallelogram
  warping constraints, early abandonment via `abandonCostThreshold`
- `LbKeogh` — O(n) lower-bound pruning for SakoeChibaBand DTW
- `EditDistanceSimilarity` — weighted Levenshtein for DiscreteSequence
- `CbrSimilarityScorer` — dispatches DTW and edit distance for temporal fields
- `TemporalDecay` on `CbrQuery` — exponential recency scoring via HalfLife
- 23+ contract tests covering store, validate, score, round-trip

What remains is the **trend detection layer** — the ability to characterize
trajectories by their properties (slope, acceleration, change-points) and use
those properties in CBR scoring and filtering.

## Problem

DTW answers "Are these two shapes similar?" but clinicians ask:

- "How fast is this escalating?" → slope
- "When did it start getting worse?" → change-point
- "Is the escalation accelerating?" → acceleration
- "How unstable is this trajectory?" → volatility
- "Find me past cases that escalated at a similar rate" → trend as a queryable feature

These are characterizations of trajectories — derived numeric properties that
should participate in CBR scoring and filtering alongside the raw DTW shape
comparison.

## Design Decision: No TemporalCbrCase

The CbrCase type hierarchy discriminates by problem-solution reasoning paradigm:
TextualCbrCase (text matching), FeatureVectorCbrCase (feature scoring),
PlanCbrCase (plan adaptation). A TemporalCbrCase would discriminate by feature
content — a category error. Cases with temporal fields remain FeatureVectorCbrCase
(or PlanCbrCase) with TimeSeries fields alongside flat features.

## Architecture

Trend metrics are **derived Numeric features** computed from TimeSeries data.
Once derived, they slot into existing scoring + filtering infrastructure with
no new query types, filter types, or case types.

### Tier 1 — memory-api (pure Java, zero deps)

#### TrendType enum

```java
public enum TrendType {
    SLOPE,              // linear regression per inner Numeric field
    DELTA,              // last - first per inner Numeric field
    VOLATILITY,         // standard deviation per inner Numeric field
    ACCELERATION,       // rate of change of slope per inner Numeric field
    CHANGE_POINTS,      // CUSUM count per inner Numeric field
    DURATION,           // observation window (per-TimeSeries)
    OBSERVATION_COUNT   // number of observations (per-TimeSeries)
}
```

Per-inner-field metrics (SLOPE, DELTA, VOLATILITY, ACCELERATION, CHANGE_POINTS)
produce one derived Numeric field per inner Numeric field in the TimeSeries.

Per-TimeSeries metrics (DURATION, OBSERVATION_COUNT) produce one derived field
per TimeSeries.

#### TrendSpec record

```java
public record TrendSpec(Set<TrendType> types, ChronoUnit timeUnit) {
    public TrendSpec {
        Objects.requireNonNull(types);
        if (types.isEmpty())
            throw new IllegalArgumentException("At least one TrendType required");
        types = Set.copyOf(types);
        Objects.requireNonNull(timeUnit);
    }
    public TrendSpec(Set<TrendType> types) { this(types, ChronoUnit.HOURS); }
}
```

Attached to `FeatureField.TimeSeries` as a nullable field alongside the existing
nullable `SimilaritySpec`. Independent concerns: SimilaritySpec controls DTW
comparison; TrendSpec controls trend feature derivation.

#### TimeSeries field extension

```java
record TimeSeries(String name, List<FeatureField> innerFields,
                  String timestampField, SimilaritySpec similaritySpec,
                  TrendSpec trendSpec) implements FeatureField
```

New factory method:
```java
static FeatureField timeSeries(String name, String timestampField,
    SimilaritySpec spec, TrendSpec trendSpec, FeatureField... innerFields)
```

Existing factory overloads pass `null` for trendSpec (backward compatible).

#### TrendFieldNaming utility

Deterministic derived field names using underscore separators (not dots, to
avoid Qdrant dot-notation path collisions):

- Per-inner-field: `{tsName}_{trendType}_{innerFieldName}`
  - Example: `vitals_slope_heart_rate`
- Per-TimeSeries: `{tsName}_{trendType}`
  - Example: `vitals_duration`

#### CbrFeatureSchema auto-expansion

On construction, CbrFeatureSchema detects TimeSeries fields with non-null
TrendSpec and appends derived Numeric fields with heuristic ranges:

| TrendType | Range | Rationale |
|---|---|---|
| SLOPE | `[-(max-min), +(max-min)]` | Full range traversal per timeUnit |
| DELTA | `[-(max-min), +(max-min)]` | Full range change first-to-last |
| VOLATILITY | `[0, (max-min)]` | Std dev bounded by range |
| ACCELERATION | `[-(max-min), +(max-min)]` | Same magnitude as slope |
| CHANGE_POINTS | `[0, 100]` | Reasonable upper bound |
| DURATION | `[0, 8760]` | Hours in a year |
| OBSERVATION_COUNT | `[0, 1000]` | Reasonable upper bound |

Validation: name collision between declared and derived fields is rejected.

#### TrendProfile record

```java
public record TrendProfile(Map<String, Double> metrics) {
    public TrendProfile { metrics = Map.copyOf(metrics); }
    public Map<String, FeatureValue> toFeatures() { /* each → FeatureValue.number() */ }
}
```

#### TrendAnalyzer utility

```java
public final class TrendAnalyzer {
    public static TrendProfile analyze(
        List<Map<String, FeatureValue>> observations, TimeSeries schema);

    public static void enrichFeatures(
        Map<String, FeatureValue> features, CbrFeatureSchema schema);
}
```

`analyze` — computes trend metrics from raw observations. Extracts timestamps,
converts to doubles in declared timeUnit, computes each requested TrendType.

`enrichFeatures` — scans a features map for TimeSeries values with TrendSpec,
runs `analyze`, merges derived Numeric values back into the map.

**Algorithms (all O(n)):**

- **SLOPE** — Least-squares linear regression. Single-pass running sums.
  Returns 0.0 for ≤1 observation.
- **DELTA** — `values[last] - values[first]`. Returns 0.0 for ≤1 observation.
- **VOLATILITY** — Population standard deviation via Welford's algorithm
  for numerical stability. Returns 0.0 for <2 observations.
- **ACCELERATION** — Split observations into halves, compute slope of each,
  acceleration = (slope₂ - slope₁) / time between half midpoints.
  Returns 0.0 for <4 observations.
- **CHANGE_POINTS** — CUSUM control chart. Running mean, cumulative positive
  and negative deviations, threshold at 1.5 × stddev. Count of detected
  change-points. Returns 0 for <3 observations.
- **DURATION** — Last timestamp minus first timestamp in declared timeUnit.
  Returns 0.0 for ≤1 observation.
- **OBSERVATION_COUNT** — `observations.size()`.

**Edge cases:**
- Empty observations → all metrics zero
- Non-numeric inner fields → skipped
- Missing field in an observation → observation skipped for that field

### Tier 2 — memory module (CDI wiring)

#### TrendEnrichmentDecorator

`@Decorator @Priority(90)` on CbrCaseMemoryStore. Intercepts `store()` only:

1. Looks up registered schema for the caseType
2. If schema has TimeSeries fields with TrendSpec → `TrendAnalyzer.enrichFeatures()`
3. Constructs a new CbrCase with enriched features map
4. Delegates with enriched case

Priority 90 places enrichment early — before outcome weighting (65),
cross-encoder reranking (75), and tracking (50).

Activation: classpath-activated. TrendSpec on schema IS the declaration of intent.

#### ReactiveTrendEnrichmentDecorator

Same logic, same priority. Wraps synchronous enrichment in `Uni.createFrom().item()`
(pure computation, no I/O).

### Backend impact

All backends benefit automatically — no code changes:

- **InMemory** — schema expansion adds Numeric fields handled by CbrSimilarityScorer.
  LbKeogh still applies to raw TimeSeries DTW.
- **Qdrant** — derived features stored in `_features_json` payload via existing
  serialization. Client-side scoring via CbrSimilarityScorer.
- **JPA** — JSON feature serialization handles additional Numeric values.

The enrichment decorator adds derived features before any store sees the case.

## Consumer API

**Schema declaration:**
```java
var schema = new CbrFeatureSchema("clinical-ae",
    FeatureField.categorical("drug"),
    FeatureField.numeric("age", 0, 120),
    FeatureField.timeSeries("vitals", "timestamp",
        new DtwSpec(WarpingConstraint.unconstrained()),
        new TrendSpec(Set.of(SLOPE, DELTA, CHANGE_POINTS), ChronoUnit.DAYS),
        FeatureField.numeric("heart_rate", 40, 200),
        FeatureField.numeric("bp_systolic", 60, 250)));
// Auto-expands with vitals_slope_heart_rate, vitals_delta_heart_rate, etc.
```

**Store time (automatic via decorator):**
```java
store.store(new FeatureVectorCbrCase(problem, solution, null, null,
    Map.of("drug", FeatureValue.string("pembrolizumab"),
           "age", FeatureValue.number(67),
           "vitals", FeatureValue.structList(observations))),
    "clinical-ae", "patient-1", CBR, "tenant-1", null);
// Decorator enriches with vitals_slope_heart_rate: 15.0, etc.
```

**Query time (consumer calls enrichFeatures):**
```java
var queryFeatures = new HashMap<>(Map.of(
    "drug", FeatureValue.string("pembrolizumab"),
    "age", FeatureValue.number(65),
    "vitals", FeatureValue.structList(currentObservations)));
TrendAnalyzer.enrichFeatures(queryFeatures, schema);

var query = CbrQuery.of(tenant, CBR, "clinical-ae", queryFeatures, 10)
    .withWeight("vitals_slope_heart_rate", 3.0)   // prioritize escalation rate
    .withWeight("vitals", 2.0);                   // DTW shape matching
```

## Test plan

### TrendAnalyzer unit tests (memory-api)

- Each algorithm tested independently with known-answer values
- Edge cases: empty, single, two, four observations
- Welford's numerical stability for volatility
- CUSUM threshold sensitivity for change-points
- `enrichFeatures` with multiple TimeSeries fields

### Contract tests (memory-testing, CbrCaseMemoryStoreContractTest)

Schema + validation:
- `trend_schemaWithTrendSpec_expandsDerivedFields`
- `trend_validation_trendFieldNameCollision_rejected`
- `trend_enrichment_storeWithTrendSpec_derivedFieldsPopulated`

Scoring integration:
- `trend_slope_similarSlopesScoreHigher`
- `trend_delta_weightsAffectRanking`
- `trend_mixedTemporalAndTrend_compositeScoringWorks`

Edge cases:
- `trend_emptyObservations_trendFeaturesAreZero`
- `trend_singleObservation_slopeDeltaZero`
- `trend_noTrendSpec_noDerivedFields`

### Decorator tests (memory module)

- `trendEnrichment_storeEnrichesFeatures`
- `trendEnrichment_noTrendSpec_passesThrough`
- `trendEnrichment_retrievePassesThrough`
- Reactive parity tests

## Scope boundary

**In scope:** TrendSpec, TrendType, TrendProfile, TrendFieldNaming, TrendAnalyzer,
schema auto-expansion, TrendEnrichmentDecorator + reactive parity, contract tests,
TrendAnalyzer unit tests.

**Out of scope (future work):**
- DiscreteSequence trend analysis (transition count, dominant label) — different
  problem (sequential pattern mining)
- Windowed trend computation (trends over last N hours only) — follow-up
- Custom CUSUM threshold configuration — extend TrendSpec later if needed
- Qdrant-side LbKeogh pruning for trend-enriched queries — optimization
