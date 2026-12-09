# Inception Quality Review Pipeline

**Issue:** casehubio/neocortex#1342
**Date:** 2026-12-09
**Status:** Draft

## Overview

A dimensional LLM review pipeline that validates and improves engrams by
importing them into in-memory stores, reviewing the resulting cognitive
state across 8 dimensions plus cross-cutting analysis, and feeding
improvements back to the engram. The import is a dry-run simulation —
the engram is the portable artifact, the connectome is produced from the
final quality-gated engram.

## Architecture

```
engram.json
    │
    ▼
┌─────────────────────────────────────────────────┐
│ InceptionReviewPipeline                         │
│                                                 │
│  1. Import (InceptionPipeline.incept)            │
│     engram → in-memory stores + consolidation   │
│                                                 │
│  2. Review (8 dimensions + cross-cutting)       │
│     stores → ReviewDocument → LLM → Findings    │
│                                                 │
│  3. Grade (per-dimension + composite gate)       │
│     Findings → DimensionGrade[] → GateResult    │
│                                                 │
│  4. Improve (if gate fails, max 2 iterations)   │
│     Findings + engram → LLM → patches → engram' │
│                                                 │
│  5. Re-import + re-review (loop to step 1)      │
│                                                 │
│  6. Output                                      │
│     ├── improved engram.json                     │
│     ├── quality report (per-dimension grades)    │
│     └── connectome-0 (from final passing engram) │
└─────────────────────────────────────────────────┘
```

## Module Placement

| Component | Module | Rationale |
|-----------|--------|-----------|
| `InceptionReviewPipeline` | `cognition` (`world/review/`) | Next to InceptionPipeline; needs SessionPipeline for LLM |
| `ReviewDimension` SPI + implementations | `cognition` (`world/review/dimensions/`) | Per-dimension store queries + prompt building |
| `EngramSerializer` | `memory-seeding` (`engram/`) | Inverse of EngramImporter; same store interfaces |
| Review types (`Finding`, `DimensionGrade`, `QualityReport`) | `cognition` (`world/review/`) | Pipeline-internal types |

## Review Dimensions

Each dimension is a `ReviewDimension` implementation with three responsibilities:
1. **Extract** — query stores to build a `ReviewDocument` (structured text the LLM reasons about)
2. **Prompt** — dimension-specific system prompt defining what to look for
3. **Parse** — convert LLM response into typed `Finding` records

### Dimension Table

| # | Dimension | Store source | What it checks |
|---|-----------|-------------|----------------|
| 1 | `GraphStructureDimension` | MindMapStore | Orphan nodes, isolated subgraphs, missing bridges between entity types, subgraph completeness (all 10+ types represented) |
| 2 | `EntityRichnessDimension` | MindMapStore | Thin entities (few edges, sparse properties, missing traits), underdeveloped persons/places/concepts relative to their role in the subject's life |
| 3 | `MemoryCoverageDimension` | CaseMemoryStore | Key entities without experience memories, domains with thin representation (experience, relationship, reflection), formative memories present, memory-to-entity coverage ratio |
| 4 | `CapsCoherenceDimension` | CapsEngine + CognitiveDefaults | CAPS weights align with disposition profile, attractors match personality, disposition→CAPS derivation produced sensible weights |
| 5 | `AffectTrajectoryDimension` | CaseMemoryStore (affect + experience) | PAD trajectory plausible given life events, no sudden unexplained jumps, no contradictory affect near related events |
| 6 | `GoalStructureDimension` | MindMapStore (GOAL subgraph) | Goals connected to entities, decomposition hierarchy present, enables/blocks edges, horizons set, goal vocabulary used |
| 7 | `RelationshipWebDimension` | CaseMemoryStore (relationship domain) | Relationship memories exist for key entities, quality signals present, trust/familiarity plausible given interactions |
| 8 | `TemporalCoherenceDimension` | MindMapStore (lifecycle properties) | Lifecycle dates consistent, validFrom/validUntil logical, event ordering doesn't contradict, temporal coverage spans the subject's life |

### Cross-Cutting Pass

