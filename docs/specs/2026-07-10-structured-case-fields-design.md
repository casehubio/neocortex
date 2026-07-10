# Structured Case Fields — Nested Objects and List Containment in CbrQuery

**Issue:** casehubio/neocortex#89
**Date:** 2026-07-10
**Status:** Approved

## Context

CBR cases currently store features as `Map<String, Object>` with only flat values
(String, Number) handled end-to-end. `CbrPointBuilder` silently drops Lists and
Maps. The schema (`FeatureField` sealed interface) has three variants: `Categorical`,
`Numeric`, `Text`. This limits case representation to flat key-value pairs.

Real-world cases need richer structure. A game case might have:

```json
{
  "opponent_posture": "ALL_IN",
  "game_phases": ["EARLY_AGGRESSION", "MID_SKIRMISH", "LATE_PUSH"],
  "key_moments": [
    {"type": "FIRST_CONTACT", "minute": 3.2},
    {"type": "BATTLE_WON", "minute": 5.1}
  ],
  "economy_trajectory": {"minute_3": 45, "minute_5": 62, "minute_8": 80}
}
```

Qdrant supports nested object payloads and filtering on nested fields natively.
This work exposes that capability through the neocortex SPI.

## Design Decisions

1. **Structured fields are filter-only** — they narrow the candidate set via hard
   pre-filters but do not participate in weighted similarity scoring. Graded
   similarity over lists/nested objects is domain-specific and poorly generalised.
   Callers who need custom scoring can still use `LocalSimilarityFunction` overrides.

2. **Separate `filters` field on CbrQuery** — structural filter predicates live in
   `Map<String, CbrFilter> filters`, distinct from `Map<String, Object> features`
   (which remains for scored flat fields). Clean separation of scored vs. filtered.

