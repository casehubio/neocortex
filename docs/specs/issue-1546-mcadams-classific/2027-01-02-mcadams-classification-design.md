# McAdams Narrative Classification Consolidation Phase

**Date:** 2027-01-02
**Issue:** #1546
**Depends on:** #1545 (BioML metamodel overhaul — defines the attribute vocabulary)

## Purpose

Add a consolidation phase that classifies graduated experience memories using McAdams'
narrative identity taxonomy. Four per-memory axes (narrative-role, agency-themes,
communion-themes, reasoning-level) and one period-level axis (narrative-arc). The
vocabulary is defined by #1545; this phase populates it.

## Why consolidation, not authoring

Settled by the #1545 design review. Classification requires sequence context (a
turning-point is identifiable only relative to surrounding events), applies uniformly
to BioML and live agent memories, and can be measured for reliability independently
of authoring quality. The authoring LLM should not learn the McAdams vocabulary.

## Architecture

### Module placement

| Artifact | Module | Rationale |
|----------|--------|-----------|
| `NarrativeClassifier` (SPI) | `cognition-api` | Alongside `ConsolidationSummariser`, `SituationClassifier` |
| `NarrativeClassification` (result record) | `cognition-api` | Returned by the SPI |
| `McAdamsClassificationPhase` | `mindmap-intelligence` | Where all consolidation phases in this module live |
| `DefaultNarrativeClassifier` | `mindmap-intelligence` | `@DefaultBean` stub, returns empty classification |

### Pipeline position

`@Priority(55)` — after `ExperienceConsolidationPhase` (50), before
`SubThoughtConsolidationPhase` (60). The phase reads graduated cognitive nodes and
classifies them before downstream phases consume them.

## SPI: NarrativeClassifier

```java
package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;
import java.util.List;

@FunctionalInterface
public interface NarrativeClassifier {
    NarrativeClassification classify(Memory memory, List<Memory> context);
}
```

`context`: adjacent memories of the same agent about the same subject, ordered
chronologically. Provides the surrounding events the classifier needs to determine
narrative significance.

## Result record: NarrativeClassification

```java
package io.casehub.neocortex.cognition.memory;

import org.jspecify.annotations.Nullable;
import java.util.Set;

public record NarrativeClassification(
    @Nullable String narrativeRole,
    Set<String> agencyThemes,
    Set<String> communionThemes,
    @Nullable String reasoningLevel
) {
    public static final NarrativeClassification EMPTY =
        new NarrativeClassification(null, Set.of(), Set.of(), null);

    public boolean isEmpty() {
        return narrativeRole == null
            && agencyThemes.isEmpty()
            && communionThemes.isEmpty()
            && reasoningLevel == null;
    }
}
```

### Value vocabularies (from McAdams)

| Axis | Values | Source |
|------|--------|--------|
| `narrative-role` | high-point, low-point, turning-point, wisdom-event, moral-event | McAdams §4.3 |
| `agency-themes` | self-mastery, status-victory, achievement, empowerment | McAdams §4.4 |
| `communion-themes` | love-friendship, dialogue, caring, unity | McAdams §4.4 |
| `reasoning-level` | recall, lesson, perspective-shift, characterological-growth | McAdams §4.7 |
| `narrative-arc` | redemption, contamination | McAdams §4.5 |

## Phase: McAdamsClassificationPhase

### Per-memory classification

1. Query MindMap for cognitive-subgraph nodes with `source-memory-id` but no
   `narrative-role` property (unclassified graduated nodes)
2. Bound by `maxPerPass` config
3. For each unclassified node:
   a. Load source memory via `source-memory-id`
   b. Load context: adjacent memories of same agent, same subject, ordered by
      timestamp (reuse `MemoryScanRequest` with subject filter, bounded by a
      context window config)
   c. Call `NarrativeClassifier.classify(memory, context)`
   d. If result is not empty, set properties on the node:
      - `narrative-role` → classification value
      - `agency-themes` → pipe-separated values (e.g. `"self-mastery|achievement"`)
      - `communion-themes` → pipe-separated values
   e. For reflection-domain memories, also set `reasoning-level`
   f. If result is empty, set `narrative-role` to `"none"` to mark as classified
      (idempotency sentinel)

