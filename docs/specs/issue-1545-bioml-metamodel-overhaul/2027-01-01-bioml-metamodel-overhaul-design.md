# BioML Metamodel Overhaul — Design Spec

**Issue:** #1545
**Date:** 2027-01-01
**Subsumes:** #1512 (canonical attribute emission)

## Problem

The BioML compilation path produces memories with zero canonical attributes. The Python extraction pipeline achieves 100% coverage on `event-type`, 70% on `period`, 40% on `related-entities`/`mentioned-entities`. The Java BiomlCompiler emits only mechanical identifiers (`event-id`, `when`, `role`, `where`, `source`). Downstream consolidation and gestation phases that read memory domains, types, and entity relationships operate on unclassified data.

Beyond parity: the BioML metamodel lacks semantic classification axes that the literature shows are valuable for biographical reasoning. Every classification axis pre-computed at authoring time saves the LLM from re-deriving it during gestation. The metamodel is a semantic index — its richness directly determines reasoning quality.

## Solution

Three layers of enrichment:

### Layer 1: Hierarchical context carrier (compiler restructure)

Introduce a `MemoryScope` record that captures the enclosing temporal and entity context and flows down the BioML compilation hierarchy (period → event → participant → psych). Each compilation method builds a scope from its context and passes it to children.

**MemoryScope fields:**
- `period` — temporal context (`event.when()` or `period.dateRange()`)
- `relatedEntities` — canonical names of entities in `relates` and `participants`
- `mentionedEntities` — all entity names in scope
- `developmentalPeriod` — derived from date + `Header.born` when available

**Event-type classification (rule-based, deterministic):**

| Memory source | Event-type | Rationale (McAdams/Conway) |
|---|---|---|
| `compileEvent` participant/no-participant | `observation` | Conway event-specific knowledge |
| psych `felt` | `mood-snapshot` | Direct emotional state |
| psych `patterns`/`mechanisms`/`triggers` | `reflection` | McAdams autobiographical reasoning |
| psych `behavioral` | `observation` | Observable behavior |
| `compileCognitive` | `reflection` | McAdams Level 2 characteristic adaptation |
| `compileTheme` | `reflection` | McAdams Level 3 narrative theme |
| `compilePeriod`/`compilePeriodMemories` | `observation` | Conway general event description |

**Period semantics by content type:**

| Content type | Period attribute | Rationale |
|---|---|---|
| Events | `event.when()` | The happening has a date |
| Period descriptions | `period.dateRange()` | The span has dates |
| Psych blocks | Inherited from enclosing event/period | The observation is about a dated happening |
| Cognitives (goals/beliefs/fears) | Empty | Stances have temporal *scope*, not temporal *moment* (McAdams Level 2) |
| Themes | Empty | Cross-cutting narrative patterns (McAdams Level 3 themes) |

**Entity resolution:** All entity types (person, place, concept, activity, organisation) are resolved to canonical names for `related-entities` and `mentioned-entities`. The mindmap has 357 nodes across 8 subgraph types; resolving only people would lose 60% of entity relationships.

### Layer 2: McAdams narrative classification (format + authoring enrichment)

Four new optional fields on `@event` blocks, grounded in McAdams' narrative identity model:

**`narrative-role`** — episode significance, orthogonal to event-type:

| Value | McAdams source | Definition |
|---|---|---|
| `high-point` | Nuclear episode | Most wonderful, uplifting moment |
| `low-point` | Nuclear episode | Most distressing, devastating moment |
| `turning-point` | Nuclear episode | Fundamental identity/worldview shift |
| `wisdom-event` | Nuclear episode | Displayed profound judgment |
| `moral-event` | Nuclear episode | Ethical dilemma or spiritual awakening |
| `formative-experience` | Nuclear episode + developmental | Shaped personality, coping, worldview |

**`agency-themes`** — comma-separated, scored per episode:

| Sub-theme | Definition |
|---|---|
| `self-mastery` | Striving to master or gain control over the self |
| `status-victory` | Attaining heightened status, recognition, or triumph |
| `achievement` | Accomplishing tasks, taking on responsibility |
| `empowerment` | Being enlarged or made stronger by the event |

