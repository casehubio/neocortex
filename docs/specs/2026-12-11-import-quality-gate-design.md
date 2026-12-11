# Import Quality Gate — Design Spec

**Date:** 2026-12-11
**Issue:** #1352
**Module:** memory-seeding

## Summary

The `EngramImporter` currently does a straight import — 11 phases that
load nodes, edges, and memories into stores without quality analysis.
Import is the first time the entire engram is cross-referenced as a
connected graph. Problems invisible at passage-level extraction become
detectable at graph level.

This spec adds a three-layer quality gate that validates, auto-fixes,
and reports issues during and after import, with findings feeding back
to conception for the next extraction iteration.

## Architecture

Three layers, all accumulating findings into a single
`ImportQualityReport`:

**Layer B — Import-time (inline).** Each import phase validates as it
inserts. Near-zero cost — the data is already in hand.

**Layer A — Post-import gate (new class).** Runs after all 11 import
phases, before gestation. Whole-graph cross-reference checks using
existing algorithms from mindmap-intelligence.

**Layer G — Gestation-time.** Existing consolidation phases write
findings to the same report. No new code — just wiring the signal.

```
engram.json
    │
    ▼
 Import (11 phases + inline validators)     ← Layer B
    │
    ▼
 ImportQualityGate                           ← Layer A
    │
    ├── CRITICAL → BLOCK, return report
    │
    ▼
 Gestation (consolidation phases)            ← Layer G
    │
    ▼
 import-quality-report.json + gap-report.json
```

## ImportQualityReport

Single accumulator across all three layers.

```java
public class ImportQualityReport {

    public enum Severity { CRITICAL, WARNING, INFO }
    public enum Action { MERGED, RESOLVED, DEDUPED, REPORTED }
    public enum GateResult { PASS, WARN, BLOCK }

    public record Finding(
        String id,
        FindingCategory category,
        Severity severity,
        String phase,
        String description,
        Action action,
        Map<String, Object> detail
    ) {}

    private final List<Finding> findings = new ArrayList<>();
    private GateResult gate = GateResult.PASS;
}
```

**FindingCategory enum:**
- `ENTITY_AMBIGUITY` — near-duplicate nodes
- `DANGLING_EDGE` — edge referencing non-existent node
- `DUPLICATE_MEMORY` — near-identical memory text
- `CONNECTIVITY_GAP` — entity with high mention count, low edge count
- `PROPERTY_GAP` — entity missing properties common to its type
- `EVIDENCE_GAP` — claim with zero corroboration
- `TEMPORAL_CONTRADICTION` — conflicting event ordering
- `GOAL_DEDUP` — near-miss goal pair above review threshold
- `SCHEMA_GAP` — entity type missing expected structure

**Severity rules:**
- CRITICAL: >10% dangling edges, >20% duplicate nodes, structural
  corruption. Blocks gestation.
- WARNING: merge candidates, property gaps, connectivity gaps,
  goal near-misses. Proceeds.
- INFO: auto-fixed items (logged for audit), minor gaps.

## Layer B — Import-Time Checks

Each existing import phase gets inline validation:

### NodeImportPhase

On each insert, check JW name similarity against already-imported
nodes in the same subgraph type. If JW ≥ 0.95 and same subgraph type,
auto-merge (import into the existing node). If JW ∈ [0.85, 0.95),
add WARNING finding. The 0.95 threshold is higher than gestation's
0.9 because at import time there's no neighbor overlap signal —
name-only merges need higher confidence.

### EdgeImportPhase

When source or target cannot be resolved, add finding instead of
silently skipping. If >10% of edges dangle, escalate to CRITICAL.
Attempt resolution: if exactly one node name-matches the dangling
reference (JW ≥ 0.9), auto-resolve and log as INFO.

### MemoryImportPhase

Track memory text hashes. If a new memory's normalised text
(lowercase, whitespace-collapsed) matches an existing hash with
>0.95 similarity, auto-deduplicate and log as INFO. Below 0.95,
add WARNING.

### GoalLinkagePhase

Re-evaluate the engram's `goal_dedup.near_misses` against the
graph. For each near-miss pair, check if both nodes exist and
compute neighbor overlap. If combined score (0.6×JW + 0.4×neighbor)
≥ 0.9, auto-merge. Otherwise add WARNING with the score.

## Layer A — Post-Import Gate

New class: `ImportQualityGate`. Runs after all import phases, reads
the populated stores, produces findings.

### Merge detection

Call `MergeDetectionPhase.detectCandidates()` on the populated
MindMapStore. This adds the full JW + Jaccard neighbor overlap
analysis that Layer B couldn't do (Layer B only had name similarity).
Auto-merge ≥ 0.9, flag [0.7, 0.9).

Thin evidence guard applies: if JW < 0.95 AND shared neighbors < 2,
cap score at 0.89 to prevent name-only merges.

### Connectivity analysis

Reuse `EdgeInferencePhase.findUnderConnectedNodes()`. Flag nodes
with degree ≤ 1 that appear in ≥3 memories as CONNECTIVITY_GAP
warnings. These are entities the biography mentions frequently but
the extraction didn't connect.

### Schema completeness

For each entity type (person, concept, organisation, place, goal),
collect the properties present across all instances. Properties
present in >60% of instances define the expected schema. Flag
instances missing expected properties as PROPERTY_GAP warnings.

### Corroboration analysis

For each subject referenced in experience memories, count distinct
memories. Subjects with only 1 memory get EVIDENCE_GAP warning —
no corroboration possible during gestation.

### Dimensional richness

