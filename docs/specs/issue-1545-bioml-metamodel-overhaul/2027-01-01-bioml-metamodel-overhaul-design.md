# BioML Metamodel Overhaul — Design Spec (R2)

**Issue:** #1545
**Date:** 2027-01-01 (revised after R1 adversarial review)
**Subsumes:** #1512 (canonical attribute emission)

## Problem

The BioML compilation path produces memories with zero canonical attributes. The Python extraction pipeline achieves 100% coverage on `event-type`, 70% on `period`, 40% on `related-entities`/`mentioned-entities`. The Java BiomlCompiler emits only mechanical identifiers (`event-id`, `when`, `role`, `where`, `source`). Downstream consolidation and gestation phases that read memory domains, types, and entity relationships operate on unclassified data.

Beyond parity: the BioML metamodel lacks semantic classification axes that the literature shows are valuable for biographical reasoning. Every classification axis pre-computed at the right pipeline stage saves the LLM from re-deriving it later. The metamodel is a semantic index — its richness directly determines reasoning quality.

## Design Principle: Classify at the Right Stage

The biographical pipeline has distinct stages with different strengths:

| Stage | Strength | Classification role |
|---|---|---|
| **Authoring** | Rich psychological content, narrative depth | Produce content. Minimal structural overhead. |
| **Compilation** | Deterministic, fast, structural | Classify what the document structure already encodes (event-type, period, entities) |
| **Consolidation/Gestation** | Full context, cross-event sequences, measurable | Classify what requires judgment and context (narrative significance, thematic dimensions, arcs) |

This spec applies that principle: the compiler emits what the structure tells it (Layer 1). The attribute vocabulary is defined for future consolidation phases (Layer 2). Authoring prompts are unchanged — the authoring LLM focuses on psychological richness, not categorical tagging.

## Solution

### Layer 1: Compiler enrichment (this issue)

#### 1a. Hierarchical context carrier — MemoryScope

A `MemoryScope` record captures enclosing temporal and entity context and flows down the compilation hierarchy (period → event → participant → psych). Each compilation method builds a scope from its context and passes it to children.

**MemoryScope fields:**
- `period` — temporal context (`event.when()` or `period.dateRange()`)
- `relatedEntities` — typed canonical names from `relates` and `participants`
- `mentionedEntities` — all typed entity names in scope
- `developmentalPeriod` — derived from date + entity birth year when available

#### 1b. Event-type classification (rule-based, deterministic)

Event-type is the fine-grained classification consumed by consolidation phases (`ExperienceConsolidationPhase.graduatedNode()`, `DriveAdaptationPhase`, `BeliefRevisionPhase`, `CbrCachingSituationDecorator`). It is distinct from `MemoryDomain` — domain is the coarse routing bucket; event-type is the semantic classifier within that bucket.

| Memory source | Event-type | Domain | Rationale |
|---|---|---|---|
| `compileEvent` participant/no-participant | `observation` | EXPERIENCE | Conway event-specific knowledge |
| psych `felt` | `mood-snapshot` | MOOD | Direct emotional state at a moment |
| psych `patterns`/`mechanisms`/`triggers` | `reflection` | REFLECTION | McAdams autobiographical reasoning |
| psych `behavioral` | `observation` | EXPERIENCE | Observable behavior |
| `compileCognitive` | `reflection` | REFLECTION/RELATIONSHIP | McAdams Level 2 characteristic adaptation |
| `compileTheme` | `reflection` | REFLECTION | McAdams Level 3 narrative theme |
| `compilePeriod`/`compilePeriodMemories` | `observation` | EXPERIENCE | Conway general event description |

**New event-type values:** `mood-snapshot` and `reflection` are new. Memories with these values already route to MOOD and REFLECTION domains respectively, which consolidation handles separately. Consolidation phases that switch on event-type should treat unknown values gracefully — verify during implementation that `DefaultGraduationClassifier` doesn't error on these values.

**Existing value alignment:** The Python pipeline uses `formative-experience`. The Java consolidation code uses `formative`. Standardise on `formative-experience` — update existing test fixtures and the graduation classifier to use the hyphenated form.

#### 1c. Period semantics by content type

| Content type | Period attribute | Rationale |
|---|---|---|
| Events | `event.when()` | The happening has a date |
| Period descriptions | `period.dateRange()` | The span has dates |
| Psych blocks | Inherited from enclosing event/period | The observation is about a dated happening |
| Psych blocks on entities (no period) | Empty | No temporal context available |
| Cognitives | Empty | Stances have temporal *scope*, not *moment* (McAdams Level 2) |
| Themes | Empty | Cross-cutting narrative patterns |

**Condition for cognitive.periods:** If a future issue compiles `cognitive.periods()`, events within those periods DO have temporal moments and inherit period normally. The datelessness rule applies to the cognitive node itself, not to events nested within it.