**`communion-themes`** — comma-separated, scored per episode:

| Sub-theme | Definition |
|---|---|
| `love-friendship` | Experiencing love, friendship, intimate connection |
| `dialogue` | Reciprocal, non-instrumental interpersonal communication |
| `caring` | Providing or receiving care, assistance, nurturance |
| `unity` | Sense of community, belonging, being part of something larger |

**`narrative-arc`** — valence trajectory of the event:

| Value | Definition |
|---|---|
| `redemption` | Negative state → positive outcome |
| `contamination` | Positive state → overwhelmingly negative outcome |
| `stability` | No valence shift |

These fields are populated by LLM classification during BioML authoring (not compilation). The compiler passes them through as memory attributes. The EngramSerializer maps them to engram JSON.

### Layer 3: Cognitive kind vocabulary expansion

Two new `kind` values for `@cognitive` blocks (no format change — `kind` is already free-form):

**`imago`** — An idealized self-personification. Not a trait, not a role — a narrative character the subject uses to represent an aspect of themselves. "The scientist", "the caretaker", "the survivor." McAdams argues adults integrate divergent social roles into imagoes in early adulthood.

**`generativity-script`** — An imagined future arc of contribution. Richer than `@goal` — it's an anticipated narrative chapter, not a single objective. How the subject plans to give back, leave a legacy, or contribute to the next generation.

### Format example

```
@bioml
  version: 0.4
  subject: charles-darwin
  subject-name: Charles Robert Darwin
  born: 1809
  sources: Autobiography, Beagle Diary

@period beagle-south-america (1832-02 to 1835-10)
  @event bahia-first-tropical-landfall
    when: 1832-02-29
    where: bahia-brazil
    narrative-role: high-point
    agency-themes: empowerment
    communion-themes: unity
    narrative-arc: redemption
    relates: beagle-voyage, alexander-von-humboldt
    description: Darwin's first encounter with a tropical forest.
    @participant charles-darwin
      role: naturalist
      psych
        felt: ecstatic wonder, vindication
        pattern: literary expectation → lived experience → deepened commitment
        mechanism: months of seasickness → transcendent aesthetic experience
        trigger: density of tropical vegetation matching Humboldt's prose

@goal geological-reputation
  content: "Establish myself as a serious geologist"
  holder: charles-darwin
  confidence: stated

@cognitive darwin-the-collector
  kind: imago
  content: "The obsessive collector — beetles in childhood, fossils and
    specimens during the Beagle, facts for twenty years before publishing.
    Comprehensive accumulation as both method and identity."
  holder: charles-darwin
```

### Compilation output

The event above compiles to a memory with:

| Attribute | Value | Source |
|---|---|---|
| `event-type` | `observation` | Rule-based: event participant → observation |
| `period` | `1832-02-29` | Direct: `event.when()` |
| `related-entities` | `Beagle Voyage, Alexander von Humboldt` | Resolved from `relates` |
| `mentioned-entities` | `Charles Robert Darwin, Beagle Voyage, Alexander von Humboldt` | Participants + relates |
| `developmental-period` | `early_adulthood (18-30)` | 1832 − 1809 = 23 |
| `narrative-role` | `high-point` | Passthrough from event field |
| `agency-themes` | `empowerment` | Passthrough from event field |
| `communion-themes` | `unity` | Passthrough from event field |
| `narrative-arc` | `redemption` | Passthrough from event field |

The psych `felt` block compiles to a separate mood-domain memory with:
- `event-type: mood-snapshot`
- `period: 1832-02-29` (inherited from enclosing event)

The psych `pattern` block compiles to a reflection-domain memory with:
- `event-type: reflection`
- `period: 1832-02-29` (inherited)

The `@goal` compiles to a reflection-domain memory with:
- `event-type: reflection`
- `period:` (empty — stance, not happening)

The `@cognitive kind: imago` compiles to a reflection-domain memory with:
- `event-type: reflection`
- `period:` (empty)
- `kind: imago`

## Files changed