Run the richness scorer (from `dimensional_richness.py` or its
Java equivalent if available) against the imported stores. Any
dimension below RICH gets a WARNING. Any dimension THIN gets
a CRITICAL (the engram should not be gestated with thin
dimensions — fix in conception first).

### Gate decision

Count CRITICAL findings. If any exist, set `gate = BLOCK` and
return the report without proceeding to gestation.

## Layer G — Gestation Findings

Existing consolidation phases already detect issues. Wire their
signals to the same ImportQualityReport:

- `MergeDetectionPhase` MERGE_CANDIDATE signals → add as findings
- `ExperienceConsolidationPhase` uncorroborated parks → add as
  EVIDENCE_GAP findings
- `BehavioralSynthesisPhase` low settling quality → add as WARNING

This requires the report to be passed through the gestation pipeline.
The `DarwinGestationTest` already instantiates these phases — adding
a report parameter is straightforward.

## Gap Report

`GapReportGenerator` transforms quality findings into an actionable
gap report. Each gap is typed, scoped to an entity, with context
for remediation.

```json
{
  "format": "gap-report/v1",
  "subject": "Charles Darwin",
  "generated_at": "2026-12-11T14:00:00Z",
  "gaps": [
    {
      "type": "entity_ambiguity",
      "entities": ["Hooker", "Joseph Dalton Hooker"],
      "score": 0.87,
      "action": "merge_or_clarify",
      "context": "JW 0.87, 3 shared memories, 1 shared neighbor"
    }
  ],
  "summary": {
    "total": 15,
    "by_action": {
      "merge": 3,
      "clarify": 2,
      "search": 5,
      "re_extract": 5
    }
  }
}
```

**Gap types:** `entity_ambiguity`, `property_gap`, `connectivity_gap`,
`evidence_gap`, `temporal_contradiction`, `duplicate_memory`,
`goal_dedup`, `schema_gap`.

**Actions:** `merge` (auto-done), `clarify` (needs human), `search`
(LLM + internet can resolve), `re_extract` (re-run extraction on
specific passages).

## Auto-Fix Rules

| Condition | Action | Logged as |
|-----------|--------|-----------|
| Node JW ≥ 0.95, same subgraph type | Merge into existing | INFO, MERGED |
| Edge dangling, unique name match JW ≥ 0.9 | Resolve to match | INFO, RESOLVED |
| Memory text similarity > 0.95 | Deduplicate | INFO, DEDUPED |
| Combined merge score ≥ 0.9 (post-import) | Merge | INFO, MERGED |
| Goal near-miss combined ≥ 0.9 | Merge | INFO, MERGED |

All auto-fixes logged with full provenance (what was merged/resolved,
original values, scores). Reversible — the original engram is never
modified.

## Code Location

All in `memory-seeding` alongside `EngramImporter`:

| Class | Purpose |
|-------|---------|
| `ImportQualityReport` | Finding accumulator with gate logic |
| `FindingCategory` | Enum of finding categories |
| `ImportQualityGate` | Post-import whole-graph analysis (Layer A) |
| `GapReportGenerator` | Transforms findings into gap-report.json |
| Inline validators | Added to existing NodeImportPhase, EdgeImportPhase, MemoryImportPhase, GoalLinkagePhase |

Dependency: `memory-seeding` already depends on `mindmap-intelligence`
(for consolidation phases in tests). The quality gate reuses
`MergeDetectionPhase.detectCandidates()` and
`EdgeInferencePhase.findUnderConnectedNodes()` from there.

## Testing

TDD with Darwin as calibration subject. Extends the existing
`DarwinGestationTest` (#1351):

1. **Import-time findings** — assert dangling edges from Darwin's
   verification report are caught as findings
2. **Merge candidates** — assert known near-misses (from engram's
   goal_dedup) appear as findings
3. **Auto-fixes** — assert auto-merges reduce node count, assert
   auto-resolved edges increase edge count
4. **Gate decision** — assert Darwin's engram passes (not BLOCK)
5. **Gap report** — assert gap-report.json contains actionable
   entries with correct types and actions
6. **Corroboration** — assert subjects with single memories are
   flagged as evidence gaps
7. **Roundtrip stability** — assert auto-fixes don't break the
   lossless roundtrip from #1351

Thresholds will be calibrated against Darwin's known issues.
Values that produce false positives or miss known problems will
be adjusted and documented.

## Feedback Loop

The gap report feeds back to conception:

```
conception → engram → import (quality gate) → gap-report.json
                                                    │
                                                    ▼
                                        conception improvement
                                        (re-extract, search, clarify)
                                                    │
                                                    ▼
                                              richer engram
```

This establishes consensus on engram quality: once Darwin's import
quality gate is calibrated, every future subject (including Franklin)
goes through the same gate with proven thresholds.

## References

- EngramImporter — `memory-seeding/src/main/java/.../engram/EngramImporter.java`
- MergeDetectionPhase — `mindmap-intelligence/src/main/java/.../consolidation/MergeDetectionPhase.java`
- EdgeInferencePhase — `mindmap-intelligence/src/main/java/.../consolidation/EdgeInferencePhase.java`
- ExperienceConsolidationPhase — `mindmap-intelligence/src/main/java/.../consolidation/ExperienceConsolidationPhase.java`
- Darwin verification report — `biographies/darwin/verification-report.json`
- Darwin engram goal_dedup — `biographies/darwin/engram.json` stats section
- DarwinGestationTest — `memory-seeding/src/test/java/.../engram/DarwinGestationTest.java` (#1351)
- Codex commissioning — `docs/specs/codex/commissioning.md`
