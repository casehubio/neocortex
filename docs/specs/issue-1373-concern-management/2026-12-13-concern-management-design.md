# Concern Management — Design Spec

**Issue:** casehubio/neocortex#1373
**Epic:** #1370 — End-to-end cognitive pipeline cycle (Phase C)
**Depends on:** #1371 (Quality inspection), #1372 (LLM quality remediation)

## Overview

When quality remediation (#1372) produces UNRESOLVABLE or REMOVAL_RECOMMENDED
outcomes, those results are currently transient — they exist only in the
`RemediationReport` returned from the method. This design adds persistent
concern tracking with human review workflow and automated application of
accepted recommendations on subsequent pipeline runs.

**Deviation from issue AC:** Issue #1373 specifies a human-readable file
format (YAML/JSON). After design discussion, MindMap store nodes were chosen
instead — consistent with existing consolidation patterns, queryable,
tenant-scoped. Human review before a dedicated UI is possible via
`MindMapStoreSnapshot` export (the connectome serialiser already produces
JSON). A YAML/JSON export utility can be added later without changing the
core data model.

## Architecture

### Data Model (cognition-api)

All types in `io.casehub.neocortex.cognition.inspection`:

**`Concern`** — immutable record representing a single quality concern:

```java
public record Concern(
    String concernId,
    FindingCategory category,
    ConcernStatus status,
    ConcernRecommendation recommendation,
    String description,
    String question,
    String llmResponse,
    List<String> affectedEntityIds,
    Map<String, String> context,
    Instant createdAtRun,
    Instant lastUpdatedAtRun
) {}
```

**`ConcernStatus`** — enum tracking the lifecycle:

```java
public enum ConcernStatus {
    OPEN,       // written by remediation, awaiting human review
    REVIEWED,   // human has seen it but not decided
    ACCEPTED,   // human approves recommendation — apply on next run
    REJECTED,   // human rejects — suppress in future inspections
    APPLIED     // recommendation has been executed by ConcernApplicationPhase
}
```

`APPLIED` and `REJECTED` are terminal states. `APPLIED` is set by
`ConcernApplicationPhase` after successful execution; `REJECTED` is set
by human review and suppresses future findings.

**`ConcernRecommendation`** — enum for what the system suggests:

```java
public enum ConcernRecommendation {
    REMOVE_NODE,          // noise node or orphan that should be deleted
    KEEP_WITH_CAVEAT,     // entity is valid but needs annotation
    NEEDS_HUMAN_JUDGMENT  // system cannot determine the right action
}
```

**`ConcernIdentity`** — the deduplication/suppression key:

```java
public record ConcernIdentity(
    FindingCategory category,
    SortedSet<String> entityIds,
    int descriptionHash
) {}
```

The `descriptionHash` discriminates between multiple findings of the same
category affecting the same entities (e.g., two KNOWLEDGE_GAP findings
for the same node about different missing attributes).

### Snapshot Types (mindmap-intelligence)

**`ConcernSnapshotConfig`** — configurable versioning depth:

```java
public record ConcernSnapshotConfig(
    ConcernSnapshotDepth depth,
    int maxSnapshotRetention
) {}

public enum ConcernSnapshotDepth {
    FULL,          // snapshot all concern states per run (default)
    CURRENT_ONLY   // only maintain live concern nodes, no history
}
```

Default: `FULL` with `maxSnapshotRetention = 10`. When the number of
snapshot sentinels exceeds the retention limit, the oldest are deleted.

**`ConcernSnapshot`** — record for per-run versioning:

```java
public record ConcernSnapshot(
    String tenantId,
    Instant runTimestamp,
    List<ConcernEntry> entries
) {}

public record ConcernEntry(
    String concernId,
    ConcernStatus status,
    ConcernRecommendation recommendation
) {}
```

### Storage (MindMap Store)

Concerns are stored as nodes in a dedicated subgraph:

- **SubgraphType:** `"concern-registry"` (new constant in `SubgraphTypes`)
- **One subgraph per tenant**, created on first concern write
- Each concern is a `MindMapNode` with properties encoding the record fields
- Node name: `"concern:<concernId>"` for easy identification

Property encoding on concern nodes:

| Property | Value |
|----------|-------|
| `category` | `FindingCategory.name()` |
| `status` | `ConcernStatus.name()` |
| `recommendation` | `ConcernRecommendation.name()` |
| `description` | finding description |
| `question` | the question asked of the LLM |
| `llm-response` | what the LLM said |
| `affected-entity-ids` | comma-separated entity IDs |
| `description-hash` | hash used in identity key |
| `created-at-run` | ISO-8601 timestamp |
| `last-updated-at-run` | ISO-8601 timestamp |
| `applied-at-run` | ISO-8601 timestamp (set when status → APPLIED) |
| `source` | `"quality-remediation"` |

Finding context entries are stored as `ctx-<key>` prefixed properties.

### Versioning Sentinel

When `ConcernSnapshotDepth.FULL` (default), a sentinel node
`_concern-snapshot-<runTimestamp>` is created per run with properties
encoding the state of every concern at that point. This follows the
pattern established by `QualityInspectionPhase`'s sentinel.

Retention: when sentinel count exceeds `maxSnapshotRetention` (default 10),
the oldest sentinels are deleted during the snapshot write.

At `CURRENT_ONLY`, no snapshot sentinels are written — only the live
concern nodes are maintained.

### Concern Identity

A concern is uniquely identified by `(category, sorted entity-ID set,
descriptionHash)`. The `descriptionHash` is `description.hashCode()`.
This key is used for:

1. Deduplication — remediation won't create a second concern for the same
   finding if one already exists (regardless of status)
2. Suppression — rejected concerns suppress matching inspection findings

The `concernId` is derived as a deterministic hash of the identity key.

### Stale Concern Detection

At the start of each pipeline run, `ConcernApplicationPhase` checks
whether each concern's affected entity IDs still exist in the store.
Concerns referencing entities that have been erased or merged are marked
with a `stale` property set to `"true"`. Stale concerns are:

- Skipped during application (even if ACCEPTED)
- Excluded from suppression sets
- Visible in concern queries for human cleanup

This prevents unbounded growth of the concern-registry subgraph and
handles the case where entities are removed by other phases (e.g.,
`MergeDetectionPhase` merging duplicates).

## Phases

### ConcernApplicationPhase (new)

**Priority:** 49 (runs before QualityInspectionPhase at 50)
**Module:** mindmap-intelligence

At the start of `run()`, loads all ACCEPTED concerns into a snapshot
list. This makes the phase safe against concurrent human updates — it
operates on the snapshot, not live store state.

For each non-stale ACCEPTED concern, executes the recommendation:

| Recommendation | Action |
|----------------|--------|
| `REMOVE_NODE` | `store.eraseNode(entityId, tenantId)` for each affected entity. This cascades: edges to/from the node are also deleted, and `ErasureNotificationCaseMemoryStore` events fire. |
| `KEEP_WITH_CAVEAT` | Add `caveat` property to the affected node. Value: `"[category] question"` (e.g., `"[KNOWLEDGE_GAP] What is Darwin's exact birth date?"`) |
| `NEEDS_HUMAN_JUDGMENT` | Skip — this recommendation should not reach ACCEPTED status, but if it does, log a warning and skip. |

After application, transitions the concern: `ACCEPTED → APPLIED`, sets
`applied-at-run` property.

Produces `ConsolidationArtifact.ConcernApplied` artifacts.

### QualityInspectionPhase (modified)

**Suppression check:** At the start of `inspect()`, load all REJECTED
(non-stale) concerns and build a `Set<ConcernIdentity>`. Each detector
method's output is filtered: if a finding's
`(category, affectedEntities, descriptionHash)` matches a rejected
concern, it is dropped.

The suppression set is built once per `inspect()` call, not per detector.

### QualityRemediationPhase (modified)

After classifying outcomes, for each UNRESOLVABLE or REMOVAL_RECOMMENDED
result:

1. Compute the concern identity key (category + entity IDs + description hash)
2. Check if a concern with that key already exists in the store
3. If not, create a new concern node with status OPEN
4. If yes and status is OPEN/REVIEWED, update `last-updated-at-run`
5. If yes and status is ACCEPTED/REJECTED/APPLIED, skip (already decided)

`PARTIALLY_RESOLVED` outcomes do not create concerns — the partial
resolution is treated the same as RESOLVED (some improvement was made).

Determine `ConcernRecommendation` from the `RemediationOutcome`:

| Outcome | Category | Recommendation |
|---------|----------|----------------|
| `REMOVAL_RECOMMENDED` | `NOISE_NODE` | `REMOVE_NODE` |
| `REMOVAL_RECOMMENDED` | `ORPHANED_NODE` | `REMOVE_NODE` |
| `UNRESOLVABLE` | `KNOWLEDGE_GAP` | `KEEP_WITH_CAVEAT` |
| `UNRESOLVABLE` | `UNRESOLVED_CONTRADICTION` | `NEEDS_HUMAN_JUDGMENT` |
| `UNRESOLVABLE` | any other | `NEEDS_HUMAN_JUDGMENT` |

Concern writing is handled by an optional `ConcernWriter` collaborator
injected via constructor. When null (no concern management configured),
remediation behaves as before.

After writing concerns, if `ConcernSnapshotDepth.FULL`, write a snapshot
sentinel (pruning old sentinels beyond retention limit).

Produces `ConsolidationArtifact.ConcernRaised` artifacts (new variant).

### ConsolidationArtifact (extended)

Two new variants in the sealed interface:

```java
record ConcernRaised(String tenantId, int newConcerns, int updatedConcerns,
                     int skippedConcerns, Instant timestamp)
        implements ConsolidationArtifact {}

record ConcernApplied(String tenantId, int applied, int skipped,
                      Instant timestamp)
        implements ConsolidationArtifact {}
```

## Factory Integration

`InceptionConsolidationFactory` gains one new method and extends the
existing `qualityRemediation()` method:

```java
public static ConcernApplicationPhase concernApplication(MindMapStore store) {
    return new ConcernApplicationPhase(store,
        new ConcernSnapshotConfig(ConcernSnapshotDepth.FULL, 10));
}

public static QualityRemediationPhase qualityRemediation(
        QualityInspectionPhase inspection, MindMapStore store,
        MindMapExtractor extractor, ConcernWriter concernWriter) {
    return new QualityRemediationPhase(inspection, store, extractor,
        new QualityRemediationConfig(20, InspectionSeverity.MEDIUM),
        concernWriter);
}
```

The existing no-ConcernWriter overload remains for backward compatibility.

## DarwinGestationTest Integration

The test gains concern-count assertions in its quality snapshot:

```java
record QualitySnapshot(
    // ... existing fields ...
    int openConcernCount,
    int totalConcernCount
) {}
```

Since DarwinGestationTest doesn't run with an LLM (no `MindMapExtractor`),
concerns are seeded programmatically in a dedicated `@Nested` test class:

1. Create concern nodes directly in the concern-registry subgraph
2. Set some to ACCEPTED, some to REJECTED
3. Run ConcernApplicationPhase and verify ACCEPTED concerns are applied
4. Run QualityInspectionPhase and verify REJECTED concerns suppress findings

This tests the concern lifecycle independently of LLM remediation.

Gate: in the full pipeline test, total concern count should stay bounded
(not grow unboundedly across consolidation passes).

## Configuration

**`ConcernSnapshotConfig`** — injectable (in mindmap-intelligence), with defaults:

| Property | Default | Description |
|----------|---------|-------------|
| `depth` | `FULL` | Snapshot depth per pipeline run |
| `maxSnapshotRetention` | `10` | Max snapshot sentinels to keep |

**No new Quarkus config properties** — the config record is injected
via CDI `Instance<>` with a programmatic default fallback, matching
the pattern used by `QualityRemediationConfig`.

## Phase Ordering

Updated consolidation priority chain:

| Priority | Phase |
|----------|-------|
| 49 | **ConcernApplicationPhase** (new) |
| 50 | QualityInspectionPhase (modified — suppression) |
| 51 | QualityRemediationPhase (modified — concern writing) |

ConcernApplicationPhase runs first so that accepted recommendations are
applied before inspection runs — inspection then sees the cleaned-up
graph, not the pre-application state.

## Human Review Workflow

1. Pipeline runs → remediation writes OPEN concerns as nodes
2. Human queries concern nodes (via MindMap store API, connectome export,
   or future review UI)
3. Human updates status to ACCEPTED or REJECTED
4. Next pipeline run:
   - ConcernApplicationPhase snapshots ACCEPTED concerns, then applies
   - QualityInspectionPhase suppresses REJECTED findings

The status update is a simple `store.updateNode()` call with a property
change. No special API needed — consumers use the existing MindMap store
interface. Human updates should not occur during pipeline execution;
ConcernApplicationPhase's snapshot-at-start pattern provides safety if
they do.

## Scope Boundaries

**In scope:**
- Concern data model (records, enums) in cognition-api
- ConcernSnapshotConfig/Depth in mindmap-intelligence
- ConcernApplicationPhase
- ConcernWriter collaborator for QualityRemediationPhase
- QualityInspectionPhase suppression
- ConsolidationArtifact extensions
- Factory methods
- Stale concern detection
- Snapshot retention pruning
- DarwinGestationTest concern gate (programmatic seeding)
- Configurable snapshot depth

**Out of scope:**
- Review UI (future issue)
- Concern file export to YAML/JSON (can be added later as a utility)
- Concern-based re-ingestion triggers (#1374)

## References

- `cognition-api/src/main/java/io/casehub/neocortex/cognition/inspection/` — inspection data model
- `QualityInspectionPhase.java` — sentinel node pattern, finding detection
- `QualityRemediationPhase.java` — outcome classification, concern source
- `SubgraphTypes.java` — existing subgraph type constants
- `InceptionConsolidationFactory.java` — phase construction patterns
- `DarwinGestationTest.java` — gestation test harness
- `ConsolidationArtifact.java` — sealed interface for phase outputs
- `MindMapStore.eraseNode()` — cascading node removal API
- Issue #1370 — epic: end-to-end cognitive pipeline cycle
- Memory [[pipeline-cycle-vision]] — cycle architecture context