3. **One level of nesting** — inner fields of nested objects and object lists must
   be flat (`Categorical`, `Numeric`, `Text`). Covers all current requirements.
   Recursive nesting can be added later (#91 temporal representation may need it)
   without breaking the sealed hierarchy.

## Data Model Changes

### FeatureField Extensions

Three new variants added to the `FeatureField` sealed interface in `memory-api`:

```java
sealed interface FeatureField permits
    Categorical, Numeric, Text,
    CategoricalList, NestedObject, ObjectList {

    // Existing variants unchanged

    record CategoricalList(String name) implements FeatureField {
        // Stores List<String> values. Filter-only.
        public CategoricalList {
            Objects.requireNonNull(name, "name");
        }
    }

    record NestedObject(String name, List<FeatureField> innerFields) implements FeatureField {
        // Stores Map<String, Object>. Inner fields must be flat.
        public NestedObject {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(innerFields, "innerFields");
            innerFields = List.copyOf(innerFields);
            for (FeatureField f : innerFields) {
                if (f instanceof CategoricalList || f instanceof NestedObject || f instanceof ObjectList)
                    throw new IllegalArgumentException(
                        "Inner fields must be flat (Categorical/Numeric/Text), got: " + f.getClass().getSimpleName());
            }
        }
    }

    record ObjectList(String name, List<FeatureField> innerFields) implements FeatureField {
        // Stores List<Map<String, Object>>. Inner fields must be flat.
        // Same validation as NestedObject.
        public ObjectList {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(innerFields, "innerFields");
            innerFields = List.copyOf(innerFields);
            for (FeatureField f : innerFields) {
                if (f instanceof CategoricalList || f instanceof NestedObject || f instanceof ObjectList)
                    throw new IllegalArgumentException(
                        "Inner fields must be flat (Categorical/Numeric/Text), got: " + f.getClass().getSimpleName());
            }
        }
    }
}
```

Factory methods: `FeatureField.categoricalList(name)`,
`FeatureField.nestedObject(name, innerFields...)`,
`FeatureField.objectList(name, innerFields...)`.

### CbrFilter Sealed Hierarchy

New type in `memory-api`, package `io.casehub.neocortex.memory.cbr`:

```java
public sealed interface CbrFilter {

    record Contains(String value) implements CbrFilter {
        // "list contains this element"
        // Qdrant: matchKeyword("f_field", value)
        public Contains {
            Objects.requireNonNull(value, "value");
        }
    }

    record ContainsAll(List<String> values) implements CbrFilter {
        // "list contains ALL of these"
        // Qdrant: multiple must conditions with matchKeyword on same field
        public ContainsAll {
            Objects.requireNonNull(values, "values");
            if (values.isEmpty()) throw new IllegalArgumentException("values must not be empty");
            values = List.copyOf(values);
        }
    }

    record ContainsAny(List<String> values) implements CbrFilter {
        // "list contains ANY of these"
        // Qdrant: matchKeywords("f_field", values)
        public ContainsAny {
            Objects.requireNonNull(values, "values");
            if (values.isEmpty()) throw new IllegalArgumentException("values must not be empty");
            values = List.copyOf(values);
        }
    }

    record HasMatch(Map<String, Object> subFields) implements CbrFilter {
        // "nested object (or any element in object list) matches these sub-field values"
        // Sub-field values: String (categorical match), Number (exact), NumericRange (range)
        // Qdrant: nested() for ObjectList, dot-notation for NestedObject
        public HasMatch {
            Objects.requireNonNull(subFields, "subFields");
            if (subFields.isEmpty()) throw new IllegalArgumentException("subFields must not be empty");
            subFields = Map.copyOf(subFields);
        }
    }

    // Factory methods
    static Contains contains(String value) { return new Contains(value); }
    static ContainsAll containsAll(List<String> values) { return new ContainsAll(values); }
    static ContainsAny containsAny(List<String> values) { return new ContainsAny(values); }
    static HasMatch hasMatch(Map<String, Object> subFields) { return new HasMatch(subFields); }
}
```

### CbrQuery Changes

New `filters` field added to the record:

```java
public record CbrQuery(
    String tenantId,
    MemoryDomain domain,
    String caseType,
    Map<String, Object> features,        // scored flat fields (unchanged)
    Map<String, CbrFilter> filters,      // structural filters (filter-only)
    Map<String, Double> weights,
    int topK,
    double minSimilarity,
    Instant notBefore,
    String problem,
    double vectorWeight,
    RetrievalMode retrievalMode,
    FusionStrategy fusionStrategy
) { ... }
```

Compact constructor: `Objects.requireNonNull(filters)`, `filters = Map.copyOf(filters)`.

Factory method `CbrQuery.of(...)` passes `Map.of()` for filters (backward compatible).

New builder methods: `withFilter(String field, CbrFilter filter)`,
`withFilters(Map<String, CbrFilter> filters)`.

All existing `with*` methods updated to thread `filters` through.

**Breaking change**: Record constructor gains a parameter. Pre-release — direct
constructor callers (tests, backends) need updating. Factory method callers unaffected.

## Storage

### CbrPointBuilder — Structured Value Serialization

The feature serialization loop (currently lines 77-85) expands to handle structured values:

- `List<String>` (CategoricalList) → Qdrant list value via `ValueFactory`
- `List<Map<String, Object>>` (ObjectList) → Qdrant list of struct values
- `Map<String, Object>` (NestedObject) → Qdrant struct value

The `_features_json` blob (Jackson-serialized) already handles nested Maps and Lists
natively. No change needed there. Individual `f_<name>` fields are written for
Qdrant's filter engine.

### Case Reconstruction

No changes needed. `_features_json` round-trips structured values through Jackson's
`ObjectMapper` with `TypeReference<Map<String, Object>>`. Lists and Maps deserialize
naturally.

## Query Translation

### CbrQueryTranslator — Structural Filter Conditions

New method `applyStructuralFilters(Filter baseFilter, Map<String, CbrFilter> filters, CbrFeatureSchema schema)`:

| CbrFilter variant | Qdrant mapping |
|---|---|
| `Contains(value)` | `ConditionFactory.matchKeyword("f_field", value)` |
| `ContainsAll(values)` | Multiple `must` conditions: `matchKeyword` per value on same field |
| `ContainsAny(values)` | `ConditionFactory.matchKeywords("f_field", values)` |
| `HasMatch(subFields)` on ObjectList | `ConditionFactory.nested("f_field", innerFilter)` where innerFilter has sub-field conditions |
| `HasMatch(subFields)` on NestedObject | Dot-notation: conditions on `"f_field.subFieldName"` |

Sub-field value mapping in `HasMatch`: `String` → `matchKeyword`, `Number` →
`range(gte=val, lte=val)`, `NumericRange` → `range(gte=min, lte=max)`.

Applied in all retrieval paths (identity filter and feature filter) — structural
filters are always hard pre-filters regardless of retrieval mode.

Validation: filter type must match schema field type. `Contains`/`ContainsAll`/`ContainsAny`
only on `CategoricalList`. `HasMatch` only on `NestedObject` or `ObjectList`.
Unknown field → `IllegalArgumentException`.

### CbrCollectionManager — Payload Indexes

`registerSchemaIndexes` switch adds cases for new variants:

- `CategoricalList` → `PayloadSchemaType.Keyword` index on `f_<name>` (Qdrant
  auto-handles array-contains on keyword-indexed array fields)
- `NestedObject` → no explicit index (dot-notation works on unindexed fields)
- `ObjectList` → per-inner-field indexes with array path syntax:
  `f_<name>[].<innerFieldName>` with appropriate `PayloadSchemaType`

## Similarity Scoring

### CbrSimilarityScorer — Skip Structured Fields

Structured fields are invisible to scoring. The scorer's iteration over query
features adds an early skip:

```java
if (field instanceof CategoricalList
    || field instanceof NestedObject
    || field instanceof ObjectList) continue;
```

Structured fields contribute nothing to `weightedSum` or `totalWeight`. If a caller
accidentally puts a structured value in `features` instead of `filters`, it is
silently ignored in scoring.

## In-Memory Backend

### InMemoryCbrCaseMemoryStore — Filter Evaluation

New `matchesFilters(CbrCase, Map<String, CbrFilter>, CbrFeatureSchema)` method
applied after identity filters, before scoring:

| CbrFilter variant | In-memory evaluation |
|---|---|
| `Contains(value)` | `storedList.contains(value)` |
| `ContainsAll(values)` | `storedList.containsAll(values)` |
| `ContainsAny(values)` | `values.stream().anyMatch(storedList::contains)` |
| `HasMatch(subFields)` on NestedObject | All sub-fields match stored object's values |
| `HasMatch(subFields)` on ObjectList | Any element in stored list satisfies all sub-field predicates |

`HasMatch` sub-field matching: `String` → equals, `Number` → equals (via
`doubleValue()`), `NumericRange` → stored value within range bounds.

Missing field in stored case → no match (returns false).

## Validation

### CbrFeatureValidator — Shared Utility

New class in `memory-api` consolidating validation logic currently duplicated
between `CbrQueryTranslator.validateQueryFeatures()` and
`InMemoryCbrCaseMemoryStore.validateQueryFeatures()`:

- `validateStoreFeatures(features, schema)` — store-time value type checking,
  including structured types: `CategoricalList` requires `List<String>`,
  `NestedObject` requires `Map<String, Object>` with inner values matching inner
  schema, `ObjectList` requires `List<Map<String, Object>>` with same inner validation.
- `validateFilters(filters, schema)` — query-time filter-field compatibility checking.
- `validateQueryFeatures(features, schema)` — existing flat feature validation,
  extracted from the two current duplicate implementations.

## Unchanged Components

- **CbrReconciliationService** — re-creates points from CbrCase; structured features
  flow through `features()` → `CbrPointBuilder` automatically.
- **Cross-encoder reranking decorator** — delegates CbrQuery, operates on `problem()`
  text. Does not inspect `features` or `filters`.
- **Reactive bridge** (`BlockingToReactiveCbrBridge`) — `filters` passes through
  CbrQuery record. No new reactive methods needed.

## Contract Tests

New tests in `CbrCaseMemoryStoreContractTest` (~10 tests):

1. CategoricalList store and retrieve (with and without Contains filter)
2. ContainsAll — matches subset, rejects missing element
3. ContainsAny — matches any present, rejects all absent
4. NestedObject store and HasMatch — categorical sub-field match
5. NestedObject HasMatch with NumericRange — range sub-field match
6. ObjectList HasMatch — any-element matching
7. ObjectList HasMatch with multiple sub-fields — same-element constraint
8. Mixed flat + structured — scoring on flat features, filtering on structured
9. Validation: wrong filter type on wrong field type → IllegalArgumentException
10. Validation: store-time type mismatch → IllegalArgumentException

## Module Impact

| Module | Changes |
|---|---|
| `memory-api` | FeatureField (3 variants), CbrFilter (new type), CbrQuery (filters field), CbrFeatureValidator (new), CbrSimilarityScorer (skip structured) |
| `memory-cbr-inmem` | InMemoryCbrCaseMemoryStore (filter evaluation) |
| `memory-qdrant` | CbrPointBuilder (structured serialization), CbrQueryTranslator (structural filters), CbrCollectionManager (payload indexes), QdrantCbrCaseMemoryStore (wire filters) |
| `memory-testing` | CbrCaseMemoryStoreContractTest (~10 new tests) |
| `memory` | NoOpCbrCaseMemoryStore (compile fix — CbrQuery constructor) |
| `memory-cbr-crossencoder` | Compile fix — CbrQuery constructor passthrough |
| `memory-cbr-embedding` | No changes |