### Period-level narrative-arc

After per-memory classification:

1. Among nodes classified this pass, group by `period` attribute (from source memory
   attributes, via `ExperienceAttributeKeys.PERIOD`)
2. For each period group with 2+ events:
   a. Order nodes by timestamp
   b. Observe valence trajectory (pleasure values on the nodes)
   c. Classify mechanically:
      - Negative→positive trajectory = `redemption`
      - Positive→negative trajectory = `contamination`
      - Mixed/flat/insufficient = no arc (skip)
   d. Set `narrative-arc` property on every node in the group

The arc classification is deterministic — no LLM call. McAdams defines
redemption/contamination by emotional valence direction. The threshold for
"negative" and "positive" uses the existing `valenceOf` / `sign` logic from
`ExperienceConsolidationPhase`.

### Idempotency

Nodes with `narrative-role` already set (including `"none"`) are skipped. The
property check is the sentinel — no cursor or sentinel node needed.

### Default classifier

`DefaultNarrativeClassifier` is a `@DefaultBean` that returns
`NarrativeClassification.EMPTY` for every input. The phase wires and runs without
an LLM — it marks all nodes as `narrative-role: none` and produces no narrative
metadata. An LLM-backed implementation replaces it when placed on the classpath
(same pattern as `SituationClassifier` / `caps-llm-classifier`).

## Configuration

```properties
casehub.mindmap.consolidation.mcadams-classification.enabled=true
casehub.mindmap.consolidation.mcadams-classification.max-per-pass=20
casehub.mindmap.consolidation.mcadams-classification.context-window=10
```

| Property | Default | Purpose |
|----------|---------|---------|
| `enabled` | `true` | Master switch |
| `max-per-pass` | `20` | Maximum nodes classified per consolidation tick |
| `context-window` | `10` | Maximum adjacent memories loaded for context |

## What this issue does NOT build

- **LLM-backed NarrativeClassifier implementation** — deferred to a follow-up issue.
  The SPI and phase are wired with the default stub. The LLM implementation lives in
  a separate module (like `caps-llm-classifier`).
- **Reliability measurement** — measuring inter-rater reliability of the LLM
  classifier against McAdams' ~0.80 benchmark requires the LLM implementation. The
  SPI boundary makes this straightforward when the implementation exists.

## Testing

- **PipelineFlowTest** — verify the phase wires into the consolidation pipeline with
  the default stub, runs without error, and doesn't break existing phases
- **Unit tests with deterministic stub:**
  - Classify a node → properties set correctly
  - Already-classified node → skipped (idempotency)
  - Empty classification → `narrative-role: none` sentinel set
  - Period grouping with valence trajectory → arc classification
  - Redemption arc (negative→positive pleasure)
  - Contamination arc (positive→negative pleasure)
  - Mixed/flat trajectory → no arc
  - Single-event period → no arc (needs 2+)
  - Reflection-domain memory → reasoning-level set

## Provenance

All taxonomy values are grounded in `docs/research/2027-01-01-bioml-metamodel-literature.md`:
- `narrative-role`: McAdams §4.3 (nuclear episode classification)
- `agency-themes` / `communion-themes`: McAdams §4.4
- `narrative-arc`: McAdams §4.5 (redemption and contamination sequences)
- `reasoning-level`: McAdams §4.7 (autobiographical reasoning spectrum)

Provenance label for all values: `published model` — taxonomy lifted from McAdams'
published coding dimensions.

## References

- `docs/research/2027-01-01-bioml-metamodel-literature.md` — literature grounding for all McAdams taxonomy decisions
- `memory-api/.../ExperienceAttributeKeys.java` — attribute key definitions (#1545)
- `memory-seeding/.../EngramSerializer.java:39-41` — EngramSerializer mappings (#1545)
- `mindmap-intelligence/.../ExperienceConsolidationPhase.java` — graduated node creation pattern
- `mindmap-intelligence/.../KnowledgeEnrichmentPhase.java` — LLM-calling consolidation phase pattern
- `cognition-api/.../ConsolidationSummariser.java` — SPI-in-cognition-api pattern
- Issue #1545 — BioML metamodel overhaul (defines vocabulary this phase populates)
