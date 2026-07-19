# Retrieval Tracking Analysis Service — Design Spec

**Issue:** casehubio/neocortex#109
**Date:** 2026-07-19
**Status:** Approved
**Depends on:** #105 (retrieval tracking SPI — landed)

## Problem

The retrieval tracking SPI (#105) records raw events: which documents were
returned for which query, and optional graduated feedback on document
usefulness. But raw events aren't actionable — no consumer can look at
thousands of retrieval records and decide which documents need attention.

The gap is a computation layer that interprets the event log and surfaces
structured quality signals. Engine's `gardenUnretrieved` MCP tool already
does a primitive version of this inline (~60 lines of manual set-diffing),
but the logic is generic and belongs in neocortex.

## Design Decisions

1. **Pure computation, not an SPI.** The analysis service is a stateless
   utility class with static methods — same pattern as `CbrSimilarityScorer`
   in `memory-api`. There's one correct way to compute "retrieval frequency
   per document" from `findRecords()`. Multiple implementations would be
   premature abstraction. If storage-level aggregation (SQL GROUP BY) is
   needed later for scale, we add aggregation methods to `RetrievalTracker`
   itself — the analysis logic on top stays the same.

2. **Returns structured data, never executes actions.** neocortex is
   Foundation tier — it doesn't know what "review" means for a garden
   entry or "flag for expert review" means for a clinical corpus.
   `DocumentQualitySignal` carries a domain-agnostic classification
   (`NEVER_RETRIEVED`, `HIGH_RETRIEVAL_LOW_QUALITY`, `STALE`) that
   consumers map to domain-specific actions. This follows the trust
   scoring pattern in ledger: compute scores, let consumers set thresholds.

3. **Lives in `rag-api`, not a new module.** Both inputs (`RetrievalTracker`,
   `EmbeddingIngestor`) are already in `rag-api`. The computation has zero
   external dependencies. `memory-api` already contains pure computation
   classes (`CbrSimilarityScorer`, `DtwSimilarity`, `TrendAnalyzer`,
   `CbrFeatureValidator`) alongside its SPIs — this is the established
   pattern, not an exception.

4. **Focused static methods, not a monolithic analyzer.** Three methods
   that each compute one analysis dimension independently:
   `documentStats`, `unretrievedDocuments`, `qualitySignals`. Consumers
   call only what they need. The query→document→outcome correlation graph
   (mentioned in the issue) is deferred — it's a fundamentally different
   kind of computation (graph-building vs. aggregation) with no consumer
   yet.

5. **Caller-controlled thresholds.** What counts as "low quality" or
   "stale" depends on the corpus and domain. `QualityThresholds` puts
   the heuristic knobs in the caller's hands with sensible defaults.
   The analysis service never hardcodes domain assumptions.

## Value Types (rag-api)

### DocumentStats

Per-document retrieval statistics computed from `RetrievalRecord` and
`RetrievalFeedback` data within a time window:

| Field | Type | Notes |
|-------|------|-------|
| `sourceDocumentId` | `String` | The document being analysed |
| `retrievalCount` | `int` | Total retrieval appearances in the window |
| `firstRetrieved` | `Instant` | Earliest retrieval timestamp |
| `lastRetrieved` | `Instant` | Most recent retrieval timestamp |
| `averageRelevanceScore` | `double` | Mean relevance score across all appearances |
| `feedbackDistribution` | `Map<RetrievalOutcome, Integer>` | Outcome → count; empty if no feedback |

`feedbackDistribution` uses the existing `RetrievalOutcome` enum. An empty
map means no feedback was submitted — itself a signal (document returned
but never engaged with).

### DocumentQualitySignal

A document flagged by a quality heuristic:

| Field | Type | Notes |
|-------|------|-------|
| `sourceDocumentId` | `String` | The flagged document |
| `stats` | `DocumentStats` | Underlying statistics (null for NEVER_RETRIEVED — no retrieval data exists) |
| `signal` | `QualitySignal` | Why it was flagged |

### QualitySignal

Domain-agnostic quality classification:

| Value | Meaning |
|-------|---------|
| `NEVER_RETRIEVED` | Not in any retrieval record within the window |
| `HIGH_RETRIEVAL_LOW_QUALITY` | Frequently retrieved but mostly NOT_RELEVANT / PARTIALLY_RELEVANT feedback |
| `STALE` | Retrieved historically but not within the stale window |

Consumers map these to domain actions. Garden: review/erase. Clinical:
flag for expert review. Legal: archive check.

### QualityThresholds

Caller-controlled heuristic parameters:

| Field | Type | Default | Notes |
|-------|------|---------|-------|
| `minRetrievalsForQualityCheck` | `int` | 3 | Document must have at least this many retrievals before checking feedback quality |
| `lowQualityRatio` | `double` | 0.7 | Fraction of NOT_RELEVANT + PARTIALLY_RELEVANT feedback to trigger HIGH_RETRIEVAL_LOW_QUALITY |
| `staleWindow` | `Duration` | 90 days | No retrieval within this window → STALE |

`QualityThresholds.defaults()` provides the default values.

Validation: `minRetrievalsForQualityCheck` must be ≥ 1, `lowQualityRatio`
must be in [0, 1], `staleWindow` must not be null.

## API (rag-api)

`RetrievalAnalyzer` — pure static utility class in
`io.casehub.neocortex.rag`:

```java
public final class RetrievalAnalyzer {
    private RetrievalAnalyzer() {}

    public static Map<String, DocumentStats> documentStats(
            RetrievalTracker tracker,
            CorpusRef corpus,
            Instant since, Instant until);

    public static Set<String> unretrievedDocuments(
            RetrievalTracker tracker,
            EmbeddingIngestor ingestor,
            CorpusRef corpus,
            Instant since, Instant until);

    public static List<DocumentQualitySignal> qualitySignals(
            RetrievalTracker tracker,
            EmbeddingIngestor ingestor,
            CorpusRef corpus,
            Instant since, Instant until,
            QualityThresholds thresholds);
}
```

### Method Behaviour

**`documentStats`** — Calls `tracker.findRecords()` and
`tracker.findFeedback()` once each for the given corpus and time window.
Iterates in memory: groups retrieved documents by `sourceDocumentId`,
computes count, min/max timestamps, average relevance score. Joins
feedback by `(retrievalId, sourceDocumentId)` to build the feedback
distribution. Returns only documents that appear in retrieval records
(not the full corpus inventory).

**`unretrievedDocuments`** — Calls `tracker.findRetrievedDocumentIds()`
and `ingestor.listDocuments()`. Returns the set difference:
documents in the ingestor inventory with zero retrieval records in
the window. Cheap — no record-level iteration.

**`qualitySignals`** — Calls `documentStats()` internally, then calls
`unretrievedDocuments()`. Applies thresholds from `QualityThresholds`.
Returns a flat list sorted by signal severity: NEVER_RETRIEVED first,
then HIGH_RETRIEVAL_LOW_QUALITY, then STALE. Each entry carries its
`DocumentStats` so the consumer can inspect underlying data
(null stats for NEVER_RETRIEVED — no retrieval data exists by definition).
When a document could match multiple signals, only the highest severity
is emitted.

All methods are stateless. No caching, no side effects, no CDI.

## Module Placement

All new code in `rag-api`:

| File | Type | Location |
|------|------|----------|
| `RetrievalAnalyzer` | Utility class | `rag-api/src/main/java/io/casehub/neocortex/rag/` |
| `DocumentStats` | Record | Same package |
| `DocumentQualitySignal` | Record | Same package |
| `QualitySignal` | Enum | Same package |
| `QualityThresholds` | Record | Same package |
| `RetrievalAnalyzerTest` | Test | `rag-api/src/test/java/io/casehub/neocortex/rag/` |

No new module. No new dependencies for `rag-api` — all inputs
(`RetrievalTracker`, `EmbeddingIngestor`, `CorpusRef`, `RetrievalRecord`,
`RetrievalFeedback`, `RetrievalOutcome`, `RetrievedDocumentRef`) are
already in `rag-api`.

## Testing Strategy

Tests in `rag-api/src/test/java/` using inline anonymous stubs of
`RetrievalTracker` and `EmbeddingIngestor`. No dependency on `rag-testing`
(which would be circular). Stubs return pre-built data for deterministic
assertions.

### Test Coverage

**`documentStats`:**
- Single document, single retrieval
- Multiple retrievals for same doc (count, timestamps, averaged score)
- Multiple documents (independent stats)
- With feedback (distribution populated)
- Mixed feedback outcomes (each outcome counted)
- No retrievals in window (empty map)
- Multiple chunks collapsed to same sourceDocumentId

**`unretrievedDocuments`:**
- All documents retrieved → empty set
- Some never retrieved → correct set difference
- Empty corpus → empty set
- Empty retrieval history → all documents returned

**`qualitySignals`:**
- NEVER_RETRIEVED for unretrieved docs
- HIGH_RETRIEVAL_LOW_QUALITY when ratio exceeds threshold
- HIGH_RETRIEVAL_LOW_QUALITY not flagged when below threshold
- Below minRetrievalsForQualityCheck → not flagged even with bad feedback
- STALE when last retrieval outside stale window
- Multiple signals possible → highest severity only
- Custom thresholds override defaults
- Result ordering: NEVER_RETRIEVED > HIGH_RETRIEVAL_LOW_QUALITY > STALE

**`QualityThresholds`:**
- `defaults()` returns expected values
- Validation: negative minRetrievals rejected, ratio outside [0,1] rejected, null staleWindow rejected

## Consumer Upgrade Path (Not In Scope)

Engine's `gardenUnretrieved` MCP tool can replace its ~60 lines of inline
analysis with:

```java
Map<String, DocumentStats> stats = RetrievalAnalyzer.documentStats(
        tracker, corpus, since, until);
List<DocumentQualitySignal> signals = RetrievalAnalyzer.qualitySignals(
        tracker, ingestor, corpus, since, until,
        new QualityThresholds(minDays, 0.7, Duration.ofDays(staleDays)));
```

The MCP tool retains garden-specific logic: `minDays` filtering based on
GE date parsing, domain grouping from document ID path prefixes, and
human-readable formatted output. The generic computation moves to
neocortex.

Engine upgrade is a follow-up change in `Hortora/engine`, not part of #109.

## What This Enables (future)

- Query→document→outcome correlation graph (deferred — no consumer yet)
- Retrieval strategy A/B comparison via outcome distributions
- Automatic re-ranking model training from feedback signals
- Scheduled curation reports via CDI `@Scheduled` + analysis service

## Out of Scope

- Query→document→outcome correlation graph (deferred to follow-up)
- Engine `gardenUnretrieved` refactoring (separate repo)
- Reactive variants (the underlying `RetrievalTracker` methods are blocking;
  reactive callers use the existing `BlockingToReactiveRetrievalTracker`
  bridge — the analysis methods themselves are pure computation that
  completes synchronously)
- CDI integration / `@ApplicationScoped` bean (pure static methods —
  no CDI needed)
- REST endpoints for browsing analysis data
- Scheduled/periodic analysis runs