A single `CrossCuttingDimension` receives summaries from all 8 dimension
reviews and checks inter-dimension consistency:

- **CAPS ↔ Affect:** Do behavioural attractors match the emotional history?
- **Goals ↔ Personality:** Do motivational drives align with disposition?
- **Relationships ↔ Affect:** Do relational patterns correlate with emotional patterns?
- **Memory ↔ Graph:** Are rich graph regions backed by memories and vice versa?

Cross-cutting findings that surface contradictions are CRITICAL by default.

## Types

### StoreContext

Wraps store references to keep the ReviewDimension SPI narrow.

```java
public record StoreContext(
    MindMapStore mindMap,
    CaseMemoryStore memory,
    CapsEngine caps,
    CognitiveDefaultsRegistry defaults,
    String tenantId
) {}
```

### ReviewDimension SPI

```java
public interface ReviewDimension {
    String name();
    ReviewDocument extract(StoreContext ctx);
    String systemPrompt();
    List<Finding> parse(String llmResponse);
}
```

### ReviewDocument

Structured text representation of store state for a single dimension.
Built by each dimension's `extract()` method. Passed to the LLM as user
content alongside the dimension's system prompt.

```java
public record ReviewDocument(String dimensionName, String content) {}
```

### Finding

```java
public record Finding(
    String dimension,
    Severity severity,
    String description,
    List<String> affectedEntities,
    @Nullable String suggestedFix
) {}

public enum Severity { CRITICAL, WEAK, MINOR, INFO }
```

### DimensionGrade

```java
public record DimensionGrade(
    String dimension,
    Grade grade,
    List<Finding> findings,
    String summary
) {}

public enum Grade { STRONG, ADEQUATE, WEAK, CRITICAL }
```

Grade derivation from findings:
- Any CRITICAL finding → CRITICAL
- 2+ WEAK findings → WEAK
- Only MINOR/INFO → ADEQUATE or STRONG (based on overall coverage)

### QualityReport

```java
public record QualityReport(
    List<DimensionGrade> dimensions,
    DimensionGrade crossCutting,
    GateResult gate,
    int iteration,
    String subjectName
) {}

public record GateResult(boolean passed, String reason) {}
```

**Gate passes when:** no dimension is CRITICAL and at most 1 is WEAK.

### InceptionReviewResult

```java
public record InceptionReviewResult(
    QualityReport finalReport,
    @Nullable Connectome connectome,  // null if gate never passed
    int iterationsRun,
    List<QualityReport> iterationHistory
) {}
```

## EngramSerializer

Inverse of `EngramImporter`. Lives in `memory-seeding/engram/`.

```java
public final class EngramSerializer {
    public static String serialize(MindMapStore mindMap, CaseMemoryStore memory,
                                    CapsEngine caps, CognitiveDefaultsRegistry defaults,
                                    String tenantId, String subjectName);
}
```

Produces the same JSON structure `EngramImporter` consumes:
- `nodes` — from MindMapStore: all nodes with properties, PAD, traits, lifecycle, refs
- `edges` — from MindMapStore: all edges with types and properties
- `memories` — from CaseMemoryStore: all memories with attributes mapped to engram fields
- `entity_enrichments` — from MindMapStore node properties + CapsEngine state
- `personality_profile` — from CognitiveDefaultsRegistry or MindMapStore personality properties
- `trajectories` — from CaseMemoryStore domain=trajectory

The serializer reads the same stores the importer writes, producing a
round-trippable engram. This enables the improvement loop: review finds
issues → improvement pass patches the engram → re-import from the patched
engram.

## Improvement Pass

When the quality gate fails, an improvement LLM pass runs:

1. Collect all findings with severity ≥ WEAK across all dimensions
2. Send to improvement LLM with the original engram and the findings
3. LLM produces JSON patches — additions, modifications, removals to
   engram sections (nodes, edges, memories, enrichments)
4. Apply patches programmatically, validate structural integrity
5. The patched engram becomes input for the next iteration

