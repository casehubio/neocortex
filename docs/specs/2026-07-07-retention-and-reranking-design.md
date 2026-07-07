# Retrieval Tracking Retention + Cross-Encoder Reranking Design

**Issues:** #110 (retention), #121 (reranking)
**Date:** 2026-07-07
**Status:** Approved

---

## 1. Module Rename: `rag-crag/` → `rag-crossencoder/`

### Rationale

Both corrective RAG (CRAG) and the new reranking decorator depend on `inference-tasks`
for `CrossEncoderReranker`. The module boundary should align with the dependency boundary:
one optional dependency = one module. Two features within that module, each independently
activated via `@IfBuildProperty`.

Keeping them in separate modules (`rag-crag/` + `rag-reranking/`) would create two modules
with identical `inference-tasks` dependency and lose the opportunity for score propagation
(eliminating double cross-encoder inference when both are enabled).

### Changes

| Before | After |
|--------|-------|
| Module dir: `rag-crag/` | `rag-crossencoder/` |
| ArtifactId: `casehub-neocortex-rag-crag` | `casehub-neocortex-rag-crossencoder` |
| Package root: `io.casehub.neocortex.rag.crag` | `io.casehub.neocortex.rag.crossencoder` |

Sub-package layout within the renamed module:

```
io.casehub.neocortex.rag.crossencoder
├── CrossEncoderBeanProducer          (renamed from CragBeanProducer, shared)
├── corrective/
│   ├── CorrectiveCaseRetriever       (@Decorator @Priority(100))
│   ├── ReactiveCorrectiveCaseRetriever
│   ├── CrossEncoderRelevanceEvaluator
│   ├── CragEvaluationLogic
│   └── CragConfig                    (prefix stays casehub.rag.crag)
└── reranking/
    ├── RerankingCaseRetriever        (@Decorator @Priority(75))
    ├── ReactiveRerankingCaseRetriever
    ├── RerankingLogic
    └── RerankingConfig               (prefix: casehub.rag.reranking)
```

Config property prefixes do NOT change — `casehub.rag.crag.*` stays the same for
existing CRAG properties. No config breaking change.

### Propagation scope

The `rag-crag` artifactId is referenced only within this repo:
- Parent `pom.xml` module list
- Example modules (if any)
- `CLAUDE.md` module table
- `ARC42STORIES.MD` references

No cross-repo consumers (Hortora/engine consumes `rag-api`, `rag`, `rag-testing` — not `rag-crag`).

---

## 2. RerankingCaseRetriever — Cross-Encoder Reranking Decorator

### Decorator Chain

```
Client → Tracking(50) → Reranking(75) → CRAG(100) → Expansion(200) → HybridCaseRetriever
```

Priority 75 places reranking between Tracking (outermost, records what the caller sees)
and CRAG (quality-gates the candidate pool). The reranker overfetches from CRAG, then
sorts survivors by cross-encoder score and truncates to the caller's limit.

### Blocking Variant

```java
@Decorator
@Priority(75)
@Unremovable
@IfBuildProperty(name = "casehub.rag.reranking.enabled", stringValue = "true")
public class RerankingCaseRetriever implements CaseRetriever {

    private final CaseRetriever delegate;
    private final CrossEncoderReranker reranker;
    private final RerankingConfig config;

    @Inject
    RerankingCaseRetriever(@Delegate @Any CaseRetriever delegate,
                           CrossEncoderReranker reranker,
                           RerankingConfig config) {
        this.delegate = delegate;
        this.reranker = reranker;
        this.config = config;
    }

    @Override
    public List<RetrievedChunk> retrieve(RetrievalQuery query, CorpusRef corpus,
                                          int maxResults, PayloadFilter filter) {
        int fetchSize = Math.max(maxResults, config.rerankPoolSize());
        List<RetrievedChunk> candidates = delegate.retrieve(query, corpus, fetchSize, filter);
        if (RerankingLogic.isAlreadyReranked(candidates)) {
            return candidates.subList(0, Math.min(candidates.size(), maxResults));
        }
        return RerankingLogic.rerank(reranker, query.text(), candidates, maxResults);
    }
}
```

