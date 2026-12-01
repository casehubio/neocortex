# Transcript Provenance Links Design

**Date:** 2026-12-01
**Status:** Draft
**Tracks:** casehubio/neocortex#761
**Scale:** S | **Complexity:** Med

## Problem

The three-layer memory architecture (neocortex#737) has no backlinks from derived layers to the leaf layer. Memory nodes (observations, reflections, graduated cognitive nodes) don't carry any reference to which transcript ZIP entry produced them. This prevents:

- Reconstructive recall from the leaf layer (walking the condensation chain to source text)
- Audit trail (which raw transcript produced which memory/node)
- Selective re-derivation when compaction parameters change

## Current State

Transcript text is persisted to the corpus ZIP chain via `CorpusStore.write(path, content)`. Each tick's prompt+response is a separate ZIP entry at a path like `ticks/agent-1/tick-42.json`.

Existing provenance mechanisms:

| Mechanism | Layer | What it tracks |
|-----------|-------|---------------|
| `NodeInput.provenance` | MindMap nodes | Which subsystem created the node (e.g., `"conversation-bridge"`) |
| `NodeRef(scheme, id, qualifier)` | MindMap nodes | Structured external references (SubThoughtRef, OverlayRef) |
| `ExperienceAttributeKeys` | Memories | Flat attributes: turn-id, room, subject, etc. |
| `source-memory-id` / `recent-source-memory-ids` | Graduated nodes | Which memory was graduated (node property) |

**Gap:** No link from memories or nodes back to the transcript corpus ZIP coordinate. `turn-id` identifies a conversation turn conceptually but is not a physical location in the ZIP.

## Design

### TranscriptRef — MindMap node reference scheme

New utility class in `mindmap-api`, alongside `SubThoughtRef` and `OverlayRef`:

```java
package io.casehub.neocortex.mindmap;

public final class TranscriptRef {
    public static final String SCHEME = "transcript";

    public static NodeRef of(String entryPath) {
        return new NodeRef(SCHEME, entryPath, null);
    }

    public static NodeRef ofRange(String startPath, String endPath) {
        return new NodeRef(SCHEME, startPath, endPath);
    }

    public static Optional<String> entryPath(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .map(NodeRef::id)
            .findFirst();
    }

    public static Optional<String> endPath(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .filter(r -> r.qualifier() != null)
            .map(NodeRef::qualifier)
            .findFirst();
    }

    public static boolean isRange(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .anyMatch(r -> r.qualifier() != null);
    }

    private TranscriptRef() {}
}
```

**Coordinate format:**
- `scheme` = `"transcript"`
- `id` = ZIP entry path (e.g., `"ticks/agent-1/tick-42.json"`)
- `qualifier` = end path for ranges (null for single-tick references)

This maps directly to `CorpusReader.read(path)` — the entry path is both the reference and the read key.

### ExperienceAttributeKeys — memory attribute keys

Two new constants in `memory-api`:

```java
public static final String TRANSCRIPT_REF = "transcript-ref";
public static final String TRANSCRIPT_REF_END = "transcript-ref-end";
```

**Population contract:** The experience recorder (in agency) passes the transcript ZIP entry path as metadata on `ExperienceEvent`:

```java
ExperienceEvent.observation(agentId, tenantId, description, timestamp)
    .withMetadata(Map.of(
        ExperienceAttributeKeys.TRANSCRIPT_REF, "ticks/agent-1/tick-42.json"
    ))
```

The existing `ExperienceEvents.toMemoryInput()` already merges `event.metadata()` into the memory's attributes map — no code change needed in neocortex for population.

### ConversationBridge — accept transcript ref

Add an optional transcript entry path parameter to `ConversationBridge.process()`. When present, each created node gets a `TranscriptRef` NodeRef:

```java
// In ConversationBridge.process():
if (transcriptRef != null) {
    nodeInput = nodeInput.withRefsToAdd(Set.of(TranscriptRef.of(transcriptRef)));
}
```

The caller (agency) supplies the transcript path. If not supplied, the node is created without a transcript ref (backward compatible).

### ExperienceConsolidationPhase — propagate to graduated nodes

In `graduatedNode()`, after reading the seed memory's attributes:

1. Read `transcript-ref` from the seed memory
2. Read `transcript-ref` and `transcript-ref-end` from all source memories (via `recent-source-memory-ids`)
3. Compute the range: sort source memories by their `timestamp` attribute, take the `transcript-ref` of the earliest and the `transcript-ref` (or `transcript-ref-end` if present) of the latest
4. Add `TranscriptRef.of(start)` or `TranscriptRef.ofRange(start, end)` to the graduated node's refs

If none of the source memories carry a `transcript-ref`, no TranscriptRef is added (backward compatible with memories recorded before this feature).

This follows the existing pattern of copying `source-memory-id` and `recent-source-memory-ids`.

### SubThoughtConsolidationPhase — same propagation

When graduating sub-thoughts to cognitive nodes, propagate the transcript ref from the source memory (resolved via `SubThoughtRef.memoryId()`) as a `TranscriptRef` NodeRef.

## What's NOT in scope

- **Reverse lookup** (find all nodes/memories by transcript path) — requires MindMapQuery extension or a separate index. Follow-up issue.
- **Reconstructive recall** — the actual recall implementation that walks transcript refs to reconstruct context. Phase 4 work.
- **Condensation chain edges** (`condensed-from` edge type) — separate Phase 4 work per the tiered-memory research doc.
- **Persistent entity index** — separate Phase 4 work.
- **Enrichment step fallback** — memories created without refs (biographical import, reflection synthesis) don't originate from transcripts and don't need refs.

## Testing

- **TranscriptRef** — unit tests for `of()`, `ofRange()`, extractors. Same pattern as `SubThoughtRefTest`.
- **ExperienceConsolidationPhase** — extend existing tests to verify transcript-ref propagation from seed memory to graduated node.
- **SubThoughtConsolidationPhase** — same extension.
- **ConversationBridge** — extend existing tests to verify TranscriptRef NodeRef when transcript path supplied.
- **Contract tests** — no new contract tests needed; TranscriptRef uses the existing NodeRef mechanism already covered by `MindMapStoreContractTest`.

## References

- `tiered-memory-architecture-research-2026-10-31.md` — lines 36 (TranscriptRef concept), 128 (transcript persistence status), 130 (condensation chain gap)
- `mindmap-api/SubThoughtRef.java` — template pattern for NodeRef scheme utilities
- `mindmap-api/OverlayRef.java` — same pattern
- `mindmap-api/NodeRef.java` — the reference record
- `memory-api/ExperienceAttributeKeys.java` — existing attribute key constants
- `memory-api/ExperienceEvents.java` — metadata merge in `toMemoryInput()`
- `mindmap-intelligence/ConversationBridge.java` — node creation with provenance
- `mindmap-intelligence/consolidation/ExperienceConsolidationPhase.java` — graduation with source-memory-id propagation
- `2026-06-11-corpus-storage-module-design.md` — CorpusStore/CorpusReader API
- casehubio/neocortex#737 — three-layer memory architecture