The improvement prompt includes:
- All findings organized by dimension with affected entities
- The relevant engram sections for each finding (not the full engram —
  context windowing by finding to avoid exceeding LLM context limits)
- Specific instructions: "produce corrections for each finding as a
  JSON object with the same top-level keys as the engram"

For large engrams (200+ nodes), the improvement pass runs per-dimension
rather than all-at-once, sending only the engram sections relevant to
that dimension's findings.

A `EngramPatcher` utility merges the LLM's corrections into the original
engram, handling additions, updates, and removals. Source-only fields
(source_passages, justification, extraction metadata) are preserved
from the original engram — the serializer cannot reconstruct them from
stores, and they should not be lost during the improvement loop.

## Pipeline Orchestration

```java
public final class InceptionReviewPipeline {

    private static final int MAX_ITERATIONS = 2;

    private final InceptionPipeline inception;
    private final List<ReviewDimension> dimensions;
    private final CrossCuttingDimension crossCutting;
    private final SessionPipeline sessionPipeline;

    // Builder pattern (same style as InceptionPipeline)

    public InceptionReviewResult review(InputStream engram, ImportConfig config);
}
```

The `review()` method:
1. Import engram via `InceptionPipeline.incept()`
2. Run each `ReviewDimension.extract()` → `ReviewDocument`
3. For each document, call LLM via `SessionPipeline` → parse → `Finding` list
4. Run `CrossCuttingDimension` with all dimension summaries
5. Grade each dimension → `DimensionGrade`
6. Evaluate gate
7. If gate fails and iterations < MAX_ITERATIONS:
   - Serialize stores to engram via `EngramSerializer`
   - Run improvement LLM pass → patches
   - Apply patches → improved engram
   - Loop to step 1
8. If gate passes:
   - The final `InceptionResult.connectome()` is the production connectome
   - Serialize the final store state as the improved engram
9. Return `InceptionReviewResult`

## LLM Integration

Uses `SessionPipeline` from `casehub-platform-agent-api`, same pattern as
`LlmAppraisalStrategy`, `LlmSituationClassifier`, and other LLM-backed
components in the cognition module.

Each dimension's LLM call:
- System prompt: dimension-specific review instructions
- User message: the `ReviewDocument.content()`
- Response format: structured JSON with findings array

The improvement pass LLM call:
- System prompt: improvement instructions
- User message: original engram + all findings
- Response format: JSON object with corrected engram sections

For testing: dimensions can be tested with mock SessionPipeline responses.
The pipeline can be tested end-to-end with deterministic LLM stubs.

Constructor injection (plain Java, no CDI) — same as InceptionPipeline.
A CDI producer can wire it in Quarkus contexts.

## Testing Strategy

| Test | What it verifies |
|------|-----------------|
| `ReviewDimensionTest` (per dimension) | `extract()` builds correct ReviewDocument from store state |
| `FindingParseTest` | LLM response JSON → Finding records |
| `GradeDerivationTest` | Findings → DimensionGrade mapping |
| `GateEvaluationTest` | Composite gate logic (CRITICAL blocks, WEAK threshold) |
| `EngramSerializerTest` | Store → engram round-trip (import then serialize produces equivalent engram) |
| `EngramPatcherTest` | Patch application + structural validation |
| `InceptionReviewPipelineTest` | End-to-end with minimal engram + mock SessionPipeline |
| `DarwinReviewIntegrationTest` | Full Darwin engram review (requires real SessionPipeline or recorded responses) |

## References

- `cognition/src/main/java/.../world/InceptionPipeline.java` — composition root for inception
- `memory-seeding/src/main/java/.../engram/EngramImporter.java` — 12-phase import pipeline
- `biographies/docs/biography-authoring.md` — existing AAJ pattern for source text
- `biographies/scripts/quality_gate.py` — mechanical quality checks on engram JSON
- `biographies/scripts/dimensional_richness.py` — 15-dimension richness scoring
- `cognition/src/main/java/.../appraisal/LlmAppraisalStrategy.java` — SessionPipeline LLM call pattern
- `specs/issue-1342-aaj-quality-review/decisions.md` — 6 design decisions