| File | Change |
|---|---|
| `memory-api/.../ExperienceAttributeKeys.java` | Add PERIOD, DEVELOPMENTAL_PERIOD, SITUATION_TYPES, NARRATIVE_ROLE, AGENCY_THEMES, COMMUNION_THEMES, NARRATIVE_ARC |
| `generation-pipeline/.../BiomlBlock.java` | Add narrativeRole, agencyThemes, communionThemes, narrativeArc to Event record |
| `generation-pipeline/.../BiomlDocument.java` | Add born to Header record |
| `generation-pipeline/.../BiomlParser.java` | Parse born, narrative-role, agency-themes, communion-themes, narrative-arc |
| `generation-pipeline/.../BiomlCompiler.java` | Add MemoryScope, applyScope, restructure all memory creation paths |
| `generation-pipeline/.../MemoryScope.java` | New: hierarchical context carrier |
| `generation-pipeline/...orchestrator/ProsePrompts.java` | Add McAdams classification instructions to EVENT_SYSTEM; add imago/generativity-script to cognitive prompts |
| `memory-seeding/.../EngramSerializer.java` | Add mappings for new attribute keys |

## Success criteria

| Metric | Target |
|---|---|
| `event-type` coverage | ≥90% of memories |
| `period` coverage | ≥70% of happening memories (events + periods) |
| `related-entities` coverage | ≥30% of memories with relates data |
| `mentioned-entities` coverage | ≥30% of memories with participant data |
| All existing tests | Pass |
| Full build | Green |

McAdams fields (narrative-role, agency/communion, narrative-arc) are author-populated — they will be empty on existing Darwin BioML until re-authored. Coverage of these fields is not a gate for this issue; the gate is that they flow through the pipeline when present.

## What this does NOT include

- **Compiling `cognitive.periods()`** — cognitives can contain sub-periods but `compileCognitive` ignores them. Separate issue; additive capability.
- **Causal edge types** (causes, enables, prevents) — MindMap edge vocabulary change, separate issue.
- **Confidence trajectory on stances** — runtime evolution, not biographical compilation.
- **Prospective indexing** — retrieval enhancement, separate issue.
- **Autobiographical reasoning level** — consolidation maturity classifier, separate issue.
- **Narrative coherence metric** — quality metric, separate issue.

## Open questions

1. **Will LLMs classify McAdams dimensions reliably?** Agency/communion achieves ~0.80 inter-rater reliability with trained human coders. LLM reliability is unknown. This is an empirical question answered by re-running the authoring pipeline and measuring classification consistency.

2. **Is per-event narrative-arc correct, or should it be per-sequence?** McAdams codes redemption/contamination across an entire life story episode, which may span multiple events. Per-event is simpler and sufficient for indexing; per-sequence can be derived by aggregating. But if per-event proves too granular, this may need revision.

3. **Should `formative-experience` be in both `event-type` and `narrative-role`?** It currently appears in both taxonomies. In `event-type` it means "the Python extraction classified this as formative." In `narrative-role` it means "the author classified this as shaping personality." They're different signals from different sources, so keeping both is intentional — but it may confuse consumers.

## References

- Conway, M.A., Pleydell-Pearce, C.W. (2000). The construction of autobiographical memories in the self-memory system. *Psychological Review*, 107(2), 261-288.
- McAdams, D.P. (1993). *The Stories We Live By*. Guilford Press.
- McAdams, D.P. (2001). The psychology of life stories. *Review of General Psychology*, 5(2), 100-122.
- McAdams, D.P. (2006). *The Redemptive Self*. Oxford University Press.
- `docs/research/2027-01-01-bioml-metamodel-literature.md` — full literature survey
- `docs/specs/issue-1391-bioml/2026-12-15-bioml-design.md` — original BioML format spec
- `generation-pipeline/.../BiomlCompiler.java` — current compiler (all memory creation paths)
- `generation-pipeline/.../BiomlBlock.java` — current block type definitions
- `generation-pipeline/...orchestrator/ProsePrompts.java` — current authoring prompts
- `memory-api/.../ExperienceAttributeKeys.java` — existing attribute key constants
- `memory-seeding/.../EngramSerializer.java:29-35` — existing attribute-to-JSON mappings