### Reactive Variant

`ReactiveRerankingCaseRetriever implements ReactiveCaseRetriever`. Cross-encoder call
runs on `Infrastructure.getDefaultWorkerPool()` (follows CRAG's reactive pattern).

### Overfetch Strategy

`max(limit, rerankPoolSize)` — not `limit × multiplier`. Prevents compound overfetch
when callers (e.g. adaptive search) already pass inflated limits.

| Caller | Limit passed | Reranker fetches | Compound? |
|--------|-------------|-----------------|-----------|
| Direct search (limit=16) | 16 | max(16, 30) = 30 | No |
| Adaptive (limit=32) | 32 | max(32, 30) = 32 | No |
| Small request (limit=5) | 5 | max(5, 30) = 30 | No |

### Configuration

```java
@ConfigMapping(prefix = "casehub.rag.reranking")
public interface RerankingConfig {
    @WithDefault("false")
    boolean enabled();

    @WithDefault("30")
    int rerankPoolSize();
}
```

### RerankingLogic — Static Utility

| Method | Purpose |
|--------|---------|
| `rerank(reranker, queryText, chunks, maxResults)` | Checks for pre-computed scores, falls back to cross-encoder, sorts, truncates |
| `hasPrecomputedScores(chunks)` | Checks metadata for `_crossEncoderScore` key |
| `attachScores(chunks, scores)` | Writes cross-encoder scores to chunk metadata |
| `isAlreadyReranked(chunks)` | Duplicate-application guard |
| `stamp(chunks)` | Marks chunks to prevent double-application through bridge |

### Score Propagation

When CRAG scores chunks via `CrossEncoderRelevanceEvaluator`, it calls
`RerankingLogic.attachScores()` to store scores in `RetrievedChunk.metadata`
under key `_crossEncoderScore`. When the reranker runs outside CRAG in the
decorator chain, it reads these scores instead of re-invoking the cross-encoder.

This eliminates double cross-encoder inference when both features are enabled.
Both classes share the metadata key constant directly within the same module.

When reranking runs WITHOUT CRAG (CRAG disabled, reranking enabled), no
pre-computed scores exist. The reranker runs the cross-encoder itself.

### CrossEncoderBeanProducer

Replaces `CragBeanProducer`. Produces `RelevanceEvaluator` for CRAG (unchanged).
Validates `CrossEncoderReranker` bean availability. Always active when the module
is on the classpath (no `@IfBuildProperty` gate — CDI `@IfBuildProperty` doesn't
support OR-gating). Uses `Instance<CrossEncoderReranker>` for graceful error if
no reranker bean is configured.

The `CrossEncoderReranker` bean is produced by the consuming app:
```java
@Produces @ApplicationScoped
CrossEncoderReranker reranker(@Inference("reranker") InferenceModel model) {
    return new CrossEncoderReranker(model);
}
```

---

## 3. Retrieval Tracking Data Retention (#110)

### SPI Change

Add to `RetrievalTracker`:
```java
int purgeOlderThan(Instant cutoff);
```

Add to `ReactiveRetrievalTracker`:
```java
Uni<Integer> purgeOlderThan(Instant cutoff);
```

Returns count of deleted retrieval records (parent rows only, not child rows)
for observability. Every implementation must support it.

### SqliteRetrievalTracker Implementation

Cascade delete in code — SQLite foreign keys lack CASCADE and can't be ALTERed.
Single transaction, children first:

```sql
DELETE FROM retrieval_feedback WHERE retrieval_id IN
    (SELECT retrieval_id FROM retrieval_records WHERE timestamp < ?);
DELETE FROM retrieved_documents WHERE retrieval_id IN
    (SELECT retrieval_id FROM retrieval_records WHERE timestamp < ?);
DELETE FROM retrieval_records WHERE timestamp < ?;
```

The existing index `idx_records_corpus_ts ON (tenant_id, corpus_name, timestamp)`
covers the `timestamp < ?` predicate. No Flyway migration needed.

### InMemoryRetrievalTracker Implementation

Filter the `records` list and `feedbackIndex` map by timestamp.

### BlockingToReactiveRetrievalTracker Bridge

```java
@Override
public Uni<Integer> purgeOlderThan(Instant cutoff) {
    return Uni.createFrom().item(() -> delegate.purgeOlderThan(cutoff))
        .runSubscriptionOn(Infrastructure.getDefaultWorkerPool());
}
```

### Contract Tests

Add to `RetrievalTrackerContractTest`:

| Test | Asserts |
|------|---------|
| `purge_deletesOldRecordsAndChildren` | Record before cutoff is purged with its documents and feedback |
| `purge_preservesRecentRecords` | Record after cutoff survives |
| `purge_returnsDeletedCount` | Return value matches deleted record count |
| `purge_emptyWhenNothingOld` | Returns 0 when nothing to purge |

### RetentionScheduler

`@ApplicationScoped` in `rag-tracking/`. Uses `ScheduledExecutorService` (pure Java,
avoids `quarkus-scheduler` extension dep — `rag-tracking/` is a library JAR per
`library-jar-annotation-only-deps` protocol).

```java
@ApplicationScoped
@IfBuildProperty(name = "casehub.rag.tracking.enabled", stringValue = "true")
public class RetentionScheduler {
    @Inject RetrievalTracker tracker;

    @ConfigProperty(name = "casehub.rag.tracking.retention.days", defaultValue = "90")
    int retentionDays;

    private ScheduledExecutorService executor;

    @PostConstruct void start() {
        if (retentionDays <= 0) return;
        executor = Executors.newSingleThreadScheduledExecutor();
        executor.scheduleAtFixedRate(this::purge, 1, 24, TimeUnit.HOURS);
    }

    @PreDestroy void stop() {
        if (executor != null) executor.shutdownNow();
    }

    void purge() {
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int deleted = tracker.purgeOlderThan(cutoff);
        // log result
    }
}
```

Configuration: `casehub.rag.tracking.retention.days=90` (default).
Set ≤0 to disable automatic purging. First purge 1 hour after startup,
then every 24 hours.

---

## 4. CLAUDE.md Updates

After implementation:
- Module table: remove `rag-crag`, add `rag-crossencoder` with both features
- Module description for `rag-tracking`: add retention scheduler
- `RetrievalTracker` SPI description: add `purgeOlderThan`
- Maven coordinates table: rename artifact

---

## 5. Files Changed Summary

### New files
- `rag-crossencoder/src/.../reranking/RerankingCaseRetriever.java`
- `rag-crossencoder/src/.../reranking/ReactiveRerankingCaseRetriever.java`
- `rag-crossencoder/src/.../reranking/RerankingLogic.java`
- `rag-crossencoder/src/.../reranking/RerankingConfig.java`
- `rag-crossencoder/src/test/.../reranking/RerankingCaseRetrieverTest.java`
- `rag-crossencoder/src/test/.../reranking/ReactiveRerankingCaseRetrieverTest.java`
- `rag-crossencoder/src/test/.../reranking/RerankingLogicTest.java`
- `rag-tracking/src/.../RetentionScheduler.java`
- `rag-tracking/src/test/.../RetentionSchedulerTest.java`

### Renamed/moved files (module rename)
- All files in `rag-crag/` → `rag-crossencoder/` with package change

### Modified files
- `rag-api/.../RetrievalTracker.java` — add `purgeOlderThan`
- `rag-api/.../ReactiveRetrievalTracker.java` — add `purgeOlderThan`
- `rag-tracking/.../SqliteRetrievalTracker.java` — implement `purgeOlderThan`
- `rag-tracking/.../BlockingToReactiveRetrievalTracker.java` — bridge `purgeOlderThan`
- `rag-testing/.../InMemoryRetrievalTracker.java` — implement `purgeOlderThan`
- `rag-testing/.../RetrievalTrackerContractTest.java` — add purge tests
- `rag-crossencoder/.../corrective/CragEvaluationLogic.java` — call `RerankingLogic.attachScores()` after scoring
- `rag-crossencoder/.../CrossEncoderBeanProducer.java` — renamed from CragBeanProducer, gate on either feature
- `pom.xml` (parent) — rename module entry
- `CLAUDE.md` — module table, maven coordinates, descriptions
