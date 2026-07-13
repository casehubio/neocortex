# CBR Outcome-Weighted Retrieval & Retrieval Traceability

**Issue:** casehubio/neocortex#84 — CBR Phase 4
**Date:** 2026-07-13
**Status:** Design approved

## Context

`recordOutcome` and EMA confidence adjustment landed in #140. Every CBR case now
carries a `confidence` field updated by outcome feedback — but `retrieveSimilar`
ignores it. Confidence is dead data. Additionally, no retrieval decision is
auditable: there is no record of what was queried, what was returned, or how
scores were computed. For regulated domains (clinical, AML), retrieval
traceability is a compliance requirement.

**Garden context:**
- GE-20260612-bd3b4d: trust-scored routing is degenerate CBR (Retain+Reuse only).
  This issue activates Revise (outcome weighting) and adds observability.
- GE-20260706-56a75c: `WorkerOutcomeResolvedEvent` fires only for non-success
  outcomes. Consumers wiring outcome recording must use
  `WorkflowExecutionCompleted` instead.

## Scope

**In scope (remaining after #140):**
1. Outcome-weighted retrieval — confidence modulates similarity scores
2. Retrieval traceability — tracker SPI + SQLite persistence + CDI event
3. ExplanationRenderer SPI — human-readable rendering of retrieval traces

**Already delivered by #140:**
- `recordOutcome(caseId, tenantId, CbrOutcome)` on both SPIs
- `CbrOutcome` record with EMA `adjustConfidence`
- All 6 implementations, 9 contract tests

## Architecture

### New Types in memory-api

All in `io.casehub.neocortex.memory.cbr`. Zero external dependencies.

#### CbrRetrievalTrace (record)

```java
public record CbrRetrievalTrace(
    String traceId,
    CbrQuery query,
    List<TracedCase> results,
    Instant timestamp
) {
    public record TracedCase(
        String caseId,
        double score,
        boolean reranked,
        Map<String, Double> featureSimilarities,
        Double confidence
    ) {}
}
```

`TracedCase` snapshots the case's state at retrieval time. If confidence changes
later via `recordOutcome`, the trace preserves what the caller actually saw.

#### CbrRetrievalRecorded (CDI event)

```java
public record CbrRetrievalRecorded(
    String traceId,
    CbrQuery query,
    List<CbrRetrievalTrace.TracedCase> results
) {}
```

Lighter than the full trace. Consumers needing the timestamp or full trace
query the tracker.

#### CbrRetrievalTracker (SPI)

```java
public interface CbrRetrievalTracker {
    String record(CbrQuery query, List<ScoredCbrCase<?>> results);
    List<CbrRetrievalTrace> findTraces(String caseType, String tenantId,
                                        Instant since, Instant until);
    int purgeOlderThan(Instant cutoff);
}
```

Three methods: record, query, purge. No feedback method — outcome feedback is
already handled by `CbrCaseMemoryStore.recordOutcome` (the Revise step from #140).

#### OutcomeWeightingFunction (SPI)

```java
@FunctionalInterface
public interface OutcomeWeightingFunction {
    double apply(double similarity, double confidence);
}
```

Default: linear interpolation with configurable influence parameter.
Consumers needing domain-specific weighting provide their own bean.

#### ExplanationRenderer (SPI)

```java
public interface ExplanationRenderer {
    String render(CbrRetrievalTrace trace);
}
```

Transforms a trace into a structured explanation. Generic default in
memory module; domain-specific implementations override via CDI priority.

### Decorator Priority Chain

```
caller → Tracking(100) → OutcomeWeighting(90) → Reranking(75) → Base Store
```

Each independently activatable via `@IfBuildProperty`. All have blocking +
reactive parity.

**Why this ordering:**
- Tracking (100, outermost) records the fully-processed result — what the
  caller actually receives. Post-weighting, post-reranking.
- Outcome weighting (90) runs after reranking so it doesn't interfere with
  the reranker's pool selection. The reranker gets the full similarity-scored
  pool, produces its best ranking, then confidence modulates final scores.
- Reranking (75, existing) — unchanged.

### Outcome Weighting Decorator (memory module)

`io.casehub.neocortex.memory.cbr.runtime.OutcomeWeightingCbrCaseMemoryStore`

```
@Decorator @Priority(90)
@IfBuildProperty(name = "casehub.cbr.outcome-weighting.enabled", stringValue = "true")
```

Behavior:
1. Delegates `retrieveSimilar` to inner chain
2. For each `ScoredCbrCase`: reads `cbrCase().confidence()`, applies
   `OutcomeWeightingFunction`
3. Null confidence → treat as 1.0 (new cases, no penalty)
4. Re-sorts by weighted score, preserves `featureSimilarities` and `reranked`
5. All other methods pass through

Default `OutcomeWeightingFunction` (`@DefaultBean`):
- Linear interpolation: `score * (1 - α + α * confidence)`
- α from config: `casehub.cbr.outcome-weighting.influence` (default 0.3)
- At α=0: pure similarity (backward compatible). At α=1: full multiplication.

Reactive variant: `ReactiveOutcomeWeightingCbrCaseMemoryStore`

### Tracking Decorator (memory-cbr-tracking module — new)

`io.casehub.neocortex.memory.cbr.tracking.TrackingCbrCaseMemoryStore`

```
@Decorator @Priority(100)
@IfBuildProperty(name = "casehub.cbr.tracking.enabled", stringValue = "true")
```

Behavior:
1. Delegates `retrieveSimilar` to inner chain
2. Calls `CbrRetrievalTracker.record(query, results)` → gets traceId
3. Fires `CbrRetrievalRecorded` CDI event
4. Returns results unchanged (tracking is observation, not mutation)
5. Tracker failure never breaks retrieval (warn + return results)

Reactive variant: `ReactiveTrackingCbrCaseMemoryStore`

### SQLite Tracker (memory-cbr-tracking module)

`SqliteCbrRetrievalTracker` — same pattern as `SqliteRetrievalTracker` in
rag-tracking:
- SQLite + HikariCP (WAL mode)
- Flyway V1 schema: traces table (traceId, caseType, tenantId, queryJson,
  resultsJson, timestamp)
- `CbrRetentionScheduler` — `ScheduledExecutorService` daemon thread,
  `casehub.cbr.tracking.retention.days` (default 90), purge every 24h

Dependencies: sqlite-jdbc, hikaricp, flyway-core.

### ExplanationRenderer Default (memory module)

`io.casehub.neocortex.memory.cbr.runtime.DefaultExplanationRenderer`

```
@DefaultBean @ApplicationScoped
```

Produces structural explanations from trace data:
```
Retrieved 3 cases (mode: HYBRID, caseType: adverse-event).
Top match: caseId=ae-2024-001, score=0.92, confidence=0.85.
Feature breakdown: grade=1.00, eventType=0.95, trialPhase=0.80.
```

No domain knowledge — just field names and scores.

## Module Dependency Summary

```
memory-api          ← new SPIs + value types (zero new deps)
memory              ← outcome weighting decorator + default function
                      + DefaultExplanationRenderer (no new deps)
memory-cbr-tracking ← tracking decorator + SQLite tracker + retention
                      (new module: sqlite-jdbc, hikaricp, flyway-core)
memory-testing      ← InMemoryCbrRetrievalTracker + contract test base
```

## Testing Strategy

### Contract Tests (memory-testing)

`CbrRetrievalTrackerContractTest` — abstract base:
- `record_returnsNonBlankTraceId`
- `record_persistsQueryAndResults`
- `findTraces_byCaseTypeAndTenant`
- `findTraces_timeRangeFiltering`
- `findTraces_emptyWhenNoMatches`
- `findTraces_multipleTraces_orderedByTimestamp`
- `purgeOlderThan_removesOldTraces`
- `purgeOlderThan_preservesRecentTraces`
- `purgeOlderThan_returnsDeletedCount`

`InMemoryCbrRetrievalTracker` — `@Alternative @Priority(1)` for test use.

### Unit Tests

**Outcome weighting:**
- `OutcomeWeightingCbrCaseMemoryStoreTest` — weighting math, null confidence,
  re-sorting, pass-through, custom function injection
- `DefaultOutcomeWeightingFunctionTest` — formula correctness, edge cases
  (confidence 0/1, α 0/1), score range validity

**Tracking:**
- `TrackingCbrCaseMemoryStoreTest` — tracker called correctly, CDI event fired,
  tracker failure is non-fatal, results unchanged

**Explanation:**
- `DefaultExplanationRendererTest` — structure, empty results, missing data

**Reactive parity:** mirror of each blocking test, Uni-wrapped.

**SQLite tracker:**
- `SqliteCbrRetrievalTrackerTest` extends `CbrRetrievalTrackerContractTest` —
  WAL mode, Flyway migration, retention scheduler

### Outcome Weighting Integration

Tested via `OutcomeWeightingCbrCaseMemoryStoreTest` (decorator unit test, not
contract test — the contract test exercises the base store, not the decorator
chain). Tests use a mock delegate and verify weighting behavior in isolation:
- `successfulCaseRanksHigher` — equal similarity, different confidence → order
- `nullConfidence_treatedAsOne` — no penalty for new cases
- `allConfidenceOne_orderUnchanged` — no outcome data → pure similarity
- `influenceZero_noEffect` — α=0 backward compatibility

## Configuration

| Property | Default | Module |
|----------|---------|--------|
| `casehub.cbr.outcome-weighting.enabled` | `false` | memory |
| `casehub.cbr.outcome-weighting.influence` | `0.3` | memory |
| `casehub.cbr.tracking.enabled` | `false` | memory-cbr-tracking |
| `casehub.cbr.tracking.retention.days` | `90` | memory-cbr-tracking |
