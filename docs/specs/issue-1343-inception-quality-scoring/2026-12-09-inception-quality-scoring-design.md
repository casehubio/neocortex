# Inception Quality Scoring + Cross-Subject Comparison

**Issue:** casehubio/neocortex#1343
**Date:** 2026-12-09
**Parent:** #1338 (Inception pipeline epic)

## Overview

Mechanical quality scorer for inception connectomes — the Java equivalent
of `dimensional_richness.py` operating on live store instances after
inception. Scores 15 cognitive richness dimensions as RICH/ADEQUATE/THIN/NONE,
produces structured reports per subject, and supports cross-subject
comparison across all 14 biographies.

## Context

Three quality tools exist in the inception pipeline:

| Tool | Stage | Input | Method |
|------|-------|-------|--------|
| `dimensional_richness.py` | Pre-import | engram.json | Mechanical (Python) |
| **This scorer** | Post-import | Live stores | Mechanical (Java) |
| `InceptionReviewPipeline` | Post-import | Live stores | LLM-driven (Java) |

The Python scorer and this scorer measure the same thing — data population
completeness — at different stages. The Python scorer reads flat JSON;
this scorer queries the stores that the engram was imported into. The AAJ
review pipeline (#1342) is complementary: it uses LLM reasoning to assess
structural quality, coherence, and plausibility.

## Module Placement

`cognition/src/main/java/io/casehub/neocortex/cognition/world/scoring/`

Alongside `InceptionPipeline` and `InceptionReviewPipeline` in the
`cognition` module. Same store dependencies (MindMapStore, CaseMemoryStore,
CapsEngine). Keeps the inception lifecycle together: incept → score → review.

## API

### RichnessGrade

```java
public enum RichnessGrade {
    RICH, ADEQUATE, THIN, NONE
}
```

Four-tier grading shared with the Python scorer (`dimensional_richness.py`).
NONE distinguishes "zero data" from "sparse data" — tells you whether to
improve extraction or add it from scratch.

### ConnectomeDimension

```java
@FunctionalInterface
public interface ConnectomeDimension {
    DimensionScore score(StoreContext ctx);
}
```

Each implementation queries stores to count evidence for one cognitive
dimension. Reuses `StoreContext` from `cognition/world/review/`.

### DimensionScore

```java
public record DimensionScore(
    String dimension,
    RichnessGrade grade,
    int evidenceCount,
    int totalApplicable,
    double coveragePct,
    String detail
) {}
```

Same shape as Python's `DimensionScore` dataclass.

### ConnectomeReport

```java
public record ConnectomeReport(
    String subject,
    int totalMemories,
    int totalNodes,
    int totalEdges,
    List<DimensionScore> dimensions,
    ReportSummary summary
) {}

public record ReportSummary(
    int rich, int adequate, int thin, int none, int total
) {}
```

### ConnectomeScorer

```java
public final class ConnectomeScorer {

    private static final List<ConnectomeDimension> DIMENSIONS = List.of(
        new AffectDimension(),
        new OccEmotionsDimension(),
        new SecAppraisalDimension(),
        new ActionTendenciesDimension(),
        new DriveImpactDimension(),
        new CapsInputsDimension(),
        new GoalSystemDimension(),
        new RelationshipsDimension(),
        new CognitiveDistortionsDimension(),
        new MoralReasoningDimension(),
        new DefenseMechanismsDimension(),
        new TheoryOfMindDimension(),
        new CulturalContextDimension(),
        new SubThoughtsDimension(),
        new HabituationDimension()
    );

    public ConnectomeReport score(StoreContext ctx) { ... }
}
```

Composition root. Holds the 15 dimension implementations. `score()` queries
each dimension, collects results, computes summary counts.

### ConnectomeComparison

```java
public final class ConnectomeComparison {

    public static ComparisonMatrix compare(
            List<Path> engramPaths,
            CognitiveDefaultsRegistry registry) { ... }
}
```

For each engram path: creates fresh in-memory stores, runs
`InceptionPipeline.incept()`, runs `ConnectomeScorer.score()`, collects
into matrix.

### ComparisonMatrix

```java
public record ComparisonMatrix(
    List<String> subjects,
    List<String> dimensions,
    Map<String, ConnectomeReport> reports,
    List<String> noneColumns,
    List<String> thinColumns,
    Map<String, ReportSummary> perSubjectSummary
) {}
```

`noneColumns` — dimensions NONE across all subjects (corpus-wide extraction
gaps). `thinColumns` — dimensions THIN or worse across all subjects (corpus-wide
weakness).

## Dimension Table

Each dimension adapts the Python scorer's logic to query stores. Thresholds
are preserved from the Python implementation.

| # | Dimension | Store | Evidence counted | RICH | ADEQUATE | THIN | NONE |
|---|-----------|-------|-----------------|------|----------|------|------|
| 1 | affect | Memory (experience) | Memories with non-trivial PAD (any axis > 0.1) | ≥60% coverage | ≥30% | <30% and >0 | 0 experience memories or 0 with PAD |
| 2 | occ_emotions | Memory (experience) | Distinct OCC emotion types | ≥10 types + ≥50% | ≥5 types + ≥25% | below adequate, >0 | 0 OCC annotations |
| 3 | sec_appraisal | Memory (experience) | Memories with ≥3 SEC dimensions | ≥60% coverage | ≥30% | <30%, >0 | 0 SEC annotations |
| 4 | action_tendencies | Memory (experience) | Memories with intensity > 0.2 tendencies | ≥60% + ≥4 types | ≥30% + ≥2 types | below adequate, >0 | 0 tendency annotations |
| 5 | drive_impact | Memory (experience) | Memories with ≥3 drive axes (abs > 0.1) | ≥60% coverage | ≥30% | <30%, >0 | 0 drive annotations |
| 6 | caps_inputs | Memory (experience) | Memories with ≥3 active fields (> 0.3) | ≥50% + ≥5 fields | ≥25% + ≥3 fields | below adequate, >0 | 0 CAPS annotations |
| 7 | goal_system | MindMap (GOAL) + Memory | Goal nodes + memories with goal impacts | ≥15 goals + ≥50% + ≥2 statuses | ≥5 goals + ≥25% | below adequate, >0 goals | 0 goal nodes |
| 8 | relationships | MindMap (PERSON) + Memory (relationship) | Person nodes, rel memories, BDI | ≥5 persons + ≥10 rels + ≥3 BDI | ≥3 persons + (≥5 rels or ≥1 BDI) | below adequate, >0 | 0 person nodes |
| 9 | cognitive_distortions | Memory (experience) | Distinct distortion types | ≥5 types + ≥30% | ≥3 types + ≥15% | below adequate, >0 | 0 distortion annotations |
| 10 | moral_reasoning | Memory (experience) | Structured fields + text keyword hits | ≥8 structured + ≥3 foundations, or ≥10 hits + ≥15% | ≥3 structured + ≥2 foundations, or ≥4 hits | below adequate, >0 | 0 structured + 0 keyword hits |
| 11 | defense_mechanisms | Memory (experience) | Structured fields + text keyword hits | ≥5 structured + ≥3 types, or ≥8 hits | ≥2 structured + ≥2 types, or ≥3 hits | below adequate, >0 | 0 structured + 0 keyword hits |
| 12 | theory_of_mind | Memory (experience) + MindMap (enrichments) | ToM targets, BDI entries, keyword hits | ≥8 structured + ≥3 targets, or ≥5 entities + ≥5 BDI | ≥3 structured, or ≥2 entities, or ≥3 BDI, or ≥5 keywords | below adequate, >0 | 0 structured + 0 enrichments + 0 keywords |
| 13 | cultural_context | Memory (experience) + MindMap (concept/org) | Structured fields + keyword hits + concept/org nodes | ≥10 structured + ≥3 stances, or ≥15 keywords + ≥5 nodes | ≥4 structured + ≥2 stances, or ≥5 keywords + ≥2 nodes | below adequate, >0 | 0 structured + 0 keywords + 0 concept/org nodes |
| 14 | sub_thoughts | Memory (experience) | Memories with ≥3 sub-thought types | ≥60% + ≥5 types | ≥30% + ≥3 types | below adequate, >0 | 0 sub-thought annotations |
| 15 | habituation | Memory (experience) | Habituation data with novelty values | trajectory + variety + ≥50% | ≥1 habituated or ≥3 familiar + ≥30% | below adequate, >0 | 0 habituation annotations |

### Store Query Patterns

**Memory attribute access:** Experience memories are queried via
`CaseMemoryStore.query()` with `domain="experience"`. Cognitive annotations
(PAD, OCC, SEC, etc.) are stored as memory attributes during import by
`MemoryImportPhase`. The scorer reads these attributes — same data the Python
scorer reads from engram JSON fields, now stored in the memory store.

**Keyword search:** Dimensions that use keyword detection (moral reasoning,
defense mechanisms, ToM, cultural context) search memory text via
`MemoryQuery` text search. The keyword lists are ported from the Python
scorer.

**MindMap queries:** Goal, person, concept, and organisation nodes are
queried via `MindMapQuery` with subgraph type filters. Edge counts and
types are queried via `MindMapStore.getEdges()`.

**CAPS state:** Not directly needed by the 15 dimensions (CAPS inputs
are stored as memory attributes, not queried from CapsEngine). The
`StoreContext` includes CapsEngine for forward compatibility.

## Testing

### Unit Tests

`ConnectomeScorerTest` — tests each dimension with synthetic store
content. For each dimension: populate in-memory stores with data at
RICH, ADEQUATE, THIN, and NONE levels, verify the grade. Same structure
as `test_dimensional_richness.py`.

### Integration Test

`AllSubjectsComparisonTest` — runs all 14 engrams through inception +
scoring. Produces the comparison matrix. Asserts no corpus-wide NONE
columns (would indicate a broken extraction pipeline). Reports the
matrix to stdout for visibility.

This test depends on engram files in `biographies/*/engram.json`. It
uses in-memory stores and runs without CDI.

## Python Parity

A follow-up issue will add `NONE` grade to `dimensional_richness.py`:
- Add NONE to grading (evidence count == 0)
- Update `RichnessReport`, `corpus_matrix()`, `print_matrix()`
- Update existing richness-report.json files
- Keep threshold logic identical between Java and Python

## Out of Scope

- LLM-based quality assessment (covered by #1342 AAJ review)
- Engram improvement/patching (covered by #1342)
- Connectome serialization/export of reports (can be added later)
- Runtime quality monitoring (different concern)

## References

- `biographies/scripts/dimensional_richness.py` — Python scorer being ported
- `cognition/world/review/` — AAJ review pipeline, provides `StoreContext`
- `cognition/world/InceptionPipeline.java` — inception pipeline
- `docs/specs/issue-1342-aaj-quality-review/2026-12-09-inception-quality-review-design.md` — AAJ review design
- `docs/specs/issue-1338-inception-pipeline/2026-12-09-inception-pipeline-design.md` — inception pipeline design
- casehubio/neocortex#1338 — parent epic
- casehubio/neocortex#1342 — AAJ review (complementary)
