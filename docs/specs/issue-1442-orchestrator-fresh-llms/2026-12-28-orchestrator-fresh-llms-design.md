# Orchestrated Seed Generation: Layered Discovery + Targeted Prose

**Issue:** casehubio/neocortex#1442
**Date:** 2026-12-28
**Scope:** Refactor BioML seed generation from monolithic per-period LLM calls to a layered orchestrator with targeted prose calls
**Depends on:** BioML spec (#1391), pipeline audit Goal 5 / Finding F3 (#1414), mode separation spike (#1441)

---

## Problem

`BiomlGenerator.generateBioml()` makes one monolithic LLM call per period. The LLM receives the full entity inventory and must simultaneously discover what content exists (events, goals, beliefs, fears, reflections, relationships) AND generate rich psychological prose for each item — in a single context window.

This produces thin output for three reasons:

1. **Mode contamination.** The LLM is in structural/analytical mode (extracting entities, assigning types, enumerating events) and prose/narrative mode (generating psychological depth) in the same context. The analytical framing suppresses narrative richness.

2. **Period framing loses cross-cutting content.** Goals, beliefs, fears, reflections, and relationships that span periods are either forced into one period (incomplete) or duplicated across periods (inconsistent). Content that exists outside any period frame (a lifelong belief, a reflection that spans decades) has no natural home.

3. **Attention dilution.** Generating 15+ events, each with per-participant psych, plus goals, beliefs, fears, reflections, relationships, and developmental dimensions in one call exceeds what an LLM can attend to with consistent quality. Later items in the output are thinner than earlier ones.

The mode separation spike (#1441) proved that targeted briefs — "three plain sentences: who the person is to the subject, what happened, how they feel" — given to a fresh LLM produce richer psychological annotations per event than the monolithic approach.

---

## Solution

Replace the monolithic per-period call with a **layered seed orchestrator**. The orchestrator is code (not a second LLM). It runs three layers, each with a discovery phase and N targeted prose calls. Each layer's output feeds the next layer's briefs.

### Layer stack

```
L0: Events                    — per-period discovery → per-event prose
L1: Goals, beliefs, fears     — per-subject discovery → per-item prose
L2: Reflections, relationships — per-subject discovery → per-item prose
                                                          ↓
                               Merge → valid BioML document → compilation → gestation
```

Developmental dimensions (`@wound`, `@tension`, `@drive`, `@muse`) are NOT generated in the seed. They are discovered by gestation cycles 1-2 from the compiled connectome graph (BioML spec D15 — preserved). The enriched seed gives gestation a richer graph to discover from.

### Why three layers

Each layer depends on the previous layer's output. Events (L0) ground inner states (L1). Inner states ground reflections and relationship dynamics (L2). Collapsing layers loses this dependency chain — L2 reflections are richer when their briefs include the actual L1 inner states, not parametric guesses.

### Mode separation

Discovery calls are in analytical mode (enumerate, classify — the right mode for this task). Prose calls are in narrative mode (targeted brief → rich psychological content). Discovery and prose never share context. Mode separation is structural (different calls), not advisory.

---

## Relationship to BioML Spec (#1391)

| BioML spec decision | Status in this design |
|---|---|
| D10: Seed generation from inventory | **Extended** — seed now produces richer output with full psych |
| D13: Scope identification (overlapping thematic scopes) | **Superseded** — per-event generation doesn't need scope intermediary; periods are the discovery frame, events are the generation unit |
| D13: Seed restructure (dedup) | **Preserved** — still runs after orchestrator merge; handles cross-period event dedup via timeline + entity overlap pre-filter → LLM merge review |
| D14: Per-scope exhaustive labelled prose, no psych at seed | **Overridden** — the orchestrator's targeted briefs remove the constraint that forced bare prose; each prose call generates full psych annotations |
| D15: Theme discovery in cycles 1-2 from compiled connectome | **Preserved** — developmental dimensions stay in gestation |
| D16: Cycle 3 annotation (computed overlays) | **Preserved** — computed psych overlays still added in cycle 3 |
| D17: Import loop convergence | **Preserved** — the orchestrator produces a richer seed; the loop still runs |

---

## Layer Details

### L0: Event Layer

**Scope:** Per-period. Events are temporally grounded — they have a when and where.

**Discovery call (one per period):**

Input:
- Condensed entity inventory (ID, name, type, relationships)
- Source passages relevant to this period (see §Passage Routing)
- Period identifier and date range

Output (skeleton):
- Event ID, one-line description, when, where
- Participant list (entity refs from inventory)
- Confidence (stated/inferred/speculated)

The discovery call combines all three knowledge sources: passages (what the text describes), inventory (relationships imply interactions), and LLM parametric knowledge (known historical events). The call is in analytical mode — its system prompt frames enumeration as the task.

**Prose call (one per event):**

Each discovered event gets a targeted brief assembled by the orchestrator:

| Brief element | Source |
|---|---|
| Subject name | Inventory |
| Event description | Discovery skeleton |
| When/where | Discovery skeleton |
| Per-participant context: full name, relationship to subject, prior events involving this participant | Inventory relationships + other discovery skeletons from this period |
| Related entities | Inventory |
| Relevant source passages | Passage routing (see §Passage Routing) |
| Context narrative: beliefs/themes from inventory that relate to this event | Inventory |

This extends the spike's `SituationBrief` pattern. The orchestrator assembles the brief from the discovery skeleton + inventory — no LLM call needed for brief assembly.

Output: Valid BioML `@event` block with `@participant` sub-blocks and full psych annotations (`felt:`, `pattern:`, `mechanism:`, `behavioral:`, `contrast:`, `trigger:`). No `computed` overlay — that's cycle 3's job per D16.

**Parallelism:** Prose calls within a period are independent — each brief is assembled from discovery skeletons (all available before prose calls start) + inventory. L0 prose calls are parallelisable within and across periods. See §Concurrency.

### L1: Inner State Layer

**Scope:** Per-subject. Goals, beliefs, and fears span periods.

**Discovery call (one per subject):**

Input:
- Condensed entity inventory
- Condensed L0 events across ALL periods (see §Condensation Format)
- Source passages

Output (skeleton):
- Item ID, type (goal/belief/fear)
- One-line content
- Holder (entity ref)
- Scope: life-spanning or period-bound (with period ref)
- Related L0 events (event ID refs)

**Prose call (one per item):**

Brief assembled by orchestrator:

| Brief element | Source |
|---|---|
| Item description and type | Discovery skeleton |
| Holder identity and context | Inventory |
| Related events (summaries) | L0 event discovery skeletons + key psych from L0 prose output |
| Relevant source passages | Passage routing |
| Temporal evolution context (for period-bound items) | Period identifiers from L0 |

Output: Valid BioML cognitive entry block (`@goal`, `@belief`, or `@fear`) with content, holder, confidence, evidence-weight, sources, and optional `@period` sub-blocks with psych annotations showing temporal evolution.

### L2: Pattern Layer

**Scope:** Per-subject. Reflections and relationships span periods.

**Discovery call (one per subject):**

Input:
- Condensed entity inventory (including full relationship list)
- Condensed L0 events across all periods
- Condensed L1 inner states (see §Condensation Format)
- Source passages

Output (skeleton):
- Reflections: ID, pattern description, related L0 events, related L1 items
- Significant relationships: entity pair, relationship type, key L0 events, arc description

The LLM selects which relationships from the inventory's full list are significant enough for detailed treatment. Significance is a judgment call — relationships matter psychologically even without explicit event co-occurrence (e.g., a deceased parent).

Note: the decision review (R1-09) flagged that combining reflection discovery (holistic pattern recognition) and relationship significance judgment (enumerative) in one call may introduce task interference. If quality testing shows measurably thinner output from the combined call, split into two discovery calls. The cost is one additional LLM call and seconds of latency.

**Prose call (one per item):**

For reflections — brief includes:

| Brief element | Source |
|---|---|
| Pattern description | Discovery skeleton |
| Events that exhibit the pattern (summaries) | L0 discovery skeletons + key L0 psych |
| Related inner states | L1 discovery skeletons |
| Relevant passages | Passage routing |

Output: `@reflection` block with content, holder, evidence-weight, optional `@period` sub-blocks.

For relationships — brief includes:

| Brief element | Source |
|---|---|
| Entity pair identities | Inventory |
| Relationship type and history | Inventory relationships |
| Key interactions (event summaries) | L0 events involving both entities |
| What each person brought to the relationship | L1 goals/beliefs/fears for both entities |
| Relevant passages | Passage routing |

Output: `@relationship` block with target, type, description, psych annotations.

---

## Passage Routing

The orchestrator receives all source passages for the subject. For L0 per-period discovery calls, passages must be routed to the relevant period.

**Strategy:** Temporal filtering. The `Passage` record carries a nullable `dateHint` (`Instant`). The orchestrator filters passages whose `dateHint` falls within the period's date range. Passages with null `dateHint` go to ALL period discovery calls (they may be relevant anywhere).

For L1/L2 discovery calls: all passages are available (the calls are per-subject).

For prose calls at any layer: passages relevant to the specific item. For events, passages whose `dateHint` falls near the event's `when` and whose text contains any participant entity name or alias (string match against inventory aliases). For goals/beliefs/fears, passages whose text mentions the holder entity or any related-event participant. Relevance is determined by entity name/alias string matching against inventory data — not semantic similarity.

---

## Condensation Format

Each layer condenses its output for the next layer's discovery call. The condensation must preserve semantic content for discovery while fitting in context.

### L0 → L1 condensation (events → inner state discovery)

Per event:
```
event:<id> | <when> | <description>
  participants: <entity-ref-1> (<role>), <entity-ref-2> (<role>)
  psych: felt:<top-3-by-evidence-weight> | pattern:<first> | mechanism:<first>
```

~4-5 lines per event. For a Darwin-scale subject with 75 events: ~375 lines (~10-15k tokens).

**Selection criterion for psych items:** Top 3 `felt` items by evidence-weight (if available), falling back to document order. First `pattern` and first `mechanism` by document order. This addresses the condensation bias concern (R1-06) — evidence-weight is a semantic signal, not a production-order artifact.

### L0+L1 → L2 condensation (events + inner states → pattern discovery)

L0 condensation (same as above) plus per L1 item:
```
<type>:<id> | <content> | holder:<entity-ref> | scope:<life|period-ref>
  related-events: <event-id-1>, <event-id-2>
```

~3 lines per L1 item. Total for L2 discovery: ~375 (L0) + ~90 (L1) = ~465 lines (~15-20k tokens).

---

## LLM Call Mechanics

**"Fresh LLM" means:** Each prose call uses `ChatModel.chat()` with a new `ChatRequest` containing only the system prompt and one user message — no prior turns. This is what `BiomlGenerator` already does. No `AgentProvider` pooling or context clearing is needed; `ChatModel` calls are stateless by design.

**System prompts differ between discovery and prose calls.** Discovery calls receive an analytical system prompt ("enumerate all events for this period..."). Prose calls receive a narrative system prompt (the existing `BIOML_SYSTEM_PROMPT` adapted for single-item generation).

**Retry logic:** Per-call retry up to 3 attempts on:
- Invalid BioML (fails `BiomlParser.validate()`)
- Empty or null response
- Minimum-content quality check failure (see §Quality Checks)

---

## Quality Checks

Each prose call's output is checked for minimum content before acceptance. These checks fire retry, not just validation.

| Call type | Minimum content |
|---|---|
| Event | ≥1 `@participant` block; at least one participant has ≥1 `felt` item |
| Goal | Non-empty `content`; non-empty `holder` |
| Belief | Non-empty `content`; non-empty `holder`; non-empty `confidence` |
| Fear | Non-empty `content`; non-empty `holder` |
| Reflection | Non-empty `content`; non-empty `holder` |
| Relationship | Non-empty `target`; non-empty `type`; ≥1 `felt` item in psych |

These address the BiomlParser.validate() short-circuit issue (R1-01) — syntactically valid but psychologically empty fragments are caught and retried.

---

## Result Merging

The orchestrator merges fragments into one valid BioML document via deterministic code.

**Assembly order:**
1. `@bioml` header (subject, version, sources, `pipeline-status: seed: complete`)
2. `@period` blocks containing `@event` sub-blocks (from L0, chronologically ordered within periods)
3. `@goal` blocks (from L1)
4. `@belief` blocks (from L1)
5. `@fear` blocks (from L1)
6. `@reflection` blocks (from L2)
7. `@relationship` blocks (from L2)

Entity blocks (`@entity`) are NOT generated — they come from inventory compilation.

**Reference validation:**
- Entity refs: all must resolve to inventory entities
- Event ID refs: all must resolve to L0 event IDs (in L1/L2 `related-events`)
- Period refs: all must resolve to L0 period IDs
- Unresolved refs are flagged for the import loop

**Post-merge:** `BiomlParser.validate()` on the complete document. Then existing seed restructure phase (D13) runs for cross-period event deduplication via timeline + entity participant overlap pre-filter → LLM merge review.

---

## Concurrency

**Bounded parallelism.** The orchestrator uses a configurable concurrency limit (default: 10 concurrent prose calls). Calls are submitted to a bounded executor; back-pressure prevents exceeding the limit.

**Within-layer parallelism:**
- L0: All period discovery calls run in parallel. Within each period, all event prose calls run in parallel (bounded by concurrency limit across all periods).
- L1: All item prose calls run in parallel (after single discovery call completes).
- L2: All item prose calls run in parallel (after single discovery call completes).

**Cross-layer ordering:** L0 must complete before L1 discovery. L1 must complete before L2 discovery. This is a 3-barrier DAG: L0 → L1 → L2 → merge.

**Latency estimate (Darwin-scale, 10 concurrent, ~3s per call):**

| Step | Calls | Batches at 10 concurrent | Time |
|---|---|---|---|
| L0 discovery | 5 | 1 | ~3s |
| L0 prose | ~75 | 8 | ~24s |
| L1 discovery | 1 | 1 | ~3s |
| L1 prose | ~30 | 3 | ~9s |
| L2 discovery | 1 | 1 | ~3s |
| L2 prose | ~15 | 2 | ~6s |
| Merge + validate | — | — | ~1s |
| **Total** | **~127** | | **~49s** |

Actual latency depends on API tier rate limits. At constrained tiers, effective concurrency may be lower than 10, increasing total time proportionally.

---

## Checkpointing

L0 is naturally checkpointable per period — each period's events are independent. If the orchestrator crashes during L0, completed periods' events are retained and only incomplete periods need re-running.

L1 and L2 calls are individually independent — each prose call can be retried without affecting others. Re-running discovery after a crash produces equivalent items (same events/goals/beliefs, possibly with minor wording differences — the LLM is non-deterministic, but the structural output is stable given the same input).

The orchestrator maintains in-memory state: which calls are complete, which are in-flight, which failed. For long-running subjects, this state can be serialised to disk at layer boundaries (after L0 complete, after L1 complete) for crash recovery.

---

## API Surface

The existing API:
```java
public String generateBioml(String inventoryJson, String period,
                            List<Passage> sourcePassages)
```

The new API:
```java
public class OrchestratedBiomlGenerator {
    
    OrchestratedBiomlGenerator(ChatModel chatModel)
    
    String generate(String inventoryJson,
                    List<PeriodSpec> periods,
                    List<Passage> sourcePassages)
}

record PeriodSpec(String id, String dateRange, String description) {
}
```

Returns: a complete BioML document (events + cognitive entries + reflections + relationships) for the subject. The caller no longer iterates over periods — the orchestrator handles period decomposition internally.

The old `BiomlGenerator` is retained for backward compatibility and testing (single-period monolithic generation). The orchestrator delegates to it only if configured to do so (feature flag for A/B comparison).

---

## Integration with Downstream Pipeline

Nothing downstream changes:
- **BiomlCompiler:** Reads valid BioML → compiles to connectome. Unchanged.
- **GenerationPipeline (MindMapExtractor):** Works on compiled connectome. Unchanged.
- **Seed restructure (D13):** Runs on orchestrator output. Unchanged.
- **Gestation cycles 1-2:** Discover developmental dimensions from enriched connectome. Unchanged — but receives richer input graph.
- **Gestation cycle 3 (annotation):** Adds computed overlays. Unchanged.
- **Import loop:** Feeds gaps back. Unchanged.

The only change is at the generation boundary: `OrchestratedBiomlGenerator.generate()` replaces N calls to `BiomlGenerator.generateBioml()`.

---

## References

- [BioML spec D10/D13/D14/D15](docs/specs/issue-1391-bioml/2026-12-15-bioml-design.md) — seed generation, scope identification, prose-only seed, theme discovery in gestation
- [Pipeline audit Goal 5 / F3](docs/specs/issue-1414-pipeline-design-audit/2026-12-21-pipeline-design-audit.md) — mode separation architecture, two-pass extraction problem
- [Spike #1441](generation-pipeline/src/main/java/io/casehub/neocortex/generation/SituationBrief.java) — SituationBrief, SituationBriefAssembler, ModeSeparationSpikeTest
- [STATUS.md golden brief finding](docs/research/STATUS.md) — "three plain sentences are enough"
- [BiomlGenerator.java](generation-pipeline/src/main/java/io/casehub/neocortex/generation/bioml/BiomlGenerator.java) — current monolithic architecture
- [BiomlBlock.java](generation-pipeline/src/main/java/io/casehub/neocortex/generation/bioml/BiomlBlock.java) — content type taxonomy
- [BiomlParser.java](generation-pipeline/src/main/java/io/casehub/neocortex/generation/bioml/BiomlParser.java) — validation logic
- [Decision review R1-01 through R1-13](reviews/casehub-slots/issue-1442-decision-20261228-060858/) — adversarial review findings