#### 1d. Typed entity resolution

All entity types (person, place, concept, activity, organisation) are resolved to canonical names with type tags for `related-entities` and `mentioned-entities`.

**Format:** `"Charles Darwin[person], Bahia[place], Uniformitarianism[concept]"`

**Rationale:** Typed references preserve both the entity relationship and the type information. Downstream consumers benefit:
- CBR Jaccard similarity can weight person matches higher than place matches
- LLM reasoning can filter by entity type ("what people were involved?")
- Type tags are regular and easy to strip if not needed

**Resolution scope:** `event.relates()` + `event.participants()` + `cognitive.holder()` + `theme.relates()` + `theme.manifestsIn()`. All resolved through `CompileContext.resolveCanonicalName()`, extended to return the entity's subgraph type alongside the name.

#### 1e. Birth year on entity, developmental-period derivation

Birth year is a biographical fact about the subject entity, stored as a MindMap node property during `compileEntity`. The BioML format adds an optional `born` field to `@entity` blocks:

```
@entity charles-darwin
  type: person
  canonical: Charles Robert Darwin
  born: 1809
```

During event/period compilation, developmental-period is derived by:
1. Look up subject entity's node in MindMap
2. Read `born` property
3. Parse year from `event.when()` or `period.dateRange()`
4. Compute age = year - born
5. Map: 0-12 → `childhood (0-12)`, 13-17 → `adolescence (13-17)`, 18-30 → `early_adulthood (18-30)`, 30+ → `adulthood (30+)`

Returns null when born is unavailable or date is unparseable.

### Layer 2: Attribute vocabulary definition (this issue — vocabulary only, no population)

Define canonical attribute keys and engram serializer mappings for McAdams dimensions. These attributes exist in the vocabulary but are NOT populated by the compiler or authoring prompts. They are targets for a future McAdams classification consolidation phase.

**Attribute keys added to ExperienceAttributeKeys:**

| Key | Type | Values | Populated by | McAdams source |
|---|---|---|---|---|
| `narrative-role` | String | high-point, low-point, turning-point, wisdom-event, moral-event | Consolidation phase (future) | §4.3 nuclear episodes |
| `agency-themes` | Pipe-separated | self-mastery, status-victory, achievement, empowerment | Consolidation phase (future) | §4.4 |
| `communion-themes` | Pipe-separated | love-friendship, dialogue, caring, unity | Consolidation phase (future) | §4.4 |
| `narrative-arc` | String | redemption, contamination | Consolidation phase (future) — applied at period level | §4.5 |

**Pipe-separated format:** `"self-mastery|achievement"` — each value is a discrete entry. Consumers split on `|`. This avoids comma ambiguity and aligns with CBR `CategoricalList` expectations.

**Narrative-arc is period-level, not event-level.** McAdams defines redemption/contamination as narrative sequences spanning multiple events. The consolidation phase observes event sequences within a period and classifies the period's arc. Per-event arc classification produces false positives (a single event with a positive outcome isn't redemption — redemption requires prior suffering context).

### Layer 3: Cognitive kind vocabulary (this issue)

Two new `kind` values for `@cognitive` blocks:

**`imago`** — An idealized self-personification. "The scientist", "the caretaker", "the survivor." Not a trait, not a propositional belief — a narrative self-character. McAdams argues adults integrate divergent social roles into imagoes in early adulthood.

**`generativity-script`** — An imagined future arc of contribution. Richer than `@goal` — an anticipated narrative chapter, not a single objective.

**Known limitation:** The `@cognitive` record (kind, content, holder, confidence) can't capture imago-specific structure (archetype, traits, activation contexts). Free-form `content` is sufficient for initial use. If imagoes prove valuable and need richer structure, a dedicated `@imago` block type with dedicated fields is the right evolution — file as follow-on.

### Format example

```
@bioml
  version: 0.4
  subject: charles-darwin
  subject-name: Charles Robert Darwin
  sources: Autobiography, Beagle Diary

@entity charles-darwin
  type: person
  canonical: Charles Robert Darwin
  born: 1809

@entity bahia
  type: place
  canonical: Bahia

@entity beagle-voyage
  type: activity
  canonical: Beagle Voyage

@period beagle-south-america (1832-02 to 1835-10)
  @event bahia-first-tropical-landfall
    when: 1832-02-29
    where: bahia-brazil
    relates: beagle-voyage, bahia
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
    specimens during the Beagle, facts for twenty years before publishing."
  holder: charles-darwin
```

### Compilation output

The event above compiles to a participant memory with:

| Attribute | Value | Source |
|---|---|---|
| `event-type` | `observation` | Rule-based: event participant → observation |
| `period` | `1832-02-29` | Direct: `event.when()` |
| `related-entities` | `Beagle Voyage[activity], Bahia[place]` | Typed resolution from `relates` |
| `mentioned-entities` | `Charles Robert Darwin[person], Beagle Voyage[activity], Bahia[place]` | Participants + relates |
| `developmental-period` | `early_adulthood (18-30)` | 1832 − 1809 = 23 |
| `narrative-role` | *(empty — populated by future consolidation)* | |
| `agency-themes` | *(empty)* | |

