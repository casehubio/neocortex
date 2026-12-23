# TDD Extraction Parity Pass — Design Spec

**Focal issue:** #1459 — TDD extraction parity pass
**Issue group:** #1459, #1461 (edge extraction gap)

## Goal

Close the extraction gap between the Java and Python pipelines by fixing the
entity type list and adding dedicated edge extraction. After these fixes, the
Java pipeline processing the same 26 Darwin passages should produce ≥350
entities (including ≥100 goals) and ≥700 edges.

## Current State

| Metric | Python | Java | Root cause |
|--------|--------|------|------------|
| Entities | 444 | 191 | STRUCTURE_PROMPT missing GOAL + psychological types |
| Edges | 925 | 361 | No dedicated edge extraction; combined with entity prompt |
| Memories | 384 | 480 | Java ahead ✓ |

Python's entity breakdown: 187 goals (42%), 98 concepts, ~46 psychological
types, plus standard entity types. Java's standard entity extraction
(person, place, concept, etc.) is comparable (~191 vs ~176).

## Changes

### 1. Extend STRUCTURE_PROMPT entity type list

Add `GOAL` and psychological entity types to the STRUCTURE_PROMPT type list in
`MindMapExtractor`. The legacy `SYSTEM_PROMPT` (conversational path) already
includes these types, confirming the architecture supports them.

**Types to add:** `GOAL`, `PSYCHOLOGICAL_STATE`, `PSYCHOLOGICAL_PATTERN`,
`BEHAVIORAL_PATTERN`, `PSYCHOLOGICAL_MECHANISM`

**Expected recovery:** ~187 goal entities, ~46 psychological entities, plus
~190 `pursues` edges that follow from goal entities.

### 2. Add `parseEdges()` to MindMapExtractor

New method with a dedicated edge extraction prompt, called per passage after
`parseStructure()`.

**Signature:**
```java
public ParsedExtraction parseEdges(String passageText,
                                    List<String> entityNames,
                                    String tenantId)
```

**Input:** passage text + list of entity names already extracted (from this
passage and accumulated prior passages).

**Prompt design:** Focused on relationship extraction — edge types,
directionality. Given the entity names as context so the LLM knows what to
connect. Returns `ParsedExtraction` (reuses existing type, relationships list).

**Edge types to target** (from Python baseline, top types):
`pursues`, `collaborated-with`, `enables`, `embodies`, `at`, `exemplifies`,
`contributes-to`, `participated`, `created-by`, `requires`, `influenced-by`,
`contradicts`, `lives-at`, `blocks`, `concurrent-with`, `decomposes-into`,
`parent-of`, `causes`

### 3. Wire into GenerationPipeline

Updated per-passage flow:
```
for each passage:
  1. parseStructure()    → entities + baseline edges
  2. parseEdges()        → dedicated relationship extraction
  3. parseEnrichment()   → properties, PAD, cognitive entities
after all passages:
  4. parseSynthesis()    → cross-passage edges
  5. derivePersonality() → CAPS init
  6. runGestation()      → consolidation
```

The `parseEdges()` result is applied via the existing `extractor.apply()`
method (same as structure results). Dedup: edges with identical
(source, target, type) are naturally deduplicated by `MindMapStore.addEdge()`.

### 4. TDD tests

All tagged `@Tag("llm-eval")`, using Vertex with Claude 4.x models.

Test class: `ExtractionParityTest` in `generation-pipeline/src/test/java/`.
Runs the full `GenerationPipeline.generate()` against the 26 Darwin passages
and asserts parity thresholds.

**Tests:**
- `entityCountExceedsThreshold` — total entities > 350
- `goalEntitiesExtracted` — entities with type GOAL > 100
- `edgeCountExceedsThreshold` — total edges > 700
- `pursuesEdgeTypePresent` — at least one `pursues` edge exists
- `psychologicalEntitiesExtracted` — psychological entity types present
- `enrichmentsApplied` — entity enrichments > 0

## Out of scope

- Gestation equivalence verification (issue gap 4) — verification, not extraction
- Stage comparison infrastructure (issue gap 5) — after re-run
- Full parity re-run from passages — after all gaps fixed

## References

- `mindmap-intelligence/src/main/java/.../MindMapExtractor.java` — STRUCTURE_PROMPT, parseStructure(), parseSynthesis(), parseEnrichment()
- `generation-pipeline/src/main/java/.../GenerationPipeline.java:64-129` — generate() flow
- `biographies/darwin/corpus/structure.json` — Python extraction baseline
- `biographies/darwin/corpus/passages.json` — 26 Darwin passages (source text)
- GitHub #1459, #1461
