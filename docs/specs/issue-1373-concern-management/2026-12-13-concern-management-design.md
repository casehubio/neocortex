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
    REJECTED    // human rejects — suppress in future inspections
}
```

**`ConcernRecommendation`** — enum for what the system suggests:

```java
public enum ConcernRecommendation {
    REMOVE_NODE,       // noise node or orphan that should be deleted
    MERGE_NODES,       // duplicate entities that should be merged
    KEEP_WITH_CAVEAT,  // entity is valid but needs annotation
    NEEDS_HUMAN_JUDGMENT  // system cannot determine the right action
}
```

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

**`ConcernSnapshotConfig`** — configurable versioning depth:

```java
public record ConcernSnapshotConfig(
    ConcernSnapshotDepth depth
) {}

public enum ConcernSnapshotDepth {
    FULL,          // snapshot all concern states per run (default)
    CURRENT_ONLY   // only maintain live concern nodes, no history
}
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
| `created-at-run` | ISO-8601 timestamp |
| `last-updated-at-run` | ISO-8601 timestamp |
| `source` | `"quality-remediation"` |

Finding context entries are stored as `ctx-<key>` prefixed properties.

### Versioning Sentinel

When `ConcernSnapshotDepth.FULL` (default), a sentinel node
`_concern-snapshot-<runTimestamp>` is created per run with properties
encoding the state of every concern at that point. This follows the
pattern established by `QualityInspectionPhase`'s sentinel.

At `CURRENT_ONLY`, no snapshot sentinels are written — only the live
concern nodes are maintained.

### Concern Identity

A concern is uniquely identified by `(category, sorted entity-ID set)`.
This key is used for:

1. Deduplication — remediation won't create a second concern for the same
   finding if one already exists (regardless of status)
2. Suppression — rejected concerns suppress matching inspection findings

The `concernId` is derived as a deterministic hash of the identity key.

## Phases

### ConcernApplicationPhase (new)

**Priority:** 49 (runs before QualityInspectionPhase at 50)
**Module:** mindmap-intelligence

Reads all ACCEPTED concerns from the concern-registry subgraph and
executes their recommendations:

| Recommendation | Action |
|----------------|--------|
| `REMOVE_NODE` | `store.deleteNode(entityId, tenantId)` for each affected entity |
| `MERGE_NODES` | Merge two entities (keep first, remove second, transfer edges). Only valid when `affectedEntityIds` has exactly 2 entries. |
| `KEEP_WITH_CAVEAT` | Add `caveat` property to the affected node |
| `NEEDS_HUMAN_JUDGMENT` | No-op — this status shouldn't reach ACCEPTED, but if it does, skip |

After application, the concern's status is updated to a terminal state
and the node is annotated with `applied-at-run`.

Produces `ConsolidationArtifact.ConcernApplied` artifacts.

### QualityInspectionPhase (modified)

**Suppression check:** Before emitting findings, load all REJECTED
concerns and build a `Set<ConcernIdentity>` where `ConcernIdentity` is
`(FindingCategory, SortedSet<String> entityIds)`. Each detector method's
output is filtered: if a finding's `(category, affectedEntities)` matches
a rejected concern, it is dropped.

The suppression set is built once per `inspect()` call, not per detector.

### QualityRemediationPhase (modified)

After classifying outcomes, for each UNRESOLVABLE or REMOVAL_RECOMMENDED
result:

1. Compute the concern identity key
2. Check if a concern with that key already exists in the store
3. If not, create a new concern node with status OPEN
4. If yes and status is OPEN/REVIEWED, update `last-updated-at-run`
5. If yes and status is ACCEPTED/REJECTED, skip (already decided)

Determine `ConcernRecommendation` from the `RemediationOutcome`:

| Outcome | Category | Recommendation |
|---------|----------|----------------|
| `REMOVAL_RECOMMENDED` | `NOISE_NODE` | `REMOVE_NODE` |
| `REMOVAL_RECOMMENDED` | `ORPHANED_NODE` | `REMOVE_NODE` |
| `UNRESOLVABLE` | `KNOWLEDGE_GAP` | `KEEP_WITH_CAVEAT` |
| `UNRESOLVABLE` | `UNRESOLVED_CONTRADICTION` | `NEEDS_HUMAN_JUDGMENT` |
| `UNRESOLVABLE` | any other | `NEEDS_HUMAN_JUDGMENT` |

After writing concerns, if `ConcernSnapshotDepth.FULL`, write a snapshot
sentinel.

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

`InceptionConsolidationFactory` gains two new methods:

```java
public static ConcernApplicationPhase concernApplication(MindMapStore store) {
    return new ConcernApplicationPhase(store,
        new ConcernSnapshotConfig(ConcernSnapshotDepth.FULL));
}

public static void writeConcerns(QualityRemediationPhase remediation,
                                  MindMapStore store,
                                  ConcernSnapshotConfig config) {
    // Wire concern writing into remediation
}
```

The concern-writing logic is integrated into `QualityRemediationPhase`
via constructor injection of an optional `ConcernWriter` collaborator.

## DarwinGestationTest Integration

The test gains concern-count assertions in its quality snapshot:

```java
record QualitySnapshot(
    // ... existing fields ...
    int openConcernCount,
    int totalConcernCount
) {}
```

Gate: total concern count should stay bounded (not grow unboundedly
across consolidation passes).

## Configuration

**`ConcernSnapshotConfig`** — injectable, with defaults:

| Property | Default | Description |
|----------|---------|-------------|
| `depth` | `FULL` | Snapshot depth per pipeline run |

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
2. Human queries concern nodes (via MindMap store API or future review UI)
3. Human updates status to ACCEPTED or REJECTED
4. Next pipeline run:
   - ConcernApplicationPhase applies ACCEPTED recommendations
   - QualityInspectionPhase suppresses REJECTED findings

The status update is a simple `store.updateNode()` call with a property
change. No special API needed — consumers use the existing MindMap store
interface.

## Scope Boundaries

**In scope:**
- Concern data model (records, enums)
- ConcernApplicationPhase
- QualityInspectionPhase suppression
- QualityRemediationPhase concern writing
- ConsolidationArtifact extensions
- Factory methods
- DarwinGestationTest concern gate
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
- Issue #1370 — epic: end-to-end cognitive pipeline cycle
- Memory [[pipeline-cycle-vision]] — cycle architecture context