The psych `felt` block → separate MOOD memory: `event-type: mood-snapshot`, `period: 1832-02-29` (inherited)

The psych `pattern` block → REFLECTION memory: `event-type: reflection`, `period: 1832-02-29` (inherited)

The `@goal` → REFLECTION memory: `event-type: reflection`, `period:` (empty — stance)

The `@cognitive kind: imago` → REFLECTION memory: `event-type: reflection`, `kind: imago`

## Files changed

| File | Change |
|---|---|
| `memory-api/.../ExperienceAttributeKeys.java` | Add PERIOD, DEVELOPMENTAL_PERIOD, SITUATION_TYPES, NARRATIVE_ROLE, AGENCY_THEMES, COMMUNION_THEMES, NARRATIVE_ARC |
| `generation-pipeline/.../BiomlBlock.java` | Add `born` to Entity record |
| `generation-pipeline/.../BiomlParser.java` | Parse `born` on entity blocks |
| `generation-pipeline/.../BiomlCompiler.java` | Add MemoryScope, applyScope, typed entity resolution, restructure all memory creation paths |
| `generation-pipeline/.../MemoryScope.java` | New: hierarchical context carrier |
| `memory-seeding/.../EngramSerializer.java` | Add mappings for all new attribute keys |
| `biographies/darwin/*.bioml` | Add `born: 1809` to darwin entity |

**NOT changed:** `ProsePrompts.java` — authoring prompts stay as-is. McAdams classification is a consolidation responsibility.

## Success criteria

| Metric | Target |
|---|---|
| `event-type` coverage | ≥90% of memories |
| `period` coverage | ≥70% of happening memories (events + periods) |
| `related-entities` coverage (typed) | ≥30% of memories with relates data |
| `mentioned-entities` coverage (typed) | ≥30% of memories with participant data |
| `developmental-period` present | Where birth year is known and date is parseable |
| McAdams vocabulary keys | Defined in ExperienceAttributeKeys + EngramSerializer |
| Existing consolidation phases | Handle new event-type values gracefully |
| All existing tests | Pass |

## What this does NOT include

- **Populating McAdams attributes** — vocabulary defined, population is a consolidation phase (follow-on issue)
- **Compiling `cognitive.periods()`** — separate issue; additive capability
- **Causal edge types** (causes, enables, prevents) — MindMap edge vocabulary, separate issue
- **Confidence trajectory on stances** — runtime evolution, not compilation
- **Prospective indexing** — retrieval enhancement, separate issue
- **Dedicated `@imago` block type** — follow-on if imagoes prove valuable and need richer structure
- **Updating authoring prompts** — authoring stays focused on content richness

## Open questions

1. **Will `DefaultGraduationClassifier` handle `mood-snapshot` and `reflection` event-type values?** These enter memories whose domain already segregates them. Verify during implementation that no consolidation phase errors on unknown event-type values.

2. **Should `formative` be renamed to `formative-experience` globally?** The Python pipeline uses `formative-experience`. The Java code uses `formative`. Standardising avoids the engram comparison gap. This is a small rename but touches test fixtures and graduation scorer code.

3. **Typed entity ref format: `Name[type]` vs `type:Name` vs separate attributes?** `Name[type]` is human-readable and grep-friendly. `type:Name` is more conventional for prefixed formats. Separate `related-persons`, `related-places` proliferates attributes. Current recommendation: `Name[type]` — easy to parse, easy to strip.

## References

- Conway, M.A., Pleydell-Pearce, C.W. (2000). Autobiographical memories in the self-memory system. *Psychological Review*, 107(2), 261-288.
- McAdams, D.P. (1993). *The Stories We Live By*. Guilford Press.
- McAdams, D.P. (2001). The psychology of life stories. *Review of General Psychology*, 5(2), 100-122.
- McAdams, D.P. (2006). *The Redemptive Self*. Oxford University Press.
- `docs/research/2027-01-01-bioml-metamodel-literature.md` — full literature survey
- `docs/specs/issue-1391-bioml/2026-12-15-bioml-design.md` — original BioML format spec
- R1 adversarial review — 11 issues, key findings: authoring-vs-consolidation, born-on-entity, typed entity refs, narrative-arc sequence semantics, formative duplication
- `generation-pipeline/.../BiomlCompiler.java` — current compiler
- `memory-api/.../ExperienceAttributeKeys.java` — existing attribute keys
- `memory-seeding/.../EngramSerializer.java:29-35` — attribute-to-JSON mappings
- `ExperienceConsolidationPhase.graduatedNode()` — existing event-type consumer
