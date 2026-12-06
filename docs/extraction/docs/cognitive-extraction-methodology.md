# Cognitive Extraction Methodology

A prescriptive, checklist-driven methodology for extracting a complete cognitive model from biographical source material. This document defines the process — what to do, in what order, with what checklist. It is designed to be executable by a subagent with no prior context.

**Companion document:** `cognitive-model-reference.md` — defines the model types and values referenced here.

---

## 0. Biography Source Authoring

The extraction pipeline processes source text — it cannot extract what the source does not contain. When authoring a biography for cognitive extraction, the source document determines the ceiling of the resulting cognitive model. A biography rich in emotional episodes, moral reasoning, relationship dynamics, and internal conflict produces a dense, high-fidelity engram. A flat chronological narrative produces an impoverished one.

This section applies to **LLM-authored** biographies (fictional characters, synthetic test subjects) and to **authored reconstructions** of historical figures. For pre-existing biographical texts being fed into the pipeline, these are quality assessment criteria rather than authoring instructions.

### 0.1 Passage Architecture

The source document is a markdown file structured as numbered sections with `---` separators. Each section becomes one passage after chunking. Aim for **at least 15 passages** of **300–600 words** each, totaling **at least 8,000 words**. There is no upper limit — if a subject's life warrants 30 passages and 20,000 words, write them. Every passage that covers a distinct episode or dimension adds extraction value. The constraint is depth per passage (don't pad), not total volume.

**Chronological spine:** Passages follow the subject's life chronologically. Each passage covers a coherent period, episode, or thematic strand — not a calendar year. A decade of quiet routine is one passage; a single crisis day can be its own passage.

### 0.2 Cognitive Richness Dimensions

Every passage should be **thick** — rich enough for the extraction pipeline to find material across multiple cognitive dimensions. A passage that only narrates external events ("X happened, then Y happened") is thin. A passage that shows the subject's inner response — what they felt, what they concluded, what it changed in them — is thick.

The extraction pipeline looks for material along these dimensions. A good biography provides natural material for all of them:

| Dimension | What the pipeline extracts | What the source must contain |
|-----------|---------------------------|------------------------------|
| **Affect (PAD)** | Pleasure, arousal, dominance per episode | Emotional language: how the subject felt, not just what happened |
| **OCC emotions** | 22 discrete emotion types (joy, distress, pride, shame, gratitude, anger, etc.) | Episodes that evoke specific emotions — not "was upset" but the particular quality of the feeling |
| **SEC appraisal** | Relevance, novelty, conduciveness, controllability, agency | Episodes showing the subject evaluating a situation: is this relevant? Can I control it? Is it good or bad for my goals? |
| **Action tendencies** | Approach, avoidance, fight, flight, freeze, submission, dominance, attending, interrupting | Behavioral responses to emotional situations — what the subject did or wanted to do |
| **Drive impact** | Curiosity, competence, affiliation, autonomy | Episodes affecting the subject's core motivational drives |
| **CAPS inputs** | Threat cues, reward signals, social context, goal obstruction | Situations that activate personality-level processing |
| **Goal system** | Aspirations, obstacles, progress, abandonment | Explicit and implied goals — what the subject wanted, pursued, was blocked from, gave up on |
| **Relationships** | Trust, intimacy, conflict, power dynamics, BDI (beliefs-desires-intentions about others) | Interaction scenes with specific people showing how the subject perceived, felt about, and acted toward them |
| **Cognitive distortions** | All-or-nothing thinking, catastrophizing, personalization, etc. | Moments of biased reasoning — the subject drawing conclusions that reveal systematic thinking patterns |
| **Moral reasoning** | Moral foundations (care/harm, fairness, loyalty, authority, sanctity) | Ethical dilemmas, moral choices, judgments about right and wrong |
| **Defense mechanisms** | Sublimation, intellectualization, denial, projection, etc. | How the subject coped with threatening or painful material |
| **Theory of mind** | What the subject believed others were thinking/feeling | Scenes showing the subject reading or misreading other people |
| **Cultural context** | Norms, expectations, social structures | The world the subject inhabited — what was expected, what was forbidden, what was valued |
| **Sub-thoughts** | Affect-observations, causal inferences, evaluations, intentions, self-reflections, associations, concerns | Inner monologue or reconstructed internal processing during key moments |
| **Habituation** | Repeated exposure, pattern changes | How responses to recurring stimuli changed over time |

### 0.3 Passage Types for Full Coverage

A cognitively complete biography includes passages of these types. Not every passage must be a different type, but the full set should be represented:

| Passage type | What it provides | Example |
|-------------|-----------------|---------|
| **Formative episode** | Childhood/early experiences that shaped the subject | A parent's death, a first success, an early trauma |
| **Relationship arc** | Deep interaction with a specific person over time | A mentorship, a marriage, a rivalry, a betrayal |
| **Moral crisis** | A situation forcing an ethical choice | Choosing between safety and justice, loyalty and truth |
| **Achievement/mastery** | Pursuit and attainment of a skill or goal | Training, practice, breakthrough, recognition |
| **Loss/failure** | Defeat, disappointment, grief | Death of a loved one, a project that failed, a reputation destroyed |
| **Internal conflict** | Competing drives, desires, or values | Duty vs desire, ambition vs relationships, public role vs private self |
| **Transformation** | A moment that changed the subject's worldview | A revelation, a conversion, a disillusionment |
| **Routine/habit** | Patterns of daily life and habitual behavior | Rituals, recurring activities, stable relationships |
| **Social context** | The subject within their community or society | Status, reputation, expectations, conformity or rebellion |
| **Late reflection** | The subject looking back on their life | Wisdom, regret, reinterpretation of earlier events |

### 0.4 Writing Style

**Third-person biographical narrative.** Write as if documenting a real person for a psychologist who will build a computational model of their mind. The prose should be:

- **Specific rather than general.** "She snapped at him and left the room" rather than "She was often angry."
- **Internally focused.** Show what the subject thought, felt, and concluded — not just what they did.
- **Analytically honest.** Don't romanticize or moralize. Report the subject's flaws, contradictions, and self-deceptions alongside their strengths.
- **Relationship-rich.** Name specific people and show specific interactions. "Her father" is a node; "her father, who taught her chess and punished her for losing" is a relationship.
- **Temporally grounded.** Anchor events in time — ages, years, periods. The pipeline uses temporal anchoring for valid_from/valid_until on nodes.

### 0.5 Fictional vs Historical Subjects

**Historical subjects:** The biography synthesizes established scholarship. The writer's job is selection and emphasis — choosing which documented episodes are most cognitively rich and presenting them with enough internal detail for extraction.

**Fictional subjects:** The biography synthesizes the character as presented in the source work(s). Write from the text, not from fan interpretation or adaptation. When the source is ambiguous about internal states, the biography should present the ambiguity rather than resolving it. Mark inferences with language like "he may have felt" or "this suggests" to signal extraction-time confidence calibration.

**Key difference:** Fictional characters have canonical source material that constrains what can be stated. A claim about Atticus Finch's childhood that isn't in the novels should be clearly marked as inferred or speculative. Historical figures have competing scholarly interpretations — the biography should follow established consensus and note where it departs.

### 0.6 Volume and Goal Guidance

**Goal extraction** is the dimension most prone to over-generation. The extraction pipeline typically produces 2–4 goals per passage. With 20 passages, that's 40–80 raw goals before deduplication.

To keep goal counts manageable:
- Write passages that imply goals through behavior rather than stating them explicitly in multiple formulations
- Avoid restating the same aspiration in different words across passages — the pipeline will extract each restatement as a separate goal
- Use consistent language when referring to the same aspiration in different life periods

**Indicative volumes after full pipeline (including dedup).** These are descriptive ranges from existing corpora, not targets to constrain toward. A richer biography produces more of everything — that's correct, not a problem. The only metric that signals an extraction problem is the goal-to-passage ratio: more than ~4 goals per passage suggests the extraction is hallucinating goals rather than finding them.

| Metric | Typical range | Watch for |
|--------|--------------|-----------|
| Nodes | 80–200+ | — |
| Goals | 40–80 | >4 per passage suggests over-generation |
| Memories | 150–400+ | — |
| Edges | 200–500+ | — |

### 0.7 Adversarial Gap Review

After authoring (or expanding) a biography, run an adversarial gap review before pipeline extraction. The pipeline cannot extract what the source doesn't contain — gaps here become permanent holes in the cognitive model.

**Author's omissions manifest:** The authoring agent produces the biography AND a companion file `omissions.yaml` listing what was deliberately excluded and why. This is not optional — the act of authoring involves hundreds of scope decisions, and those decisions are lost the moment the agent finishes unless captured.

```yaml
# omissions.yaml — authored alongside biography.md
omissions:
  - topic: "Relationship with sister Cristina after Diego's affair"
    reason: "Insufficient source material for internal states — only external events documented"
    cognitive_impact: "Missing betrayal-processing, sibling rivalry, trust repair"
    recommendation: "SHOULD ADD if source material can be found or inferred"

  - topic: "Daily routine 1945-1950"
    reason: "Sources disagree on this period, drug dependency makes accounts unreliable"
    cognitive_impact: "Missing habituation dimension for late period"
    recommendation: "NICE TO HAVE — earlier routine passage partially covers"
```

**Two-pass review:**

1. **First pass** (after initial authoring): The adversarial reviewer reads the biography AND `omissions.yaml`. It challenges the author's justifications ("you said insufficient source material, but the following passages in the biography itself contain enough for inference: ...") and identifies gaps the author didn't even notice — blind spots not in the manifest.
2. **Second pass** (after fixes): Catch what the fixes introduced or missed. This is the quality gate — if the second pass finds only NICE TO HAVE items, the biography is ready for extraction.

**What the reviewer assesses:**

| Category | What to look for |
|----------|-----------------|
| **Missing life periods** | Years, decades, or phases of life unaccounted for. For fictional characters: canonical scenes or arcs absent from the source. |
| **Missing relationships** | Important people not covered or mentioned only in passing. Name specific people and what their inclusion adds. |
| **Thin cognitive dimensions** | Which of the 15 §0.2 dimensions lack sufficient source material for RICH (not token) extraction? |
| **Missing psychological patterns** | Recurring coping mechanisms, cognitive errors, relationship patterns, emotional regulation strategies, or belief systems that drive behavior but aren't articulated. |
| **Missing contradictions** | Internal tensions between stated values and behavior, between competing drives, between self-perception and others' perception. |

**Verdict per gap:**

| Rating | Meaning |
|--------|---------|
| **SHOULD ADD** | Would materially improve the cognitive model. Author must address or justify omitting. |
| **NICE TO HAVE** | Adds depth but not critical. Author's discretion. |
| **CORRECTLY OMITTED** | The biography is right to exclude this — reviewer explains why. |

**The reviewer must be adversarial.** Assume the author was lazy or uninformed. "Missing relationship material" is useless feedback. "Missing the Frida-Cristina relationship after the affair with Diego — the most psychologically complex sibling dynamic in the corpus" is actionable.

---

## Foundational Principles

These principles apply to every step of the pipeline. They are non-negotiable.

### Single-Pass Entity Detection

Entity mentions in memory text must be detected **ONCE** at import time and stored as structured metadata (`mentioned-entities` attribute). Cross-referencing uses this index — not runtime text search. Auto-linking in the UI reads from the same index.

**One detection pass, one source of truth, no runtime matching bugs.**

Runtime text search is fragile: it produces word-boundary bugs (e.g., "fine" matching inside "confined"), behaves differently across Java and JavaScript implementations, and requires every query path to re-implement the same matching logic. By detecting entity mentions once at import time and storing the result, all downstream consumers — cross-referencing, auto-linking, UI rendering — share the same pre-computed index.

### Word-Boundary Matching

All entity name matching must use word-boundary checks. Plain substring `.contains()` / `.includes()` / `.indexOf()` is **never acceptable** for entity matching.

- "fine" must NOT match inside "confined"
- "Art" must NOT match inside "Arthur"
- "Leon" must NOT match inside "Napoleon"

The `containsWord()` utility checks characters before and after the match to ensure the match is at a word boundary (non-letter/digit or string boundary).

For multi-word entity names (e.g., "Guillermo Kahlo"), first-name matching is allowed only when:
1. The first name is ≥5 characters
2. It uniquely identifies one entity in the graph (no ambiguity)
3. It passes the same word-boundary check

### Cognitive Model vs Reference Overlay Separation

Information about entities is stored in two distinct layers:

| Layer | What it contains | Stored in | Modifiable by |
|---|---|---|---|
| **Cognitive model** | Memories, PAD values, OCC emotions, SEC appraisal, edges, confidence — the psychological model | MindMap + CaseMemoryStore | Extraction pipeline |
| **Reference overlay** | General knowledge descriptions, biography context, external links (Wikipedia, Wikidata) — navigational aid | Separate `reference-overlay.json` | `generate_overlay.py` |

The overlay is NOT part of the cognitive model. It is regenerable, versionable, and clearly labelled in the UI as "REFERENCE — not stored in cognitive model." It exists to help researchers navigate unfamiliar entities without bloating the MindMap with encyclopaedic knowledge.

---

## 1. Source Material Management

### 1.1 Corpus Preparation

Biographical source material must be chunked into **addressable passages** before extraction begins. A passage is the atomic unit of provenance — every derived artifact traces back to one or more passages.

**Chunking rules:**

| Rule | Rationale |
|------|-----------|
| One passage = one coherent episode or topic | Keeps provenance meaningful |
| Maximum ~500 words per passage | Fits in an LLM context window alongside the checklist |
| Preserve paragraph boundaries | Natural semantic breaks |
| Assign a stable passage ID: `{document}:{index}` | Enables re-processing |

**Passage record:**

```
passage-id:   frida-biography:037
source-uri:   /corpus/frida-kahlo-biography.txt
char-start:   14280
char-end:     15102
text:         "In 1934, Frida discovered that Diego was having an affair..."
```

### 1.2 Provenance Chain

Every derived artifact — every memory, node, edge, property, PAD value, emotion annotation — MUST carry provenance attributes linking it to the source passage.

**On memory attributes:**

| Attribute Key | Value | Required |
|---------------|-------|----------|
| `source-uri` | Path or URI to the source document | Yes |
| `source-start` | Character offset or paragraph index (start) | Yes |
| `source-end` | Character offset or paragraph index (end) | Yes |
| `extraction-method` | `manual`, `llm-extract`, `rule-based`, `llm-enrich` | Yes |
| `extraction-pass` | `phase-1-structural`, `phase-2a-passage`, or `phase-2b-entity` | Yes |
| `passage-id` | Stable passage identifier | Yes |
| `enrichment-version` | Methodology version that produced this enrichment (e.g., `v1.2`) | Yes (Phase 2 only) |
| `enrichment-timestamp` | ISO-8601 timestamp of when the enrichment was produced | Yes (Phase 2 only) |

**Re-processing with versioning:** When re-running Phase 2 with an improved methodology, the orchestrator replaces all enrichments matching the prior `enrichment-version`. Enrichments from different versions can be compared side-by-side. Every enrichment is traceable to the exact methodology version that produced it.

**On MindMap nodes:**

Use `NodeRef(scheme="biography", id=documentName, qualifier=passageRange)` to link nodes to source passages.

Example: `NodeRef(scheme="biography", id="frida-kahlo-biography", qualifier="037")`

### 1.3 Re-processing Principle

**Phase 2 enrichment MUST read from the original passage, not from the stored summary.**

When a subagent enriches a memory or node with emotions, appraisal dimensions, or drive impacts, it receives the original source passage text (resolved via provenance attributes) alongside the current stored artifact. This prevents summary-of-summary fidelity loss.

The workflow:
1. Look up the artifact's `source-uri` + `source-start` / `source-end`
2. Read the original passage text
3. Enrich using the original text as primary input, the stored summary as context
4. Record `extraction-method=llm-enrich` and `extraction-pass=phase-2-enrichment`

---

## 2. Mechanical NLP Baseline (Phase 0)

Before any LLM pass, run a deterministic NLP extraction over the entire corpus. This produces the **ground truth entity index** — the exhaustive baseline that all subsequent LLM passes are audited against. Zero LLM cost, fully reproducible, runs in seconds.

### 2.1 What NLP Extracts Mechanically

**NLP owns completeness, LLM owns accuracy.** Every NLP extraction goes into the candidate pool with a confidence indicator — even lower-accuracy extractions are valuable because a misclassification is cheap (LLM corrects it) while a gap is permanent (nobody ever asks about it). The NLP step should maximise recall, not precision.

| Extraction | Tool | Accuracy | Output |
|---|---|---|---|
| Person names | spaCy NER `PERSON` | ~95% | Entity index entries typed `PERSON` |
| Place names | spaCy NER `GPE` + `LOC` | ~93% | Entity index entries typed `PLACE` |
| Organizations | spaCy NER `ORG` | ~90% | Entity index entries typed `ORG` |
| Dates and years | spaCy NER `DATE` + HeidelTime | ~95% | Temporal expression index |
| Works of art | spaCy NER `WORK_OF_ART` | ~85% | Entity index entries typed `WORK` |
| Sentence boundaries | spaCy sentencizer | ~99% | Passage segmentation input |
| Noun chunks | spaCy dependency parser | ~95% | Full noun concordance index |
| Term frequency | Counting | 100% | Mention counts per entity |

### 2.2 Lower-Confidence NLP Extractions

These extractions have lower accuracy but still contribute to recall. They go into the candidate pool with a `confidence` flag so the LLM knows to verify rather than trust.

| Extraction | Accuracy | Candidate pool role |
|---|---|---|
| Coreference resolution ("she" → Frida) | ~75% | Provides pronoun→entity candidates. LLM confirms or corrects. Catches 75% of implicit references that would otherwise be gaps. |
| Coarse sentiment polarity | ~80% | Tags passages as positive/negative/neutral. Useful hint for the OCC emotion pass. |
| Dependency parsing (subject-verb-object) | ~85% | Candidate relationship triples. LLM refines "married" vs "affair" vs "treated". |

### 2.3 What NLP Cannot Extract

These require semantic understanding and go entirely to LLM passes. NLP does not attempt them.

| Extraction | Why |
|---|---|
| OCC-level emotion granularity (22 types) | Requires understanding narrative context, not keyword matching |
| Goal extraction | "she wanted independence" requires narrative comprehension |
| Causal chains | "because of the accident" requires discourse-level reasoning |
| Metaphor and symbolism | "the broken column" as artistic vs literal — impossible mechanically |
| Relationship type semantics | "married" vs "affair" requires contextual judgment |

**The principle:** if NLP can find it — even with errors — include it in the candidate pool. A false positive is cheap (LLM rejects it). A false negative is permanent (nobody asks about it).

### 2.4 Entity Concordance Index

The NLP pass produces a concordance index — the complete inventory of every entity mention in the corpus.

```yaml
frida-kahlo:
  nlpType: PERSON
  mentions: 47
  passages: [1, 3, 5, 7, 8, 12, 14, 18, 22, ...]
  aliases: ["Frida", "Kahlo", "Frida Kahlo"]
  firstMention: 1

diego-rivera:
  nlpType: PERSON
  mentions: 31
  passages: [2, 5, 8, 11, 15, 19, ...]
  aliases: ["Diego", "Rivera", "Diego Rivera"]
  firstMention: 2

casa-azul:
  nlpType: GPE
  mentions: 8
  passages: [4, 22, 35, 41, ...]
  aliases: ["Casa Azul", "the Blue House"]
  firstMention: 4

the-two-fridas:
  nlpType: WORK_OF_ART
  mentions: 3
  passages: [37, 52, 78]
  aliases: ["The Two Fridas", "Las dos Fridas"]
  firstMention: 37
```

Each entry records: NLP entity type, total mention count, every passage where it appears, all spelling variants, and the first mention passage.

### 2.5 Temporal Expression Index

Separately from entities, extract all temporal expressions with their resolved values:

```yaml
temporal-expressions:
  - text: "1925"
    resolved: "1925-01-01/1925-12-31"
    passages: [5, 12]
  - text: "July 1932"
    resolved: "1932-07-01/1932-07-31"
    passages: [28]
  - text: "after the divorce"
    resolved: null  # relative — requires LLM resolution
    passages: [37]
```

Expressions with `resolved: null` are flagged for LLM resolution in Phase 1.

### 2.6 NLP Gap Sweep (LLM-assisted)

After Phase 0 NLP extraction and before Phase 1 structural extraction, run a focused LLM pass over each passage to catch what NLP missed. This is NOT open-ended extraction — it's a targeted completeness check.

**Prompt pattern (one call per passage):**

```
Here are the entities NLP identified in this passage:
- Frida Kahlo (PERSON)
- Diego Rivera (PERSON)
- 1934 (DATE)

Passage: "<original text>"

Are there any entities mentioned in this passage that are NOT in the list above?
Look for: metaphorical references, implicit subjects, non-standard names,
abstract concepts, places referred to by description rather than name.
```

**This catches:**
- Metaphorical references: "the Blue House" → Casa Azul (PLACE)
- Implicit subjects: pronouns NLP couldn't resolve
- Non-standard names: nicknames, titles, role-based references ("my doctor")
- Abstract concepts NLP doesn't recognise as entities

**Output merges into the candidate pool** — new entities get added to the concordance index with `source: "gap-sweep"` and the NLP confidence flag set to `llm-discovered`.

**Cost:** One LLM call per passage with a focused prompt (not open-ended extraction). The NLP candidate list in the prompt keeps the LLM focused on what's missing rather than re-discovering what NLP already found.

### 2.7 Gap Reporting

After each LLM pass (Phase 1 and Phase 2), the orchestrator diffs the LLM output against the NLP baseline to catch omissions.

**Gap report format:**

| Entity | NLP Type | Mentions | LLM Status | Notes |
|---|---|---|---|---|
| Frida Kahlo | PERSON | 47 | **Covered** — node exists, 12 memories | |
| Diego Rivera | PERSON | 31 | **Covered** — node exists, 8 memories | |
| Dr Eloesser | PERSON | 6 | **Covered** — node exists, 1 memory | |
| Alejandro Arias | PERSON | 3 | **Gap** — no node created | First boyfriend — review passages 8, 12, 14 |
| Casa Azul | GPE | 8 | **Covered** — PLACE node exists | |
| Hotel Reforma | GPE | 2 | **Excluded** — incidental location | Reason: mentioned as exhibition venue only, no emotional significance |
| 1925 | DATE | 4 | **Covered** — Bus Accident node anchored | |
| 1946 | DATE | 2 | **Gap** — no event anchored to this year | Review passages 55, 62 |

**Gap categories:**
- **Covered** — NLP entity has a corresponding MindMap node and/or memory
- **Gap** — NLP entity has no corresponding artifact. Requires review: was it genuinely irrelevant, or did the LLM skip it?
- **Excluded** — deliberately not extracted, with documented reason

**Coverage metrics per entity type:**

| NLP Type | Total Found | Covered | Gap | Excluded | Coverage % |
|---|---|---|---|---|---|
| PERSON | 15 | 12 | 2 | 1 | 80% |
| GPE/LOC | 8 | 5 | 1 | 2 | 63% |
| ORG | 3 | 2 | 0 | 1 | 67% |
| DATE | 12 | 10 | 2 | 0 | 83% |
| WORK_OF_ART | 7 | 5 | 1 | 1 | 71% |

Gaps are not automatically wrong — some entities are genuinely irrelevant. But every gap MUST have a documented reason. An undocumented gap is a defect.

### 2.8 Resolution Dictionary (LLM→NLP Feedback Loop)

When Phase 1 LLM extraction or the NLP gap sweep discovers entity resolutions that NLP missed, write them to a **resolution dictionary**. This dictionary feeds future NLP runs, improving the mechanical baseline over time.

```json
{
  "the Blue House": { "canonical": "Casa Azul", "type": "place" },
  "my husband": { "canonical": "Diego Rivera", "type": "person", "context": "Frida Kahlo narration" },
  "Mama": { "canonical": "Matilde Calderón", "type": "person", "context": "Frida Kahlo family" },
  "the accident": { "canonical": "Bus Accident (1925)", "type": "activity" },
  "Coyoacán": { "canonical": "Casa Azul", "type": "place", "context": "metonymic — Frida's Coyoacán home" }
}
```

**Usage:** Future NLP runs load this dictionary as a pre-processing step. Before spaCy runs, a simple string-match pass resolves known aliases to their canonical entities. This means:

- The NLP concordance index improves with every extraction run
- Metaphorical and context-dependent references are caught mechanically after the first LLM discovery
- Re-processing a corpus with an updated dictionary produces better NLP baselines without additional LLM cost

The dictionary is versioned alongside the corpus and methodology.

---

## 3. Phase 1 — Structural Extraction

Phase 1 extracts the knowledge graph skeleton: entities, relationships, and experience memories. Each passage is processed once, left to right through the source corpus. The NLP concordance index (Phase 0) provides the entity inventory — Phase 1 classifies, connects, and contextualises those entities using LLM passes.

### 3.1 Extraction Steps (in order)

Process each passage through these steps. A single passage may produce artifacts in multiple steps.

#### Step 1: Person Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Named individuals — family members, friends, colleagues, lovers, doctors, political figures, artists, mentors |
| **MindMap type** | `SubgraphTypes.PERSON` |
| **Traits** | `Personable` (assign role, occupation, age if stated) |
| **Properties** | `role`, `occupation`, `relationship-to-subject` |
| **Confidence** | `STATED` if named explicitly, `INFERRED` if referenced indirectly |
| **Provenance** | `NodeRef(scheme="biography", id=doc, qualifier=passageId)` |
| **Deduplication** | Resolve by name before creating. Use `MindMapStore.resolveNode()` |

#### Step 2: Place Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Named locations — cities, buildings, hospitals, countries, homes, galleries |
| **MindMap type** | `SubgraphTypes.PLACE` |
| **Traits** | `Locatable` (assign latitude, longitude, address, city, country if known) |
| **Properties** | `significance` (why this place matters to the subject) |
| **Edges** | `located-in` to parent place (e.g., Casa Azul → Mexico City) |

#### Step 3: Activity/Event Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Discrete events — accidents, marriages, exhibitions, births, deaths, surgeries, travels, political events |
| **MindMap type** | `SubgraphTypes.ACTIVITY` |
| **Traits** | `Eventlike` (assign date, location, duration), `Temporal` (start-date, end-date) |
| **Properties** | `period` (year or date range), `significance` |
| **Temporal anchoring** | Set `validFrom`/`validUntil` on the node. Set `period` attribute on related memories. |
| **Edges** | `at` → PLACE, `participated` → PERSON |

#### Step 4: Goal Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Aspirations, desires, ambitions, projects with an objective — explicit or implied |
| **MindMap type** | `SubgraphTypes.GOAL` |
| **Traits** | `Goallike` (assign horizon, priority, status, urgency, need-tier) |
| **Goal tier** | Thematic (life-level), Strategic (multi-year), Tactical (actionable) |
| **Properties** | `horizon` (immediate/short/medium/long/aspirational), `status` (active/blocked/completed/dormant/abandoned), `need-tier` (SAFETY/TASKS/SOCIAL/SELF_EXPRESSION/UNDERSTANDING) |
| **Edges** | `enables`, `blocks`, `requires`, `contributes-to`, `decomposes-into` between goals |

#### Step 5: Project Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Creative works, exhibitions, publications, initiatives with defined output |
| **MindMap type** | `SubgraphTypes.PROJECT` |
| **Traits** | `Projectlike` (status, deadline, description) |
| **Edges** | `inspired-by` → ACTIVITY or CONCEPT, `created-by` → PERSON |

#### Step 6: Concept Identification

| Aspect | Value |
|--------|-------|
| **Look for** | Abstract themes, philosophies, movements, psychological patterns, recurring metaphors |
| **MindMap type** | `SubgraphTypes.CONCEPT` |
| **Properties** | `definition`, `significance` |
| **Edges** | `associated-with` from PERSON, `influenced-by` from other CONCEPT |

#### Step 7: Relationship Edges

For every pair of entities mentioned together in a passage, evaluate whether an edge should exist.

**Edge type vocabulary:**

| Category | Edge Types |
|----------|-----------|
| Kinship | `child-of`, `sibling-of`, `parent-of` |
| Romantic | `married-to`, `affair-with`, `divorced-from` |
| Professional | `treated-by`, `taught-by`, `championed`, `collaborated-with` |
| Goal | `pursues`, `enables`, `blocks`, `requires`, `contributes-to`, `decomposes-into` |
| Spatial | `lives-at`, `located-in`, `at` |
| Creative | `inspired-by`, `created-by`, `depicted-in` |
| Conceptual | `associated-with`, `influenced-by` |

**Confidence on edges:** `STATED` if the relationship is explicitly described. `INFERRED` if implied by context.

**Validation tier:** `REGISTERED` if the edge type is from the vocabulary above. `UNVALIDATED` for ad-hoc types.

**Contradiction handling:** When two passages contain contradictory information about the same entity or relationship (e.g., passage 12 says "Frida forgave Diego" and passage 37 says "Frida never forgave Diego"):
- Create **both** memories with full provenance
- Add a `contradicts` attribute to each, linking to the other memory's ID
- Set confidence based on source quality (primary source > secondary biographer > speculation)
- **Emotional contradictions across time are natural** — different feelings about the same entity at different life stages represent evolution, not error. Both memories are valid.
- The consolidation pipeline's `BeliefRevisionPhase` handles contradiction resolution at runtime

**Metaphorical and symbolic content:** For metaphorical or symbolic content ("the broken column", "wings to fly"), evaluate the emotional INTENT, not the literal description. The PAD/OCC assessment should reflect what the subject meant to express, not what the words literally say. Note `metaphorical: true` in memory attributes when the text is non-literal.

**Unreliable narrator:** Biographical subjects narrate with bias. Self-report gets `STATED` origin but the confidence VALUE should reflect source reliability. A diary entry expressing feelings = high confidence on the emotion, variable confidence on factual claims. A court transcript = high confidence on facts.

#### Step 8: Experience Memory Creation

For each passage that describes something the subject experienced, observed, did, or the outcome of an action, create an experience memory.

| Field | How to set |
|-------|-----------|
| `Subject` | `Subject("person", "<subject-id>")` |
| `MemoryDomain` | `"experience"` |
| `text` | Summary of the experience (1-3 sentences). See §1.3 — also record provenance to the original passage. |
| `event-type` | `observation` (saw/noticed/learned), `action` (did/chose/created), `outcome` (resulted-in/achieved/failed) |
| `subject` | Entity ID the experience is primarily about |
| `period` | Year or date if known |
| `source-uri`, `source-start`, `source-end` | Provenance to original passage |
| `extraction-method` | `llm-extract` or `manual` |
| `extraction-pass` | `phase-1-structural` |

**FormativeExperience decision rule:** If the experience occurred during a formative developmental period (childhood, adolescence, early adulthood) and describes a character-shaping event (trauma, first love, parental relationship, identity formation, early achievement, loss), use the `FormativeExperience` event type instead of plain `observation`/`action`/`outcome`. Set these additional attributes:

| Attribute | How to set |
|-----------|-----------|
| `developmental-period` | `childhood`, `adolescence`, `early-adulthood`, `adulthood` |
| `situation-types` | CAPS input node IDs that this formative event would activate (comma-separated, from the table in §4.6) |
| `salience-multiplier` | 0.5–2.0 based on life impact. Traumatic events = 1.5–2.0, formative relationships = 1.0–1.5, routine developmental milestones = 0.5–1.0 |
| `reinforcement-schedule` | `single` (one-off event), `intermittent` (recurring pattern), `continuous` (ongoing situation) |
| `catalogue-entry-id` | Optional reference to a backstory catalogue entry if applicable |

FormativeExperience memories are critical for CAPS personality shaping — the `situation-types` attribute maps directly to CAPS input nodes, and the `salience-multiplier` controls how strongly the event shapes personality weights through the backstory seeder pipeline.

#### Step 9: Temporal Ordering

After all passages are processed:
1. Sort all ACTIVITY nodes by `validFrom`
2. Verify temporal consistency (no child event before parent event)
3. Set `period` attributes on all experience memories that reference dated events
4. Create a temporal index: ordered list of (date, nodeId, eventName) for the timeline view

### 3.2 Phase 1 Quality Gate

Before proceeding to Phase 2, verify:

- [ ] **NLP coverage met** — gap report generated, all entity types meet thresholds (§6.3), every gap has a documented reason
- [ ] Every PERSON node has at least one edge
- [ ] Every ACTIVITY node has a `validFrom` or `period` property
- [ ] Every GOAL has a `horizon` and `status` property
- [ ] Every experience memory has `event-type` and `source-uri` attributes
- [ ] No orphan nodes (nodes with zero edges) unless intentional (standalone concepts)
- [ ] Deduplication complete — no two nodes with the same name in the same subgraph
- [ ] Every unresolved temporal expression (from the NLP temporal index) has been either anchored to an ACTIVITY node or documented as irrelevant

---

## 4. Phase 2 — Cognitive Enrichment Checklist

Phase 2 is the core of this methodology. It runs in **two sub-phases** and applies a **type-discriminated checklist** at a **depth tier** determined by the entity's prominence.

**Runtime-only domains (intentionally excluded):** The `engagement` and `affect` memory domains are NOT extracted from biographical material. `engagement` tracks per-interaction social signals (responded, response-time-ms, reaction-count) generated by live conversation. `affect` stores PAD values recorded by `AffectTrajectoryDecorator` when MindMap node PAD changes at runtime. Both are populated by the live cognitive pipeline, not by biographical extraction. Their absence from the extracted corpus is intentional and correct.

The domains extracted by this methodology are: `experience`, `relationship`, `reflection`, and `mood`. Subgraph types `type-system`, `cognitive`, and `behavioral` are similarly runtime-only — generated by consolidation phases, not extracted from source material.

### 4.0a Depth Tiers

Not all entities warrant the same enrichment depth. Tier assignment is automatic, driven by NLP concordance mention counts and Phase 1 edge counts.

| Tier | Criteria | Treatment |
|---|---|---|
| **Central** | Top 15% by composite prominence score | Full type-discriminated checklist (Phase 2a + 2b) |
| **Supporting** | Next 35% by composite prominence score | Phase 2a only (passage-level enrichment). Skip Phase 2b. |
| **Peripheral** | Bottom 50% by composite prominence score | Basic node only — PAD, confidence, temporal. No enrichment pass. |

**Composite prominence score** = `(NLP mention count × 1.0) + (Phase 1 edge count × 2.0) + (memory count × 1.5)`. This prevents central-but-shallow over-promotion — an entity mentioned 20 times but with zero edges and zero memories gets a lower score than an entity mentioned 8 times with 5 edges and 3 memories.

Percentile thresholds adapt automatically to corpus size. A short 30-passage biography and a 500-passage biography both produce meaningful tier distributions.

The tier determines the maximum enrichment investment. Central entities get the full cognitive treatment. Peripheral entities get a node in the graph with basic metadata — enough to be referenced by other entities but not independently enriched.

### 4.0b Type-Discriminated Checklist

The full checklist (§4.1–4.35) is the reference. But not every item applies to every entity type. Subagents evaluate ONLY the applicable items — skipped items are not evaluated at all, not marked N/A.

| Entity/Memory type | Applicable items (§ reference) |
|---|---|
| **Person node** | All 16 (4.1–4.16), Personality profile (4.17), Situational personality (4.18), Cognitive schemas (4.19), Entity identity (4.20), Behavioural attractors (4.21), Moral foundations (4.25), Defense mechanisms (4.26), Decision-making profile (4.28), Affinity profile (4.29), CAPS training labels (4.35) |
| **Experience memory** | PAD (4.1), OCC (4.2), SEC (4.3), Action tendencies (4.4), Drive impact (4.5), Goal impact (4.7), Relationship (4.8), Confidence (4.9), Sub-thoughts (4.10), Temporal (4.13), Belief entrenchment (4.30), Expectation-violation (4.32), CAPS training labels (4.35) |
| **Relationship memory** | PAD (4.1), OCC (4.2), Relationship (4.8), Confidence (4.9), Drive impact — affiliation axis only (4.5), Relationship BDI (4.23), ToM (4.27), Per-relationship state (4.31) |
| **Reflection memory** | Confidence (4.9), Drive impact (4.5), Goal impact (4.7), Temporal (4.13) |
| **Mood memory** | PAD only (4.1) — it already IS the PAD values |
| **Activity node** | PAD (4.1), Confidence (4.9), Temporal (4.13), Traits (4.12), Goal impact (4.7) |
| **Place node** | Confidence (4.9), Traits (4.12), Temporal (4.13) |
| **Goal node** | PAD — goal affect (4.1), Goal system (4.7), Confidence (4.9), Temporal (4.13), Drive impact (4.5), Motivation taxonomy (4.33) |
| **Project node** | Confidence (4.9), Traits (4.12), Temporal (4.13), Goal impact (4.7) |
| **Concept node** | Confidence (4.9), Traits (4.12) |
| **Organisation node** | Confidence (4.9), Traits (4.12) |
| **Cultural Context node** | Confidence (4.9), Cultural context (4.22) |
| **Belief node** | Confidence (4.9), Belief system (4.24) |
| **Cognitive Schema node** | Confidence (4.9), Schema classification (4.19) |

### 4.0c Two-Pass Enrichment

Phase 2 splits into two sub-phases because some checklist items can be assessed from a single passage while others require the full entity context.

**Phase 2a — Passage-level enrichment:** Each passage is processed independently. The subagent sees ONE passage and its derived artifacts.

Applicable items: PAD (4.1), OCC emotions (4.2), SEC appraisal (4.3), Action tendencies (4.4), Confidence (4.9), Sub-thoughts (4.10), Temporal anchoring (4.13), Habituation (4.11), Gut feeling (4.16).

**Phase 2b — Entity-level enrichment:** Each *central-tier entity* is processed with its full context. The subagent sees the entity's complete node, ALL edges, ALL memories already created, and the graph neighbourhood.

Applicable items: Drive impact (4.5) — needs baseline to assess delta. CAPS input activation (4.6) — needs the person's full psychological profile. Goal system (4.7) — needs the full goal graph. Reflection generation (4.14) — needs multiple experiences to synthesise from. Mood snapshot (4.15) — needs temporal context of surrounding experiences. Cognitive schemas (4.19) — needs pattern evidence across experiences. Entity identity (4.20) — needs full entity context. Behavioural attractors (4.21) — needs recurring pattern evidence. Relationship BDI (4.23) — needs full relationship context. Belief extraction (4.24) — needs cross-experience evidence. Theory of Mind (4.27) — needs relational context.

**Disposition profile extraction (one-time, primary subject only):** After all Phase 2b entity enrichments complete, run a final pass for the primary biographical subject to infer their disposition profile from the cumulative evidence. Assess position on each of the 5 disposition axes:

| Axis | Range | Infer from |
|------|-------|-----------|
| `socialOrient` | introvert ↔ extrovert | Relationship patterns, social preference, interaction frequency |
| `ruleFollowing` | flexible ↔ strict | Adherence to norms, reaction to rule violations, moral judgments |
| `riskAppetite` | cautious ↔ bold | Risk-taking behaviour, tolerance for uncertainty, adventurousness |
| `autonomy` | dependent ↔ independent | Need for independence, resistance to control, self-reliance |
| `conflictMode` | avoidant ↔ confrontational | Response to disagreement, willingness to fight, conflict patterns |

This produces the `CognitiveDefaults` seed — the foundation for the `CognitiveDerivationEngine` to derive PersonalityWeights, MoodBaseline, AppraisalWeights, CbrStrategy, SocialCognitionDefaults, GraphStructureDefaults, ExtractionBiasDefaults, AppraisalWeights, and HabituationConfig (all 9 derivation pathways).

**Phase 3 — Personality and identity extraction (LLM, one-time per primary subject):** After all Phase 2b entity enrichments complete, run a final extraction pass for the primary biographical subject. This is a holistic assessment requiring the full corpus context — all memories, all edges, the entire graph.

Applicable items: Personality profile (4.17) — 13 frameworks + archetypes. Situational personality (4.18) — per-mode AMPD facet deltas. Moral foundations (4.25). Defense mechanisms (4.26). Decision-making profile (4.28). Affinity profile (4.29).

Phase 3 runs ONCE for the primary subject. Supporting and peripheral entities do not receive Phase 3 treatment.

**Supporting-tier entities skip Phase 2b and Phase 3 entirely.** Peripheral-tier entities skip Phase 2a, 2b, and 3.

The subagent receives:
1. The original source passage (resolved via provenance — not the stored summary)
2. The current artifact (memory or node with its properties)
3. The current graph context (Phase 2a: immediate neighbours; Phase 2b: full entity graph)
4. The type-discriminated checklist for this artifact type
5. The depth tier assignment

### 4.1 Affect Assessment (PAD)

**Applies to:** All memories and all nodes.

| # | Checklist Item | Output | Range |
|---|---------------|--------|-------|
| A1 | **Pleasure (P):** How positive/negative is this experience or entity for the subject? | `pleasure` field on memory or node | [-1, +1] |
| A2 | **Arousal (A):** How activating/calming is this? | `arousal` field | [-1, +1] |
| A3 | **Dominance (D):** How much control/agency does the subject feel? | `dominance` field | [-1, +1] |
| A4 | **PAD justification:** Why these values? One sentence per dimension. | Stored as `pad-justification` attribute | Free text |

**PAD aggregation rule:** Assess each memory's PAD relative to its **specific content**, not the passage's overall mood. A single passage can contain contradictory emotions — joy at recognition and anger at being labelled. Each memory captures its own affective state independently. When a passage produces multiple memories, each gets its own PAD assessment based on the cognitive fragment it represents, not a blended average of the passage.

**Guidance:**

| P range | Interpretation |
|---------|---------------|
| [-1, -0.5] | Severe distress, pain, anguish |
| [-0.5, -0.1] | Mild discomfort, sadness, frustration |
| [-0.1, +0.1] | Neutral |
| [+0.1, +0.5] | Mild pleasure, satisfaction |
| [+0.5, +1] | Joy, ecstasy, deep fulfilment |

| A range | Interpretation |
|---------|---------------|
| [-1, -0.5] | Deep calm, lethargy, sleepy |
| [-0.5, -0.1] | Relaxed, at ease |
| [-0.1, +0.1] | Neutral activation |
| [+0.1, +0.5] | Alert, engaged, tense |
| [+0.5, +1] | Highly aroused, agitated, frantic |

| D range | Interpretation |
|---------|---------------|
| [-1, -0.5] | Helpless, controlled, trapped |
| [-0.5, -0.1] | Submissive, constrained |
| [-0.1, +0.1] | Balanced agency |
| [+0.1, +0.5] | In control, influential |
| [+0.5, +1] | Dominant, powerful, fully autonomous |

### 4.2 OCC Emotion Assessment

**Applies to:** All experience memories. Evaluate for nodes only when the node represents an event or relationship.

For each memory, identify ALL applicable emotions from the 23 OCC types. Most experiences carry 1-3 emotions; complex passages may carry more.

| # | Checklist Item | Output |
|---|---------------|--------|
| E1 | **Primary emotion:** Which OCC emotion dominates? | `primary-emotion` attribute |
| E2 | **Primary intensity:** How strong? | `primary-intensity` attribute [0, 1] |
| E3 | **Secondary emotions:** Any additional emotions present? List all. | `secondary-emotions` attribute (comma-separated: `type:intensity`) |
| E4 | **Emotion source:** Is each emotion INTRINSIC (directly felt), EMPATHIC (felt for another), or ATTRIBUTED (inferred)? | `emotion-source` attribute |

**The 23 OCC emotions — evaluation guide:**

| Branch | Emotion | Ask this question |
|--------|---------|------------------|
| Prospect | `HOPE` | Does the subject anticipate a positive outcome? |
| Prospect | `FEAR` | Does the subject anticipate a negative outcome? |
| Prospect | `SATISFACTION` | Was a hoped-for outcome confirmed? |
| Prospect | `DISAPPOINTMENT` | Was a hoped-for outcome disconfirmed? |
| Prospect | `RELIEF` | Was a feared outcome averted? |
| Prospect | `FEARS_CONFIRMED` | Was a feared outcome realised? |
| Well-being | `JOY` | Is the event desirable for the subject? |
| Well-being | `DISTRESS` | Is the event undesirable for the subject? |
| Epistemic | `INTEREST` | Does the subject find this intellectually engaging, curious, or absorbing? (Silvia 2006) |
| Fortunes (liked) | `HAPPY_FOR` | Is a liked person experiencing something good? |
| Fortunes (liked) | `PITY` | Is a liked person experiencing something bad? |
| Fortunes (disliked) | `RESENTMENT` | Is a disliked person experiencing something good? |
| Fortunes (disliked) | `GLOATING` | Is a disliked person experiencing something bad? |
| Attribution | `PRIDE` | Is the subject's own action praiseworthy? |
| Attribution | `SHAME` | Is the subject's own action blameworthy? |
| Attribution | `REPROACH` | Is another's action blameworthy? |
| Attribution | `ADMIRATION` | Is another's action praiseworthy? |
| Compound | `GRATITUDE` | Admiration for another + joy at the outcome? |
| Compound | `ANGER` | Reproach for another + distress at the outcome? |
| Compound | `REMORSE` | Shame at own action + distress at the outcome? |
| Compound | `GRATIFICATION` | Pride in own action + joy at the outcome? |
| Object | `LOVE` | Does the subject feel deep positive regard for an entity? |
| Object | `HATE` | Does the subject feel deep negative regard for an entity? |

**Emotion normalisation:** Extraction prompts may produce non-canonical emotion names. The following aliases map to canonical OCC types. Subagents should use canonical names; the pipeline normalises aliases on import.

| Alias | Canonical type |
|-------|---------------|
| despair, sadness, grief, melancholy, loss, helplessness, longing, homesickness | DISTRESS |
| frustration, indignation | ANGER |
| anxiety, abandonment-anxiety | FEAR |
| betrayal, contempt | REPROACH |
| regret, guilt | REMORSE |
| curiosity, fascination, intrigue | INTEREST |
| sympathy, sorry-for | PITY |
| resolve | GRATIFICATION |
| jealousy | RESENTMENT |
| awe, inspiration | ADMIRATION |
| passion | LOVE |
| yearning, courage, determination | HOPE |
| defiance, creative-defiance | PRIDE |

### 4.3 Appraisal (SEC Pipeline)

**Applies to:** All experience memories.

Evaluate the passage through all four stages of the Scherer SEC pipeline. Record all 8 core dimensions plus 2 optional agency dimensions.

| # | Checklist Item | Dimension | Range | Question |
|---|---------------|-----------|-------|----------|
| S1 | **Relevance** | `relevance` | [0, 1] | How relevant is this event to the subject's concerns? |
| S2 | **Novelty** | `novelty` | [0, 1] | How unexpected or new is this? |
| S3 | **Urgency** | `urgency` | [0, 1] | How time-pressured is the response? |
| S4 | **Conduciveness** | `conduciveness` | [-1, 1] | Does this help (+) or hinder (-) the subject's goals? |
| S5 | **Controllability** | `controllability` | [0, 1] | How much can the subject influence the outcome? |
| S6 | **Adjustability** | `adjustability` | [0, 1] | How well can the subject adapt to this? |
| S7 | **Internal standards** | `internal-standards` | [0, 1] | Does this conform to the subject's personal values? (Low = violation) |
| S8 | **External standards** | `external-standards` | [0, 1] | Does this conform to social norms? (Low = violation) |

| S9 | **Self-agency** (optional) | `self-agency` | [0, 1] | Did the subject's own action cause or contribute to this outcome? |
| S10 | **Other-agency** (optional) | `other-agency` | [0, 1] | Did another person's action cause or contribute to this outcome? |

All 8 core values are stored as memory attributes with the `sec-` prefix: `sec-relevance`, `sec-novelty`, etc.

**When to assess agency:** Evaluate self-agency and other-agency ONLY for experiences involving attribution emotions. If the passage describes an action with a clear agent (self or other), these dimensions disambiguate pride vs. gratitude (self-agency high → pride; other-agency high → gratitude/admiration) and anger vs. shame (other-agency high → anger/reproach; self-agency high → shame/remorse). Skip for experiences without clear causal agents.

Store as `sec-self-agency` and `sec-other-agency` attributes. Null when not assessed.

### 4.4 Action Tendency Assessment

**Applies to:** All experience memories.

| # | Checklist Item | Output |
|---|---------------|--------|
| T1 | **Dominant tendency:** Which of the 9 Frijda tendencies is the strongest response? | `action-tendency` attribute |
| T2 | **Intensity:** How strong is the impulse? | `tendency-intensity` attribute [0, 1] |
| T3 | **Secondary tendencies:** Any additional tendencies activated? | `secondary-tendencies` attribute |

**The 9 tendencies — decision guide:**

| Tendency | Triggered when | Example |
|----------|---------------|---------|
| `APPROACH` | Positive, attractive, desired | Seeking an exhibition, pursuing a relationship |
| `AVOIDANCE` | Threatening, uncontrollable | Withdrawing from Diego's infidelity |
| `ATTENDING` | Novel, unexpected, curious | Discovering Breton's interest in her work |
| `REJECTION` | Repulsive, violating values | Refusing to be labelled "surrealist" |
| `ANTAGONISM` | Threatening + high control | Confronting Diego, painting defiant self-portraits |
| `INTERRUPTION` | Boring, habituated | Leaving Detroit, breaking routine. NOTE: this is about breaking one's OWN current activity due to boredom — NOT about "interrupting others" or seizing control (that is DOMINANCE). Rare in biographical material since biographies narrate significant events, not moments of monotony. 0% coverage is expected (#572). |
| `SUBMISSION` | Overwhelming, low control | Accepting medical procedures |
| `DOMINANCE` | Controllable, agency available | Setting conditions for remarriage |
| `INDIFFERENCE` | Irrelevant | N/A for most biographical material |

### 4.5 Drive Impact Assessment

**Applies to:** All experience memories and PERSON, GOAL, ACTIVITY nodes.

For each of the four drive axes, assess the impact of this artifact:

| # | Checklist Item | Axis | Output | Range |
|---|---------------|------|--------|-------|
| D1 | Does this increase or decrease curiosity? | `CURIOSITY` | `drive-curiosity-delta` | [-1, +1] |
| D2 | Does this affect sense of competence/mastery? | `COMPETENCE` | `drive-competence-delta` | [-1, +1] |
| D3 | Does this affect social bonding/belonging? | `AFFILIATION` | `drive-affiliation-delta` | [-1, +1] |
| D4 | Does this affect sense of independence/agency? | `AUTONOMY` | `drive-autonomy-delta` | [-1, +1] |
| D5 | **Justification:** Why each delta? One sentence per axis. | — | `drive-justification` | Free text |

**Interpretation of deltas:**

| Delta | Meaning |
|-------|---------|
| +0.5 to +1.0 | Strong activation (this event significantly fuels this drive) |
| +0.1 to +0.5 | Mild activation |
| -0.1 to +0.1 | No significant impact |
| -0.5 to -0.1 | Mild suppression (this event dampens this drive) |
| -1.0 to -0.5 | Strong suppression |

### 4.6 CAPS Input Activation

**Applies to:** All experience memories (these become input to the CAPS personality network).

Identify which CAPS input nodes this experience activates. Each input node represents a perceived situational encoding.

| # | Checklist Item | Output |
|---|---------------|--------|
| C1 | **Active input nodes:** Which CAPS inputs does this passage activate? | `caps-inputs` attribute (comma-separated: `nodeId:activation`) |
| C2 | **Expected output pattern:** What behavioural tendencies would CAPS settling produce? | `caps-expected-outputs` attribute |

**CAPS input node reference (select all that apply):**

| Category | Input Nodes |
|----------|-------------|
| Relationship | `trust_offered`, `trust_betrayed`, `intimacy_available`, `rejection`, `relationship_loss`, `social_support` |
| Threat | `criticism_received`, `social_threat`, `physical_threat`, `psychological_threat`, `abandonment_threat`, `status_threat` |
| Achievement | `achievement_opportunity`, `failure_experienced`, `competition_present`, `skill_challenge`, `recognition_received`, `competence_questioned` |
| Social | `group_inclusion`, `group_exclusion`, `social_comparison`, `authority_present`, `norm_violation_observed` |
| Resource | `resource_scarcity`, `resource_abundance`, `loss_experienced`, `gain_experienced` |
| Autonomy | `choice_available`, `choice_restricted`, `agency_granted`, `agency_denied`, `novelty_encountered`, `routine_established` |

Activation levels: 0.0 (not activated) to 1.0 (fully activated).

#### C3: Cognitive Distortion Identification

Biographical text often reveals cognitive distortions that warp CAPS settling behaviour. Identify any distortions present in the passage.

| # | Checklist Item | Output |
|---|---------------|--------|
| C3 | **Cognitive distortions:** Does this passage contain evidence of cognitive distortions? | `cognitive-distortions` attribute (comma-separated: `type:confidence`) |

**Distortion types (evaluate each):**

| Distortion | Pattern in text | Example |
|-----------|----------------|---------|
| `all_or_nothing` | Absolute language: "never", "always", "everything", "nothing" | "I NEVER painted dreams" |
| `catastrophizing` | Worst-case projection, exaggerated negative outcome | "This will destroy everything" |
| `overgeneralization` | Single event → universal rule | "cut deeper than ANY physical pain" |
| `mental_filter` | Focus exclusively on negative, ignoring positive | "Paris meant nothing" (despite Louvre acquisition) |
| `disqualifying_positive` | Dismissing positive evidence | "The recognition doesn't count" |
| `mind_reading` | Assuming others' thoughts without evidence | "He wanted to humiliate me" |
| `fortune_telling` | Predicting negative future with certainty | "I will never walk again" |
| `magnification` | Exaggerating the importance of negative events | "The worst thing that ever happened" |
| `emotional_reasoning` | Feelings treated as facts | "I feel worthless, therefore I am" |
| `should_statements` | Rigid rules about how things must be | "He should have been faithful" |
| `labelling` | Global label from specific behaviour | "He is a monster" |
| `personalization` | Taking responsibility for external events | "The miscarriage was my fault" |

Store as `cognitive-distortions` attribute on the experience memory, with confidence: e.g., `overgeneralization:0.7,all_or_nothing:0.4`.

### 4.7 Goal System Assessment

**Applies to:** All experience memories and all GOAL nodes.

| # | Checklist Item | Output |
|---|---------------|--------|
| G1 | **Related goals:** Which goals does this relate to? | List of goal node IDs or names |
| G2 | **Relationship type:** For each goal, what is the relationship? | `blocks`, `enables`, `contributes-to`, `requires`, `decomposes-into` |
| G3 | **Goal state impact:** Does this change the goal's status? | New status: `active`, `blocked`, `completed`, `dormant`, `abandoned` |
| G4 | **Urgency change:** Does this affect the goal's urgency? | Delta to urgency value |
| G5 | **Goal affect:** What PAD values should be set on the goal node as a result? | P, A, D values on the goal node |
| G6 | **Need tier mapping:** Which need tier does the goal serve? | `SAFETY`, `TASKS`, `SOCIAL`, `SELF_EXPRESSION`, `UNDERSTANDING` |
| G7 | **Content domain:** Which of the 9 Talevich domains does this goal serve? | `content-domain` property |
| G8 | **Content subdomain:** Which of the 23 subdomains? | `content-subdomain` property |
| G9 | **Motivation origin:** Is this goal intrinsic, identified, introjected, or external? | `motivation-origin` property |
| G10 | **Clarity:** How clearly articulated is this goal? | `clarity` property [0, 1] |
| G11 | **Evidence basis:** What biographical evidence supports this goal? | `evidence-basis` property |

**Content domain reference (Talevich 9 domains):**

| Domain | Description |
|--------|-------------|
| `morality-and-virtue` | Ethical living, moral principles |
| `religion-and-spirituality` | Faith, spiritual practice |
| `self-actualisation` | Personal growth, self-knowledge, fulfilment |
| `avoidance` | Avoiding harm, stress, conflict, rejection |
| `social-relating` | Belonging, intimacy, social connection |
| `health` | Physical and mental well-being |
| `family` | Family relationships, parenting |
| `mastery-and-competence` | Skill development, achievement, expertise |
| `financial-and-occupational` | Career, finances, professional success |

**Content subdomain reference (23 subdomains):**

| Parent domain | Subdomains |
|---------------|-----------|
| morality-and-virtue | social-values, personal-morals, help-others, highly-regarded |
| religion-and-spirituality | religion-and-spirituality |
| self-actualisation | wisdom-and-serenity, self-knowledge-and-happiness, appreciating-beauty, exploration-and-passions, enjoy-life |
| avoidance | avoid-stress-harm-rejection-conflict, avoid-hassles |
| social-relating | relate-and-belong, intimacy, stability, power, leadership |
| health | health |
| family | family |
| mastery-and-competence | achievement, self-efficacy, practical-competence, intellectual-competence |
| financial-and-occupational | finances, occupational-success |

**Motivation origin reference:**

| Origin | Description | Example |
|--------|-------------|---------|
| `intrinsic` | Pursued for inherent satisfaction | Painting for the joy of creation |
| `identified` | Valued and owned, though not inherently enjoyable | Exercising for health |
| `introjected` | Internalised external pressure, guilt-driven | Working to prove worth to a parent |
| `external` | Imposed by others, compliance-driven | Following a doctor's orders under threat |

### 4.8 Relationship Assessment

**Applies to:** All memories involving two or more people.

| # | Checklist Item | Output |
|---|---------------|--------|
| R1 | **Quality signal:** Is this interaction POSITIVE, NEGATIVE, or NEUTRAL for the relationship? | `quality-signal` attribute |
| R2 | **Other agent:** Who is the other person? | `other-agent` attribute |
| R3 | **Trust trajectory:** Is trust increasing, stable, or decreasing? | `trust-trajectory` attribute |
| R4 | **Relationship stage transition:** Does this change the relationship stage? | From → To (e.g., "trusted → estranged") |
| R5 | **Engagement signals:** Did the other person respond? How quickly? How much? | `responded`, `response-length`, `continued` attributes |

If a single passage describes a relationship change, also create a `relationship` domain memory with these attributes.

### 4.9 Confidence Assessment

**Applies to:** All memories and all nodes.

| # | Checklist Item | Output |
|---|---------------|--------|
| F1 | **Origin:** Is this STATED, INFERRED, SPECULATED, or UNKNOWN? | `Confidence.origin` |
| F2 | **Value:** How certain is this information? | `Confidence.value` [0, 1] |
| F3 | **Decay reference:** Is this time-sensitive? If so, what is the decay reference date? | `Confidence.decayReference` (Instant, nullable) |
| F4 | **Justification:** Why this confidence level? | `confidence-justification` attribute |

**Decision table:**

| Source quality | Origin | Value range |
|---------------|--------|-------------|
| Direct quote, primary source | STATED | 0.85-1.0 |
| Biographical consensus (multiple biographers agree) | STATED | 0.75-0.90 |
| Single biographer's interpretation | INFERRED | 0.55-0.75 |
| Speculation about private feelings, undocumented events | SPECULATED | 0.30-0.55 |
| Unknown provenance | UNKNOWN | 0.20-0.40 |

### 4.10 Sub-thought Decomposition

**Applies to:** All experience memories with text longer than one sentence.

Decompose the memory text into typed sub-thoughts. Each sub-thought is a sentence-level cognitive fragment.

| # | Checklist Item | Output |
|---|---------------|--------|
| ST1 | **Identify sub-thoughts:** Break the text into distinct cognitive fragments. | List of (text, type) pairs |
| ST2 | **Classify each:** Assign one of the 7 types. | Type per sub-thought |
| ST3 | **Entity linkage:** Which MindMap entity does each sub-thought relate to? | Entity name per sub-thought |

**The 7 sub-thought types:**

| Type | Description | Look for |
|------|-------------|----------|
| `affect-observation` | Emotional reaction | "I felt...", "it hurt...", emotional language |
| `causal-inference` | Reasoning about why | "because...", "this was due to...", explanatory logic |
| `evaluative` | Value judgment | "it was wrong...", "beautiful...", "terrible..." |
| `intention` | Future plan or desire | "I will...", "I want to...", "I decided..." |
| `self-reflection` | Metacognitive insight | "I realise...", "looking back...", "I understand now..." |
| `association` | Connection to other knowledge | "like when...", "reminds me of...", "similar to..." |
| `concern` | Worry or anxiety | "I worry...", "what if...", "I'm afraid that..." |

### 4.11 Habituation Assessment

**Applies to:** All experience memories.

| # | Checklist Item | Output |
|---|---------------|--------|
| H1 | **Novelty:** Is this a novel observation or a repeated pattern? | `habituation-novelty` attribute: `novel`, `familiar`, `habituated` |
| H2 | **Pattern context:** If familiar, what prior experiences does it echo? | `habituation-echoes` attribute (comma-separated memory IDs or descriptions) |
| H3 | **Threshold assessment:** Would this pass the novelty threshold (default 0.3)? | `habituation-score` [0, 1] (1.0 = completely novel) |

**Decision guide:**

| Scenario | Score | Classification |
|----------|-------|---------------|
| First occurrence of this type of event | 0.8-1.0 | Novel |
| Second or third occurrence, still surprising | 0.4-0.7 | Familiar |
| Recurring pattern, expected | 0.1-0.3 | Habituated |
| Completely routine, no informational value | 0.0-0.1 | Fully habituated |

### 4.12 Trait Assignment

**Applies to:** All MindMap nodes.

| # | Checklist Item | Output |
|---|---------------|--------|
| TR1 | **Applicable traits:** Which trait interfaces apply to this node? | List of trait names |
| TR2 | **Trait properties:** For each applicable trait, fill in all defined properties. | Property key-value pairs |

**Trait checklist per subgraph type:**

| SubgraphType | Required Traits | Evaluate |
|-------------|----------------|----------|
| `person` | `Personable` | role, occupation, age, email, phone |
| `place` | `Locatable` | latitude, longitude, address, city, country |
| `activity` | `Eventlike`, `Temporal` | date, location, duration, start-date, end-date |
| `goal` | `Goallike` | horizon, priority, status, urgency, feasibility, target-date, need-tier |
| `project` | `Projectlike` | status, deadline, description |
| `concept` | (none required) | Consider: definition, significance, origin |
| `organisation` | `Organisational` | industry, size, founded |

### 4.13 Temporal Anchoring

**Applies to:** All memories and ACTIVITY, GOAL, PROJECT nodes.

| # | Checklist Item | Output |
|---|---------------|--------|
| TA1 | **validFrom:** When did this entity or state begin? | `validFrom` on node |
| TA2 | **validUntil:** When did it end (if applicable)? | `validUntil` on node |
| TA3 | **Period attribute:** What year/date range does this memory belong to? | `period` attribute on memory |
| TA4 | **Ordering verification:** Is this temporally consistent with related events? | Pass/fail |

### 4.14 Reflection Generation

**Applies to:** After all memories in a passage are enriched.

| # | Checklist Item | Output |
|---|---------------|--------|
| RF1 | **Does this passage warrant a reflection?** A reflection is a synthesised insight that goes beyond the factual content. | Yes/No |
| RF2 | **If yes:** Write the reflection text. | `reflection` domain memory |
| RF3 | **Reflection level:** Is this a direct insight (1) or a meta-insight (2+)? | `reflection-level` attribute |
| RF4 | **Source memories:** Which experience memories does this reflection synthesise? | `source-memory-ids` attribute |

### 4.15 Mood Snapshot

**Applies to:** At the end of each passage or temporal period.

| # | Checklist Item | Output |
|---|---------------|--------|
| M1 | **Should a mood snapshot be recorded?** If the passage describes a sustained emotional state. | Yes/No |
| M2 | **If yes:** Set PAD values for the mood at this point in time. | `mood` domain memory with P, A, D |
| M3 | **Active contexts:** What domains are influencing the mood? | `active-context-ids` attribute |

### 4.16 Gut Feeling Candidates

**Applies to:** Passages describing instinctive reactions, snap judgments, or bodily sensations.

| # | Checklist Item | Output |
|---|---------------|--------|
| GF1 | **Does this passage describe a gut feeling?** A pre-cognitive, somatic signal. | Yes/No |
| GF2 | **If yes:** Valence — APPROACH, AVOID, or CAUTIOUS? | Noted in experience memory attributes |
| GF3 | **Intensity:** How strong is the somatic signal? | [0, 1] |
| GF4 | **Resonance description:** What does the feeling remind the subject of? | Free text |

### 4.17 Personality Profile Assessment

**Applies to:** Primary biographical subject only. Phase 3 (requires full corpus context).

Assess the subject across 13 validated personality frameworks and an archetype taxonomy. Each framework is assessed independently — do not let one framework's result bias another.

| # | Checklist Item | Framework | Output |
|---|---------------|-----------|--------|
| PP1 | **OCEAN / Big Five** | 5 dimensions, 0.0–1.0 each | `ocean-openness`, `ocean-conscientiousness`, `ocean-extraversion`, `ocean-agreeableness`, `ocean-neuroticism` |
| PP2 | **MBTI** | One of 16 types | `mbti-type` |
| PP3 | **Jungian cognitive function stack** | 8 functions with weights summing to ~1.0 | `jungian-{function}-weight` for ni, te, fi, fe, se, si, ne, ti |
| PP4 | **Enneagram** | Type (1–9) + optional wing | `enneagram-type`, `enneagram-wing` |
| PP5 | **DISC** | Primary + optional secondary quadrant | `disc-primary`, `disc-secondary` |
| PP6 | **Belbin team roles** | Primary + optional secondary | `belbin-primary`, `belbin-secondary` |
| PP7 | **Thomas-Kilmann conflict mode** | Primary style | `thomas-kilmann-primary` |
| PP8 | **SDI (Strength Deployment Inventory)** | Primary motivational value | `sdi-primary` |
| PP9 | **AMPD (DSM-5 Alternative Model)** | 25 PID-5 facets, 0–100 each (50 = population average) | `ampd-{facet}` for each facet |
| PP10 | **Attachment style** | Style + anxiety (0–1) + avoidance (0–1) | `attachment-style`, `attachment-anxiety`, `attachment-avoidance` |
| PP11 | **Locus of control** | General (internal/external) + per-domain | `locus-general`, `locus-{domain}` |
| PP12 | **Archetypes** (Hartwell & Chen) | Primary, secondary, optional tertiary from 48 sub-archetypes | `archetype-{rank}-family`, `archetype-{rank}-sub-archetype` |
| PP13 | **Published assessments** | Known typings from academic literature | `published-{framework}` |

**PID-5 facets (25 total — PP9):**

| Facet | Population average | Description |
|-------|:-:|-------------|
| callousness | 50 | Lack of empathy or concern for others |
| manipulativeness | 50 | Using others for personal gain |
| grandiosity | 50 | Inflated self-worth |
| deceitfulness | 50 | Dishonesty, misrepresentation |
| attention-seeking | 50 | Need for social visibility |
| hostility | 50 | Persistent anger, irritability |
| suspiciousness | 50 | Distrust of others' motives |
| intimacy-avoidance | 50 | Discomfort with close relationships |
| emotional-lability | 50 | Emotional instability, rapid shifts |
| anxiousness | 50 | Persistent worry, nervousness |
| risk-taking | 50 | Pursuit of risky activities |
| impulsivity | 50 | Acting without forethought |
| withdrawal | 50 | Social disengagement |
| anhedonia | 50 | Inability to experience pleasure |
| depressivity | 50 | Persistent low mood, hopelessness |
| perseveration | 50 | Inability to shift focus |
| rigid-perfectionism | 50 | Inflexible standards |
| distractibility | 50 | Difficulty maintaining focus |
| separation-insecurity | 50 | Fear of abandonment |
| restricted-affectivity | 50 | Limited emotional expression |
| irresponsibility | 50 | Disregard for obligations |
| cognitive-perceptual-dysregulation | 50 | Unusual perceptual experiences |
| eccentricity | 50 | Unusual behaviour or appearance |
| submissiveness | 50 | Excessive deference |
| unusual-beliefs | 50 | Idiosyncratic belief systems |

**Why PID-5 matters:** The `CognitiveDerivationEngine` uses PID-5 facets as inputs to 15+ derivation pathways including AppraisalWeights (how strongly fear, urgency, and relationship cues are weighted), MoodBaseline (emotional resting point), RegulationDefaults (reappraisal/suppression capacity), CopingDefaults (8 coping tendencies), SearchBudgetConfig (cognitive exploration style), RecurringThoughtConfig (fixation/obsession/rumination thresholds), and CognitiveResourcePoolConfig (effort capacity). Without PID-5 extraction, all 15+ pathways default to neutral — the agent has no personality-driven differentiation.

**Why Jungian stack matters:** The `CognitiveDerivationEngine` uses the Jungian function stack to derive PersonalityWeights (domain weight multipliers for memory retrieval), GraphStructureDefaults (inference style: connective vs. categorical), and ExtractionBiasDefaults (relationship vs. analytical emphasis). Without the Jungian stack, these three pathways produce neutral defaults.

**Attachment style reference:**

| Style | Anxiety | Avoidance | Pattern |
|-------|:-------:|:---------:|---------|
| secure | low | low | Comfortable with intimacy and independence |
| anxious-preoccupied | high | low | Craves closeness, fears rejection |
| dismissive-avoidant | low | high | Self-reliant, suppresses attachment needs |
| fearful-avoidant | high | high | Desires closeness but fears vulnerability |

### 4.18 Situational Personality Assessment

**Applies to:** Primary biographical subject only. Phase 3 (after §4.17, requires AMPD baseline).

For each of 5 situational modes, identify which PID-5 facets shift from the subject's baseline and by how much, based on specific biographical episodes.

| # | Checklist Item | Output |
|---|---------------|--------|
| SP1 | **Stress mode:** Facet shifts under threat, loss, illness, pain | `situational-stress-{facet}` delta |
| SP2 | **Flow mode:** Facet shifts during peak functioning, creative absorption | `situational-flow-{facet}` delta |
| SP3 | **Social-collaborative mode:** Facet shifts in teamwork, partnerships, mentorship | `situational-social_collaborative-{facet}` delta |
| SP4 | **Social-competitive mode:** Facet shifts in rivalry, competition, comparison | `situational-social_competitive-{facet}` delta |
| SP5 | **Social-hierarchical mode:** Facet shifts under authority/subordination, institutional power | `situational-social_hierarchical-{facet}` delta |

**Output format:** Integer deltas in [-50, +50] on the 0–100 AMPD scale. Positive = facet increases in this mode; negative = facet decreases.

**Rules:**
- Only include facets that demonstrably shift — omit facets with no evidence of change
- Ground EVERY delta in a specific biographical episode — no speculative shifts
- Omit modes entirely if biographical evidence is insufficient
- Large deltas (|delta| > 30) require strong biographical evidence

**Decision guide:**

| Delta range | Interpretation |
|-------------|---------------|
| [-50, -20] | Strong decrease (dramatic behavioural shift away from baseline) |
| [-20, -5] | Moderate decrease |
| [-5, +5] | No meaningful shift (omit) |
| [+5, +20] | Moderate increase |
| [+20, +50] | Strong increase (dramatic behavioural shift toward this facet) |

### 4.19 Cognitive Schema Extraction

**Applies to:** Central-tier PERSON nodes. Phase 2b (entity-level context required).

Identify recurring psychological patterns that crystallise into cognitive templates — stable structures that shape how the subject processes future experiences.

| # | Checklist Item | Output |
|---|---------------|--------|
| CS1 | **Schema type:** Classify the pattern into one of 5 types | `schema-type` property |
| CS2 | **Schema text:** Describe the pattern in one sentence | Node name in COGNITIVE_SCHEMA subgraph |
| CS3 | **Confidence:** How well-evidenced is this pattern? | `Confidence` on node |
| CS4 | **Origin:** STATED, INFERRED, or SPECULATED | `Confidence.origin` |
| CS5 | **Related schemas:** Which other schemas does this connect to? | `related-schema` edges |

**The 5 schema types:**

| Type | Description | Example |
|------|-------------|---------|
| `formative` | Early experience patterns that shaped personality | "Physical pain transforms into creative expression" |
| `distortion-tendency` | Recurring cognitive distortion patterns | "Betrayal is always total — no partial trust" |
| `appraisal-bias` | Systematic bias in how situations are evaluated | "Medical interventions are threats to autonomy" |
| `drive-narrative` | Stories linking drives to identity | "Artistic mastery compensates for physical limitation" |
| `behavioural-pattern` | Recurring action-tendency sequences | "Respond to loss with visible self-transformation" |

**Store as:** MindMap nodes in `SubgraphTypes.COGNITIVE_SCHEMA` with `Schemalike` trait. `schema-type` as a node property. `related-schema` edges between connected schemas.

### 4.20 Entity Identity Extraction

**Applies to:** Central-tier PERSON nodes. Phase 2b (entity-level context required).

Extract the identity structure of each central person entity — how they are named, addressed, and referenced throughout the biography.

| # | Checklist Item | Output |
|---|---------------|--------|
| ID1 | **Canonical name:** First name, last name, optional title prefix | `identity-canonical-first`, `identity-canonical-last`, `identity-title-prefix` |
| ID2 | **Pronouns:** Subject, object, possessive, reflexive | `identity-pronouns-subject`, `-object`, `-possessive`, `-reflexive` |
| ID3 | **Preferred forms:** Short form (casual), long form (formal) | `identity-preferred-short`, `identity-preferred-long` |
| ID4 | **Aliases:** All names this person is known by | `identity-alias-{n}` |
| ID5 | **Alter egos:** Separate identities or personas (if applicable) | Persona nodes with `persona-of` edges |

**Example:**
- Canonical: Frida / Kahlo / (no title)
- Pronouns: she / her / her / herself
- Preferred: "Frida" (short), "Frida Kahlo" (long)
- Aliases: "Magdalena Carmen Frieda Kahlo y Calderón", "Frieda"
- Alter ego: none (but a subject like David Bowie would have "Ziggy Stardust" as a persona)

### 4.21 Behavioural Attractor Extraction

**Applies to:** Central-tier PERSON nodes. Phase 2b (requires full experience history to identify patterns).

Identify recurring behavioural patterns that function as psychological attractors — stable action-tendency sequences the subject falls into under specific conditions.

| # | Checklist Item | Output |
|---|---------------|--------|
| BA1 | **Attractor name:** Short label for the pattern | Node name in BEHAVIORAL subgraph |
| BA2 | **Description:** One-sentence description of the behavioural loop | `description` property |
| BA3 | **Trigger:** What activates this attractor? | `trigger` property |
| BA4 | **Response:** What does the subject do when triggered? | `response` property |
| BA5 | **Strength:** How reliably does this pattern fire? | `strength` property [0, 1] |

**Example:**

| Field | Value |
|-------|-------|
| Name | "Defiant self-transformation" |
| Description | "Responds to relational betrayal with visible physical self-alteration" |
| Trigger | "Betrayal by intimate partner" |
| Response | "Changes appearance (hair, dress) as declaration of independence" |
| Strength | 0.85 |

**Store as:** MindMap nodes in `SubgraphTypes.BEHAVIORAL` with `attractor-name` property. Linked to the person node.

### 4.22 Cultural Context Extraction

**Applies to:** Phase 1 (structural extraction). Creates nodes in `SubgraphTypes.CULTURAL`.

Extract the cultural, societal, and historical context that shapes the subject's worldview. Each cultural context is a background force — not an event, but an ambient condition.

| # | Checklist Item | Output |
|---|---------------|--------|
| CC1 | **Context description:** What is the cultural force? | Node name in CULTURAL subgraph |
| CC2 | **Norms:** What social norms does this context enforce? | `norm-{n}-name`, `norm-{n}-strength`, `norm-{n}-description` properties |
| CC3 | **Associations:** Which entities does this context connect to? | Edges via AssociationProcessor |
| CC4 | **Properties:** Additional key-value metadata | `context-{key}` properties |

**Example:**
| Field | Value |
|-------|-------|
| Description | "Post-revolutionary Mexican nationalism" |
| Norm 1 | name: "mexicanidad", strength: 0.8, description: "Cultural pride in indigenous Mexican identity" |
| Norm 2 | name: "machismo", strength: 0.7, description: "Male dominance in domestic and public life" |
| Association | entityRef: "diego-rivera", edgeType: "associated-with" |

### 4.23 Relationship BDI Assessment

**Applies to:** Relationship entries. Phase 2b (entity-level context required).

For each significant relationship, assess the subject's BDI (Beliefs, Desires, Intentions) mental model of the other person.

| # | Checklist Item | Output |
|---|---------------|--------|
| BDI1 | **Beliefs about the other:** What does the subject believe about this person's character, motives, reliability? | `bdi-beliefs` attribute on relationship memory |
| BDI2 | **Desires toward the other:** What does the subject want from or for this relationship? | `bdi-desires` attribute |
| BDI3 | **Intentions regarding the other:** What does the subject plan to do in this relationship? | `bdi-intentions` attribute |

**Decision guide:**
- Beliefs are what the subject thinks is TRUE about the other
- Desires are what the subject WANTS the relationship to be
- Intentions are what the subject PLANS to do about it
- All three should be grounded in biographical evidence, not speculation

### 4.24 Belief Extraction

**Applies to:** Any passage that reveals the subject's held beliefs, worldview, or epistemological commitments. Phase 2a (passage-level) for explicit beliefs; Phase 2b (entity-level) for synthesised belief systems.

| # | Checklist Item | Output |
|---|---------------|--------|
| BL1 | **Belief text:** What does the subject believe? | Node name in COGNITIVE subgraph |
| BL2 | **Cognitive kind:** What type of belief is this? | `cognitive-kind` property |
| BL3 | **Confidence:** How firmly is this belief held? | `Confidence` on node |
| BL4 | **Entity references:** Which entities is this belief about? | `evidence-for` edges |
| BL5 | **Properties:** Additional metadata | Node properties |

**Cognitive kind values:**

| Kind | Description | Example |
|------|-------------|---------|
| `core-belief` | Fundamental self/world belief | "I am defined by my suffering" |
| `assumption` | Conditional rule about how the world works | "Art requires pain" |
| `inference` | Conclusion drawn from experience | "Diego cannot be faithful" |
| `value` | Ethical or aesthetic principle | "Political art serves the revolution" |
| `schema` | Generalised knowledge structure | "Doctors prolong suffering" |

### 4.25 Moral Foundations Assessment

**Applies to:** Primary biographical subject only. Phase 3.

Assess the subject's moral foundation profile using Haidt's Moral Foundations Theory (Haidt 2001; Graham, Haidt, Koleva, Motyl, Iyer, Wojcik & Ditto 2013). Score each of 6 foundations based on biographical evidence.

| # | Checklist Item | Foundation | Range | Question |
|---|---------------|-----------|-------|----------|
| MF1 | **Care/Harm** | `moral-care` | [0, 1] | How much does the subject value preventing suffering and protecting the vulnerable? |
| MF2 | **Fairness/Cheating** | `moral-fairness` | [0, 1] | How much does the subject value justice, reciprocity, and proportionality? |
| MF3 | **Loyalty/Betrayal** | `moral-loyalty` | [0, 1] | How much does the subject value group allegiance, patriotism, and self-sacrifice for the group? |
| MF4 | **Authority/Subversion** | `moral-authority` | [0, 1] | How much does the subject value social hierarchy, deference, and tradition? |
| MF5 | **Sanctity/Degradation** | `moral-sanctity` | [0, 1] | How much does the subject value purity, sacredness, and bodily integrity? |
| MF6 | **Liberty/Oppression** | `moral-liberty` | [0, 1] | How much does the subject value individual freedom and resistance to domination? |

**Interpretation:**
- Scores represent the WEIGHT the subject places on each foundation, not whether they are "moral"
- A subject with high authority (0.9) and low liberty (0.2) values traditional hierarchy
- A subject with high care (0.9) and high liberty (0.8) but low authority (0.2) values compassion and freedom but resists hierarchy
- All 6 foundations should be assessed — a 0.0 score means the foundation is not relevant to the subject's moral reasoning

**Biographical evidence guide:**

| Foundation | Look for in biography |
|-----------|---------------------|
| Care | Acts of compassion, concern for suffering, outrage at cruelty |
| Fairness | Reactions to injustice, reciprocity norms, proportional punishment |
| Loyalty | Group identification, sacrifice for ingroup, reaction to defection |
| Authority | Respect for tradition, obedience/disobedience, hierarchical positioning |
| Sanctity | Disgust reactions, body boundary concerns, sacred/profane distinctions |
| Liberty | Resistance to control, autonomy assertions, reactions to oppression |

### 4.26 Defense Mechanism Assessment

**Applies to:** Primary biographical subject only. Phase 3.

Identify the subject's dominant defense mechanisms using Vaillant's hierarchy (Vaillant 1992). Assess which mechanisms the subject employs and their maturity level.

| # | Checklist Item | Output |
|---|---------------|--------|
| DM1 | **Primary defense:** Most frequently used mechanism | `defense-primary` property |
| DM2 | **Secondary defenses:** Other mechanisms observed | `defense-secondary-{n}` properties |
| DM3 | **Maturity level:** Overall defense maturity | `defense-maturity` property |
| DM4 | **Evidence:** Biographical episodes demonstrating each mechanism | `defense-evidence` property |

**Vaillant's defense hierarchy (4 levels, 16 mechanisms):**

| Level | Maturity | Mechanisms |
|-------|----------|------------|
| **Level 4 — Mature** | Healthy | `sublimation` (channelling impulses into socially valued outlets), `humour` (comic relief of internal tension), `suppression` (conscious postponement of attention), `altruism` (service to others as coping) |
| **Level 3 — Neurotic** | Common | `intellectualisation` (abstract reasoning to avoid affect), `reaction-formation` (expressing opposite of felt impulse), `displacement` (redirecting emotion to safer target), `repression` (unconscious forgetting) |
| **Level 2 — Immature** | Problematic | `projection` (attributing own feelings to others), `passive-aggression` (indirect hostility), `acting-out` (impulsive action to avoid feeling), `fantasy` (retreat into imagination) |
| **Level 1 — Pathological** | Severe | `denial` (refusing to accept reality), `distortion` (reshaping reality to fit internal needs), `splitting` (all-good / all-bad categorisation), `delusional-projection` (attributing own delusions to others) |

**Decision guide:**
- Most biographical subjects use mechanisms across 2–3 levels
- Defense maturity = predominant level (1–4). A subject who primarily uses sublimation and humour = maturity 4
- A single instance of a defense mechanism is not sufficient evidence — look for patterns across multiple episodes

### 4.27 Theory of Mind Assessment

**Applies to:** Relationship entries involving central-tier entities. Phase 2b (entity-level context required).

Assess the subject's mental model of what another person believes, desires, and knows — the subject's theory of mind about their relationship partners.

| # | Checklist Item | Output |
|---|---------------|--------|
| TM1 | **Attributed beliefs:** What does the subject think the other person believes? | `tom-beliefs` attribute |
| TM2 | **Attributed desires:** What does the subject think the other person wants? | `tom-desires` attribute |
| TM3 | **Attributed knowledge:** What does the subject think the other person knows or doesn't know? | `tom-knowledge` attribute |
| TM4 | **Accuracy assessment:** Based on biographical evidence, is the subject's mental model accurate? | `tom-accuracy` attribute (accurate/partially-accurate/inaccurate/unknown) |

**When to assess:** Only when the biography provides evidence of the subject's beliefs about another person's internal state. Direct quotes ("I knew he wanted to control me") are STATED confidence. Biographer interpretations are INFERRED. Avoid speculating about the subject's mental models without textual evidence.

### 4.28 Decision-Making Profile

**Applies to:** Primary biographical subject only. Phase 3.

Assess two dimensions of decision-making style from biographical evidence.

**4.28a Risk Attitude (Kahneman & Tversky 1979)**

| # | Checklist Item | Output | Range |
|---|---------------|--------|-------|
| RA1 | **Risk attitude in gains:** How does the subject behave when facing potential gains? | `risk-gains` | risk-averse / risk-neutral / risk-seeking |
| RA2 | **Risk attitude in losses:** How does the subject behave when facing potential losses? | `risk-losses` | loss-averse / loss-neutral / loss-tolerant |
| RA3 | **Loss aversion magnitude:** How much more do losses weigh than equivalent gains? | `loss-aversion` | [1.0, 4.0] (1.0 = no loss aversion, 2.5 = typical, 4.0 = extreme) |

**4.28b Temporal Discounting (Ainslie 1975; Mazur 1987)**

| # | Checklist Item | Output | Range |
|---|---------------|--------|-------|
| TD1 | **Discount rate:** How steeply does the subject devalue future rewards? | `temporal-discount-rate` | low / moderate / high / extreme |
| TD2 | **Domain-specific patience:** Does the discount rate vary by domain? | `temporal-discount-{domain}` | Per-domain: low/moderate/high |

**Decision guide:**

| Biographical pattern | Risk attitude | Temporal discounting |
|---------------------|--------------|---------------------|
| Conservative choices, avoids uncertainty | risk-averse in gains | low discount rate |
| Seeks excitement, gambles | risk-seeking in gains | high discount rate |
| Holds onto failing relationships/projects too long | loss-averse | low discount rate for sunk costs |
| Impulsive decisions, short-term gratification | risk-seeking | extreme discount rate |
| Patient long-term planning, delayed gratification | risk-averse | low discount rate |

### 4.29 Affinity Profile

**Applies to:** Primary biographical subject only. Phase 3.

Extract the subject's domain affinities — areas of persistent interest, engagement, and reward sensitivity.

| # | Checklist Item | Output |
|---|---------------|--------|
| AF1 | **Domain affinities:** Which domains does the subject show persistent engagement with? | List of `affinity-{domain}` properties |
| AF2 | **Affinity strength:** How strong is the engagement? | Per-domain strength [0, 1] |
| AF3 | **Reward profile:** What type of feedback drives the subject? | `reward-feedback-speed`, `reward-novelty-demand`, `reward-mastery-satisfaction` |

**Domain reference:** Use the same 9 Talevich content domains as §4.7 Goal System (morality-and-virtue, religion-and-spirituality, self-actualisation, avoidance, social-relating, health, family, mastery-and-competence, financial-and-occupational).

**Reward profile dimensions:**

| Dimension | Range | Low | High |
|-----------|:-----:|-----|------|
| `feedback-speed` | [0, 1] | Tolerates long feedback cycles | Needs immediate feedback |
| `novelty-demand` | [0, 1] | Comfortable with routine | Craves novel stimulation |
| `mastery-satisfaction` | [0, 1] | Low satisfaction from mastery | Deep satisfaction from expertise |

### 4.30 Belief Entrenchment Assessment

**Applies to:** Experience memories and belief nodes. Phase 2a (passage-level) and Phase 2b (entity-level for entrenchment patterns).

When a passage describes a belief being challenged, reinforced, or revised, record the direction and strength of entrenchment change.

| # | Checklist Item | Output |
|---|---------------|--------|
| BE1 | **Belief reference:** Which belief is being affected? | `entrenchment-belief` attribute (belief node ID or description) |
| BE2 | **Direction:** Is the belief being reinforced, challenged, or revised? | `entrenchment-direction` attribute (reinforced / challenged / revised) |
| BE3 | **Resistance:** How much does the subject resist changing this belief? | `entrenchment-resistance` [0, 1] |
| BE4 | **Revision count:** How many times has this belief been revised? (entity-level accumulation) | `entrenchment-revision-count` property on belief node |

**Decision guide:**
- A belief reinforced after a challenge shows high resistance — `resistance` closer to 1.0
- A belief revised quickly shows low resistance — `resistance` closer to 0.0
- Track cumulative revision count at the entity level (Phase 2b) — a belief revised 5 times is less entrenched than one never revised

### 4.31 Per-Relationship Cognitive State

**Applies to:** Relationship memories. Extends §4.8 Relationship Assessment with additional cognitive dimensions.

| # | Checklist Item | Output |
|---|---------------|--------|
| PRS1 | **Relationship PAD:** Affective state of the relationship itself (not the interaction event) | `rel-pleasure`, `rel-arousal`, `rel-dominance` |
| PRS2 | **Trust level:** Current trust in this relationship | `rel-trust` [0, 1] |
| PRS3 | **Relationship SEC:** Appraisal of the relationship as a whole | `rel-sec-relevance`, `rel-sec-conduciveness`, `rel-sec-controllability` |
| PRS4 | **Relationship gut feeling:** Instinctive reaction to this person | `rel-gut-valence` (APPROACH/AVOID/CAUTIOUS), `rel-gut-intensity` [0, 1] |
| PRS5 | **Goal relevance:** How relevant is this relationship to the subject's active goals? | `rel-goal-relevance` [0, 1] |

**When to assess:** Assess PRS1-PRS5 at each relationship-significant interaction. These values represent the CUMULATIVE state of the relationship, not the momentary interaction (which is captured by the standard PAD/OCC/SEC in §4.1–4.3).

### 4.32 Expectation-Violation Episodes

**Applies to:** Experience memories where the subject's expectations were violated. Phase 2a.

| # | Checklist Item | Output |
|---|---------------|--------|
| EV1 | **Was an expectation violated?** | Yes/No |
| EV2 | **Expected state:** What did the subject expect to happen? | `prediction-expected` attribute |
| EV3 | **Actual state:** What actually happened? | `prediction-actual` attribute |
| EV4 | **Prediction error magnitude:** How large was the discrepancy? | `prediction-error` [0, 1] |
| EV5 | **Domain:** What domain was the prediction about? | `prediction-domain` (social / physical / professional / emotional) |

**Decision guide:**
- A prediction error of 0.0 means the outcome matched expectations perfectly
- A prediction error of 1.0 means the outcome was the opposite of expectations
- Record ONLY when the biography provides evidence of the subject's prior expectations — do not infer expectations that the text does not support

### 4.33 Motivation Taxonomy Tagging

**Applies to:** Goal nodes. Extends §4.7 with Talevich Y-level (9 domains) and W-level (25 types) classification.

| # | Checklist Item | Output |
|---|---------------|--------|
| MT1 | **Y-level domain:** Which of the 9 Talevich domains? | Use `content-domain` from §4.7 G7 |
| MT2 | **W-level type:** Which of the 25 Talevich types? | Use `content-subdomain` from §4.7 G8 |
| MT3 | **Cross-tier links:** Does this goal contribute to or decompose from goals at other tiers? | `contributes-to` and `decomposes-into` edges |

**Note:** This extends §4.7 G7-G8 with explicit cross-tier linking. The domain/subdomain values are the same as §4.7. The addition is item MT3 — requiring that goals are linked across the thematic/strategic/tactical hierarchy.

### 4.34 (Reserved)

Reserved for future social-inference-related extraction if #591 Theory of Mind requires additional per-passage fields beyond §4.27.

### 4.35 CAPS Training Label Annotation

**Applies to:** All experience memories. Phase 2a.

For each experience memory, annotate which CAPS situation categories the experience exemplifies. This produces labelled training data for the ONNX SituationClassifier (#416).

| # | Checklist Item | Output |
|---|---------------|--------|
| CL1 | **Situation categories:** Which CAPS input node categories does this experience represent? | `caps-category-{n}` attributes |
| CL2 | **Category confidence:** How clearly does this experience exemplify the category? | `caps-category-confidence-{n}` [0, 1] |

**Category reference:** Use the CAPS input node categories from §4.6 (relationship, threat, achievement, social, resource, autonomy, consequence, social_context). Each experience may map to multiple categories.

**Distinction from §4.6 CAPS Input Activation:** §4.6 identifies which specific CAPS INPUT NODES are activated with activation levels. §4.35 identifies which SITUATION CATEGORIES the experience belongs to — a higher-level classification for training the ONNX model that will eventually replace rule-based classification.

---

## 5. Subagent Pipeline Design

### 5.1 Architecture

```
Orchestrator
  ├── Phase 0: Mechanical NLP extraction (deterministic, no LLM)
  │   ├── spaCy/Stanza: NER, noun chunks, coreference, temporal expressions,
  │   │   sentence boundaries, sentiment, dependency triples
  │   ├── Output: entity concordance index + temporal index (candidate pool)
  │   └── All extractions carry confidence — NLP owns completeness
  │
  ├── Phase 0.5: NLP gap sweep (focused LLM, §2.6)
  │   ├── One LLM call per passage: "what entities are NOT in this list?"
  │   ├── Catches: metaphors, implicit subjects, non-standard names
  │   └── Output merges into candidate pool
  │
  ├── Phase 1: Structural extraction (LLM)
  │   ├── For each passage → classify entities, create edges, create memories
  │   ├── Uses NLP candidate pool — LLM confirms/reclassifies, doesn't discover
  │   ├── Writes resolution dictionary (§2.8) for LLM→NLP feedback
  │   ├── Assigns depth tiers: Central / Supporting / Peripheral (§4.0a)
  │   └── Gap report: diff Phase 1 output against NLP baseline
  │
  ├── Phase 2a: Passage-level enrichment (LLM, parallel)
  │   ├── Type-discriminated checklist per artifact (§4.0b)
  │   ├── Items: PAD, OCC, SEC, action tendencies, confidence,
  │   │   sub-thoughts, temporal, habituation, gut feeling
  │   ├── Central + Supporting tiers only (Peripheral skipped)
  │   └── Each enrichment tagged with enrichment-version
  │
  ├── Phase 2b: Entity-level enrichment (LLM, per central entity)
  │   ├── Full entity context: all edges + all memories + graph neighbourhood
  │   ├── Items: drives, CAPS activation, goal system, reflection, mood
  │   ├── Central tier only (Supporting + Peripheral skipped)
  │   └── Each enrichment tagged with enrichment-version
  │
  ├── Phase 3: Personality and identity extraction (LLM, one-time)
  │   ├── Primary subject only — requires full corpus context
  │   ├── Items: 13 personality frameworks, archetypes, situational modes,
  │   │   moral foundations, defense mechanisms, decision-making, affinity
  │   └── Disposition profile extraction (existing, moved from Phase 2b)
  │
  ├── Step 5b: Reference overlay generation (LLM)
  │   ├── generate_overlay.py: one-line description + biography context per entity
  │   ├── External links (Wikipedia, Wikidata) where available
  │   ├── Provenance: source model, generation date, version
  │   └── Output: reference-overlay.json (separate from cognitive model)
  │
  ├── Corpus Assembly
  │   ├── assemble_corpus.py: combine nodes, edges, enriched memories
  │   ├── Entity Mention Indexing (mandatory, see Foundational Principles):
  │   │   ├── Scan every memory text + attributes for entity name mentions
  │   │   ├── Word-boundary matching via containsWord() — no substring
  │   │   ├── First-name matching for multi-word names (≥5 chars, unique)
  │   │   └── Store as `mentioned-entities` attribute on each memory
  │   └── Output: corpus.json + coverage-report.json + model-coverage.json
  │
  └── Audit: Gap reporting + coverage metrics
      ├── Diff NLP index against MindMap nodes — flag uncovered entities
      ├── Diff temporal index against ACTIVITY nodes — flag unanchored dates
      ├── Entity mention coverage — bidirectional integrity check
      ├── Checklist completion rate per tier
      └── Generate coverage report per entity type (see §2.7)
```

### 5.1b Chunked Extraction Architecture

When an extraction prompt asks for multiple independent output types (entities, edges, memories), the combined JSON response can exceed the LLM's output token limit and be truncated mid-output, producing invalid JSON.

**The pattern:** decompose each LLM call into independent focused calls, one per output type. Each call receives the same input context but produces a smaller, well-bounded JSON response. Results are merged in post-processing.

**When it applies:** any extraction or enrichment step where the prompt requests multiple independent JSON arrays or objects.

**Sizing rule:** each call should target <2KB of JSON output (~1000 tokens). If a single output type is itself too large (e.g., 8 enrichment sections for a primary subject with 50+ edges), decompose further by grouping related sections.

#### Phase 1 decomposition (extract_structure.py)

| Call | System prompt | Output |
|------|--------------|--------|
| Entities | Entity types, traits, goals, confidence | `{"entities": [...]}` |
| Edges | Relationship vocabulary, validation tiers | `{"edges": [...]}` |
| Memories | Domain classification, formative fields | `{"memories": [...]}` |

Merge: per-passage, combine the three arrays into one result.

#### Phase 2b decomposition (enrich_entity.py)

| Call | System prompt | Output |
|------|--------------|--------|
| Drives + CAPS | Drive baselines, activation patterns | `{"drive_baselines": {...}, "caps_patterns": [...]}` |
| Goals + Relationships | Goal coherence, stage transitions | `{"goal_coherence": {...}, "relationship_stages": [...]}` |
| Reflections + Mood | Reflections, mood snapshots, attractors, disposition | `{"reflections": [...], "mood_snapshots": [...], ...}` |

Merge: per-entity, combine the three dicts into one result.

#### Phase 3 decomposition (extract_personality.py)

| Call | System prompt | Output |
|------|--------------|--------|
| Personality frameworks | 13 framework assessments + evidence | `{"frameworks": {...}}` |
| Archetypes | Hartwell & Chen 48 sub-archetypes | `{"archetypes": [...]}` |
| Situational profiles | Per-mode AMPD facet deltas | `{"situational_profiles": [...]}` |
| Forward-looking | Moral foundations, defense mechanisms, decision-making, affinity | `{"moral_foundations": {...}, "defense_mechanisms": {...}, ...}` |

Merge: per-entity, combine into one personality profile result.

#### Anti-patterns

- **Raising max_tokens** shifts the truncation threshold but doesn't eliminate it. Prompts grow over time as new fields are added. Chunking is structurally robust.
- **Sequential chaining** (edges depend on entity list) adds latency and coupling. Independent calls with the same context are faster and more fault-tolerant — if one chunk fails, the others still produce usable output.

### 5.1c Convergence Loop Architecture

The pipeline enforces a fixed-point invariant: every text — source or generated — must pass through structural extraction, cognitive enrichment, and entity-level synthesis. This is achieved via a convergence loop.

#### Loop structure

```
Pass 1 (initial):
  chunk → nlp_extract → gap_sweep → extract_structure → enrich_cognitive
  → enrich_entity → backfill

Pass 2+ (convergence):
  convergence_extract → backfill_enrich → incremental_entity → backfill_new
  → check: new_memories == 0 → converged

Post-convergence:
  generate_overlay → assemble_corpus
```

Typically converges in 2-3 passes. Safety bound: `--max-passes` (default 5).

#### Convergence extraction

Generated memories (reflections, mood snapshots) are grouped by subject entity. One batched LLM call per entity with the entity's generated memories + known graph context. The prompt asks only for NEW content not already in the graph. This is prompt-level dedup — the LLM sees what exists and identifies only genuinely new entities, edges, and memories.

#### Confidence decay

Each pass caps maximum confidence to prevent circular amplification:

| Pass | Ceiling | Typical content |
|------|---------|-----------------|
| 1 | 1.0 | Source passage extraction |
| 2 | 0.8 | Reflections/moods from pass 1 synthesis |
| 3 | 0.6 | Insights from pass 2 generated content |
| 4+ | 0.4 | Diminishing returns |

LLM-assigned values are clamped: `min(llm_confidence, ceiling)`. All convergence-generated content gets `confidence.origin = INFERRED`. Synthesis skips entities where all new data is below confidence 0.4.

#### Convergence modes

| Mode | Behaviour |
|------|-----------|
| `fixed-point` (default) | All generated content triggers re-synthesis |
| `selective` | Only reflections trigger re-synthesis; moods get extract+enrich but don't feed back into Phase 2b |

#### Idempotency

Two-level tracking for crash-safe restarts:

1. **Item markers** on data: `structurally_extracted`, `enriched` (cognitive key), `synthesis_pass` — scripts skip items with existing markers
2. **Pass-level manifest** (`manifest.json`): tracks pass number, current step, completion status — scripts skip completed steps on restart

All LLM-based scripts write incrementally via atomic rename (`os.replace`) after each processed item. On restart: manifest determines pass/step, markers determine item-level progress. Maximum lost work on crash: one item.

#### Provenance

Convergence-generated items carry full derivation context:

- `extraction_phase`: `convergence-pass-N`
- `extraction_method`: `llm-convergence-extract`
- `convergence_pass`: integer pass number

This enables auditing: any item can be traced to its origin pass and the inference chain that produced it.

### 5.2 Subagent Dispatch Pattern

**Phase 2a: one subagent per passage** (not per artifact). A single passage typically produces 2-5 related artifacts. Processing them together preserves context and prevents conflicting enrichments. Only Central and Supporting tier artifacts are dispatched.

**Phase 2b: one subagent per central entity.** The subagent receives the entity's full node, all edges, all memories created in Phase 1 and enriched in Phase 2a, and the graph neighbourhood. This is a holistic assessment — drives, CAPS, goals, reflection — that requires the complete picture.

**Context window management:** For entities with >30 memories, the Phase 2b subagent receives a summarised context to fit within LLM token limits:
- All edges (these are compact — typically <100 even for central entities)
- The 20 most significant memories (highest confidence, highest absolute PAD magnitude)
- Statistical summary of remaining memories: count per domain, average PAD per domain, dominant emotions (top 5 by frequency), dominant action tendencies
- The subagent may request specific additional memories by ID if the summary is insufficient for a particular checklist item

For entities with ≤30 memories, the full context is provided.

Each subagent receives:

```json
{
  "passage": {
    "id": "frida-biography:037",
    "text": "<original passage text — NOT the stored summary>",
    "sourceUri": "/corpus/frida-kahlo-biography.txt",
    "charStart": 14280,
    "charEnd": 15102
  },
  "artifacts": [
    {
      "type": "memory",
      "id": "mem-001",
      "domain": "experience",
      "text": "<stored summary>",
      "currentAttributes": { "event-type": "observation", ... }
    },
    {
      "type": "node",
      "id": "node-042",
      "name": "Diego Rivera",
      "subgraphType": "person",
      "currentPad": { "p": 0.3, "a": 0.4, "d": 0.8 }
    }
  ],
  "graphContext": {
    "neighboringNodes": [ ... ],
    "existingEdges": [ ... ],
    "relatedGoals": [ ... ]
  },
  "checklist": "experience-memory",
  "tier": "central",
  "phase": "2a",
  "enrichmentVersion": "v1.0"
}
```

Each subagent outputs:

```json
{
  "passageId": "frida-biography:037",
  "enrichments": [
    {
      "artifactId": "mem-001",
      "artifactType": "memory",
      "pad": { "p": -0.7, "a": 0.6, "d": -0.4 },
      "padJustification": "Betrayal causes deep pain (P-), high activation (A+), loss of control (D-)",
      "primaryEmotion": { "type": "ANGER", "intensity": 0.8, "source": "INTRINSIC" },
      "secondaryEmotions": [
        { "type": "DISTRESS", "intensity": 0.7, "source": "INTRINSIC" },
        { "type": "REPROACH", "intensity": 0.6, "source": "INTRINSIC" }
      ],
      "sec": {
        "relevance": 1.0, "novelty": 0.9, "urgency": 0.6,
        "conduciveness": -0.8, "controllability": 0.2, "adjustability": 0.3,
        "internalStandards": 0.3, "externalStandards": 0.4
      },
      "actionTendency": { "dominant": "ANTAGONISM", "intensity": 0.7, "secondary": ["AVOIDANCE"] },
      "driveDeltas": {
        "curiosity": 0.0, "competence": -0.2, "affiliation": -0.8, "autonomy": 0.5
      },
      "capsInputs": { "trust_betrayed": 0.9, "relationship_loss": 0.7, "social_threat": 0.5 },
      "goalImpacts": [
        { "goal": "Motherhood", "relationship": "blocks", "urgencyDelta": 0.0 },
        { "goal": "Financial Independence", "relationship": "enables", "urgencyDelta": 0.3 }
      ],
      "relationship": { "otherAgent": "diego-rivera", "qualitySignal": "NEGATIVE", "trustTrajectory": "decreasing" },
      "confidence": { "origin": "STATED", "value": 0.85 },
      "subThoughts": [
        { "text": "Diego and Cristina's betrayal cut deeper than any physical pain", "type": "affect-observation", "entity": "diego-rivera" },
        { "text": "I cut my hair", "type": "intention", "entity": "frida-kahlo" },
        { "text": "stopped wearing the Tehuana dresses he loved", "type": "intention", "entity": "frida-kahlo" }
      ],
      "habituation": { "novelty": "novel", "score": 0.95 },
      "temporalPeriod": "1934",
      "newAttributes": {
        "extraction-method": "llm-enrich",
        "extraction-pass": "phase-2a-passage",
        "enrichment-version": "v1.0"
      }
    }
  ],
  "newRelationshipMemory": {
    "text": "Diego's affair with Cristina destroyed Frida's trust",
    "otherAgent": "diego-rivera",
    "qualitySignal": "NEGATIVE"
  },
  "reflectionCandidate": null,
  "moodSnapshot": { "p": -0.7, "a": 0.6, "d": -0.4 },
  "checklistCompletion": {
    "affect": true, "occ": true, "sec": true, "tendencies": true,
    "drives": true, "caps": true, "goals": true, "relationship": true,
    "confidence": true, "subThoughts": true, "habituation": true,
    "traits": false, "temporal": true, "reflection": true, "mood": true, "gut": true
  }
}
```

### 5.3 Orchestrator Responsibilities

1. **Tier assignment** (after Phase 1): compute depth tiers from NLP concordance mention counts + Phase 1 edge counts
2. **Phase 2a dispatch:** for each passage with Central or Supporting artifacts, dispatch a subagent with the type-discriminated checklist
3. **Phase 2b dispatch** (after all 2a completes): for each Central-tier entity, dispatch a subagent with the full entity context
4. **Apply enrichments:** after each subagent completes:
   - Update memory attributes via `CaseMemoryStore.enrichAttributes()`
   - Update node PAD via `MindMapStore.updateNode()`
   - Create new relationship/reflection/mood memories
   - Add sub-thought attributes
   - Tag all enrichments with `enrichment-version` and `enrichment-timestamp`
5. **Resolution dictionary:** after Phase 1, write discovered aliases to the resolution dictionary (§2.8) for future NLP runs
6. **Validation:** check `checklistCompletion` — flag any `false` values that should have been `true` per the type-discriminated table
7. **Progress tracking:** log enrichment progress per passage and per entity, including tier breakdown
8. **Output validation:** validate all subagent output before applying enrichments:
   - PAD values must be in [-1, +1]
   - SEC values must be in [0, 1] (except `conduciveness` which is [-1, +1])
   - Intensity values must be in [0, 1]
   - Emotion types must be from the 23 OCC enum
   - Action tendencies must be from the 9 Frijda enum
   - ConfidenceOrigin must be one of: `STATED`, `INFERRED`, `SPECULATED`, `UNKNOWN`
   - Confidence value must be in [0, 1]
   - `checklistCompletion` must match the type-discriminated table — items expected for this type must be `true`
9. **Error handling:** invalid subagent output is quarantined and retried once with the same input. Persistent failures (two consecutive invalid outputs for the same artifact) are logged in the coverage report as `enrichment-failed` with the error reason and the invalid output preserved for debugging. The pipeline continues — a single failed enrichment does not block other artifacts.

---

## 6. Quality Gates

### 6.1 Completeness Checks

After all Phase 2 enrichment is complete, verify:

**Nodes:**
- [ ] Every node has PAD values (pleasure, arousal, dominance all non-null)
- [ ] Every node has a confidence value with an origin
- [ ] Every PERSON node has at least one trait (`Personable`)
- [ ] Every GOAL node has `horizon`, `status`, `urgency`, `need-tier` properties
- [ ] Every ACTIVITY node has `validFrom` or `period`
- [ ] Every PLACE node has at least `city` or `country`

**Memories:**
- [ ] Every experience memory has all 8 SEC dimensions (`sec-*` attributes)
- [ ] Every experience memory has `primary-emotion` and `primary-intensity`
- [ ] Every experience memory has `action-tendency` and `tendency-intensity`
- [ ] Every experience memory has `drive-*-delta` for all 4 axes
- [ ] Every Central-tier experience memory has `caps-inputs` (at least one input node) — Phase 2b
- [ ] Every experience memory has `source-uri`, `source-start`, `source-end` (provenance)
- [ ] Every experience memory has `habituation-novelty` and `habituation-score`
- [ ] Every enrichment has `enrichment-version` and `enrichment-timestamp` attributes

**Relationships:**
- [ ] Every PERSON node has relationship memories for all directly connected people
- [ ] Every relationship memory has `quality-signal` and `other-agent`

**Goals:**
- [ ] Every GOAL node has PAD affect values
- [ ] Every GOAL has at least one edge (enables/blocks/contributes-to) to another entity

**Provenance:**
- [ ] No memory has `extraction-pass=phase-2-enrichment` without `source-uri` (all enrichments trace to source)
- [ ] No summary-of-summary: every Phase 2 enrichment has an `extraction-method` that is NOT applied to a Phase 1 summary

**Personality:**
- [ ] Primary subject has AMPD scores for all 25 PID-5 facets
- [ ] Primary subject has Jungian function stack with 4+ functions and weights summing to ~1.0
- [ ] Primary subject has OCEAN scores for all 5 dimensions
- [ ] Primary subject has attachment style with anxiety and avoidance scores
- [ ] Primary subject has at least 1 situational profile with facet deltas

**Cognitive Schemas:**
- [ ] Primary subject has at least 3 cognitive schemas across at least 2 schema types
- [ ] Every cognitive schema node has `schema-type`, `Confidence`, and `Schemalike` trait

**Identity:**
- [ ] Every central-tier PERSON node has canonical first/last name
- [ ] Every central-tier PERSON node has pronouns (subject/object/possessive/reflexive)

**Behavioural Attractors:**
- [ ] Primary subject has at least 2 behavioural attractors with trigger and response

**Beliefs:**
- [ ] At least 3 belief nodes in COGNITIVE subgraph for primary subject
- [ ] Every belief node has `cognitive-kind` and `Confidence`

**Cultural Context:**
- [ ] At least 1 cultural context node in CULTURAL subgraph
- [ ] Every cultural context node has at least 1 norm

**Forward-looking (soft gates — warn, don't fail):**
- [ ] Primary subject has moral foundation weights for all 6 dimensions
- [ ] Primary subject has at least 1 defense mechanism identified
- [ ] Primary subject has risk attitude assessed
- [ ] Primary subject has at least 1 affinity domain scored

### 6.1b Entity Mention Coverage

The `mentioned-entities` attribute (see Foundational Principles: Single-Pass Entity Detection) enables bidirectional integrity checking:

- [ ] **Node→Memory coverage:** Every entity with ≥3 edges should appear in at least one memory's `mentioned-entities`. An entity with rich graph connections but zero memory mentions is a cross-referencing gap — the entity exists in the graph but has no narrative evidence.
- [ ] **Memory→Node coverage:** Every entity name in a memory's `mentioned-entities` must correspond to a node in the MindMap. An entity referenced in memories but absent from the node list is a potential extraction gap.
- [ ] **Bidirectional integrity:** If the UI auto-links entity X in memory M's text, then entity X's cross-reference query must return memory M. The `mentioned-entities` index is the single source of truth for both directions.
- [ ] **No orphan mentions:** No `mentioned-entities` entry should contain an entity name that doesn't match any node (accounting for first-name matching rules).

### 6.1c Reference Overlay Completeness

- [ ] Every entity in the corpus has an entry in `reference-overlay.json`
- [ ] Every entry has a non-empty `description` (general knowledge)
- [ ] Every entry has a non-empty `context` (role in the biography)
- [ ] Entity names in the overlay match entity names in the corpus (no type suffixes like "(person)")
- [ ] Overlay provenance fields are set: `source`, `generated`, `version`

### 6.2 Consistency Checks

- [ ] PAD values on nodes are consistent with the emotions on related memories (e.g., a node with P=+0.8 should not have only DISTRESS/ANGER memories)
- [ ] Goal status matches event history (a "completed" goal should have a contributing outcome memory)
- [ ] Temporal ordering is consistent (no cause-effect reversal)
- [ ] CAPS input activations are consistent with the emotions produced (e.g., `trust_betrayed=0.9` should correlate with ANGER or DISTRESS, not JOY)

### 6.3 NLP Baseline Coverage Thresholds

The NLP concordance index (Phase 0) is the completeness audit tool. After Phase 1, every NLP-identified entity must be accounted for — either covered by a MindMap node or explicitly excluded with a documented reason.

**Minimum coverage thresholds per entity type:**

| NLP Type | Threshold | Rationale |
|---|---|---|
| `PERSON` | **95%** | People are rarely irrelevant in biographical text — almost every named person matters |
| `GPE` / `LOC` | **80%** | Some locations are incidental (mentioned in passing, no emotional significance) |
| `ORG` | **75%** | Organizations may be background context (newspaper names, generic institutions) |
| `DATE` | **90%** | Temporal anchoring is critical for timeline construction — most dates matter |
| `WORK_OF_ART` | **85%** | Creative works are usually significant in an artist's biography |

If coverage falls below these thresholds, the gap report must be reviewed before proceeding to Phase 2. Gaps are not automatically wrong — but every gap must have a reason.

### 6.4 Coverage Report

Generate a coverage report showing:

| Metric | Value |
|--------|-------|
| **NLP baseline** | |
| NLP entities identified | N (by type) |
| NLP coverage after Phase 1 | % per type (see §2.5) |
| NLP gaps without documented reason | Count (must be 0) |
| Temporal expressions unanchored | Count |
| **Phase 1** | |
| Total passages processed | N |
| Total nodes created | N |
| Total memories created | N |
| **Phase 2** | |
| Nodes with complete PAD | N / total (%) |
| Memories with complete SEC | N / total (%) |
| Memories with OCC emotions | N / total (%) |
| Memories with sub-thoughts | N / total (%) |
| Memories with CAPS inputs | N / total (%) |
| Checklist completion rate | Average % across all subagent runs |
| **Entity Mention Index** | |
| Memories with mentioned-entities | N / total (%) |
| Entities with ≥3 edges but no memory mentions | Count (must be 0) |
| Orphan mentions (entity name not in node list) | Count (must be 0) |
| **Reference Overlay** | |
| Overlay entries | N / total entities (%) |
| Entries with external links (Wikipedia/Wikidata) | N / total (%) |
| **Personality** | |
| PID-5 facets extracted | N / 25 |
| Jungian functions extracted | N / 8 |
| Situational profiles | N / 5 modes |
| **Cognitive Schemas** | |
| Schema nodes | N (by type) |
| **Identity** | |
| Central entities with identity | N / total central (%) |
| **Forward-looking** | |
| Moral foundations assessed | Yes/No |
| Defense mechanisms identified | Count |
| Affinity domains scored | N / 9 |
| **Tier breakdown** | |
| Central entities | Count, Phase 2a + 2b + 3 completion % |
| Supporting entities | Count, Phase 2a completion % |
| Peripheral entities | Count (basic nodes only, no enrichment) |

---

## 7. Worked Example

**Passage:** "Diego and Cristina's betrayal cut deeper than any physical pain. I cut my hair, stopped wearing the Tehuana dresses he loved."

**Source:** `frida-biography:037` (char 14280-14402)

### 7.1 Phase 1 Output

**Entities identified:**
- Diego Rivera (existing PERSON node)
- Cristina Kahlo (existing PERSON node)
- Frida Kahlo (existing PERSON, subject)

**Edges identified:**
- `affair-with`: Diego Rivera → Cristina Kahlo (if not already present)

**Experience memory created:**

```
domain:     experience
text:       Diego and Cristina's betrayal cut deeper than any physical pain.
            I cut my hair, stopped wearing the Tehuana dresses he loved.
event-type: observation
subject:    frida-kahlo
period:     1934
source-uri: /corpus/frida-kahlo-biography.txt
source-start: 14280
source-end:   14402
passage-id: frida-biography:037
extraction-method: llm-extract
extraction-pass: phase-1-structural
```

### 7.2 Phase 2 Enrichment — Full Checklist

#### 3.1 Affect (PAD)

| Dimension | Value | Justification |
|-----------|-------|---------------|
| P (Pleasure) | **-0.75** | Betrayal by husband and sister — deep emotional pain |
| A (Arousal) | **+0.60** | Highly activated — compelled to take visible action (cutting hair, changing dress) |
| D (Dominance) | **-0.40** | Loss of relational power, but reclaiming agency through defiance |

#### 3.2 OCC Emotions

| # | Emotion | Intensity | Source | Justification |
|---|---------|-----------|--------|---------------|
| Primary | **ANGER** | 0.80 | INTRINSIC | Reproach at Diego's action + distress at the outcome = compound ANGER |
| Secondary | **DISTRESS** | 0.70 | INTRINSIC | Undesirable event — loss of trust |
| Secondary | **REPROACH** | 0.65 | INTRINSIC | Diego's action judged against moral standards |
| Secondary | **SHAME** | 0.30 | INTRINSIC | Self-blame component — "what did I fail to provide?" |
| Secondary | **HATE** | 0.40 | INTRINSIC | Negative object-based emotion toward the situation |

#### 3.3 Appraisal (SEC)

| Dimension | Value | Justification |
|-----------|-------|---------------|
| `relevance` | **1.0** | Core relationship — maximally relevant to well-being |
| `novelty` | **0.9** | First betrayal by sister — unprecedented |
| `urgency` | **0.6** | Not physically dangerous, but emotionally acute |
| `conduciveness` | **-0.85** | Severely hinders affiliation, trust, and family goals |
| `controllability` | **0.2** | Cannot undo the affair; can only control her own response |
| `adjustability` | **0.4** | She adapts by changing her appearance and asserting independence |
| `internal-standards` | **0.2** | Deep violation of personal values (loyalty, family) |
| `external-standards` | **0.3** | Affair with a sibling violates social norms |

#### 3.4 Action Tendencies

| Tendency | Intensity | Justification |
|----------|-----------|---------------|
| **ANTAGONISM** (dominant) | 0.70 | Active defiance: cutting hair and rejecting the Tehuana dress are confrontational acts aimed at Diego |
| **AVOIDANCE** (secondary) | 0.50 | Withdrawal from the intimacy symbols that defined the marriage |
| **DOMINANCE** (secondary) | 0.45 | Reclaiming personal agency through self-directed transformation |

#### 3.5 Drive Impact

| Axis | Delta | Justification |
|------|-------|---------------|
| Curiosity | **0.0** | No curiosity impact |
| Competence | **-0.15** | Mild blow to self-concept as a partner, but not to artistic competence |
| Affiliation | **-0.85** | Devastating blow to social bonding — trust in husband and sister both destroyed |
| Autonomy | **+0.60** | Strong autonomy activation — hair cutting and dress change are declarations of independence |

#### 4.6 CAPS Input Activation

| Input Node | Activation | Justification |
|-----------|-----------|---------------|
| `trust_betrayed` | **0.95** | Core betrayal by spouse and sibling |
| `relationship_loss` | **0.70** | Marriage effectively broken |
| `social_threat` | **0.50** | Public knowledge of the affair threatens social standing |
| `psychological_threat` | **0.65** | Identity threat — the Tehuana dress was part of how she defined herself for Diego |
| `agency_granted` | **0.40** | Self-directed response demonstrates agency in crisis |
| `norm_violation_observed` | **0.60** | Sister-husband affair violates kinship norms |

**Expected CAPS outputs:** High `withdraw` + high `assert` + moderate `fight` — approach-avoidance conflict typical of betrayal trauma.

#### 3.7 Goal Impact

| Goal | Relationship | State Impact | Urgency Delta |
|------|-------------|-------------|---------------|
| Artistic Recognition | `enables` (indirectly — pain fuels art) | No change | 0.0 |
| Physical Recovery | No impact | No change | 0.0 |
| Motherhood | `blocks` (marital breakdown reduces motherhood prospects) | Active → Blocked | 0.0 |
| Financial Independence | `enables` (independence drive strengthened) | Active → More urgent | +0.3 |
| Political Impact | No direct impact | No change | 0.0 |

#### 4.8 Relationship Assessment

| Field | Value |
|-------|-------|
| Quality signal | **NEGATIVE** |
| Other agent | `diego-rivera` |
| Trust trajectory | **Decreasing** (sharply — from trusted to betrayed) |
| Stage transition | Trusted → Estranged |

Additional relationship memory for Cristina:

| Field | Value |
|-------|-------|
| Quality signal | **NEGATIVE** |
| Other agent | `cristina-kahlo` |
| Trust trajectory | **Decreasing** |
| Stage transition | Family → Betrayed |

#### 3.9 Confidence

| Field | Value | Justification |
|-------|-------|---------------|
| Origin | **STATED** | Documented in multiple biographies and Frida's own diary entries |
| Value | **0.90** | Well-established historical fact |
| Decay reference | None | Historical fact does not decay |

#### 4.10 Sub-thought Decomposition

| # | Text | Type | Entity |
|---|------|------|--------|
| 1 | "Diego and Cristina's betrayal cut deeper than any physical pain" | `affect-observation` | diego-rivera, cristina-kahlo |
| 2 | "cut deeper than any physical pain" | `evaluative` | frida-kahlo |
| 3 | "I cut my hair" | `intention` (executed) | frida-kahlo |
| 4 | "stopped wearing the Tehuana dresses he loved" | `intention` (executed) | frida-kahlo |

#### 3.11 Habituation

| Field | Value | Justification |
|-------|-------|---------------|
| Novelty | **Novel** | First betrayal by sister; while Diego's infidelity was known, Cristina's involvement is new |
| Score | **0.92** | Highly novel — changes the nature of both relationships simultaneously |
| Echoes | Diego's previous affairs (partial habituation to infidelity, but not this specific betrayal) |

#### 4.12 Trait Assignment

No new traits required — Diego, Cristina, and Frida already have `Personable` trait from Phase 1.

#### 4.13 Temporal Anchoring

| Field | Value |
|-------|-------|
| Period | 1934 |
| validFrom | (approximate — set on related activity node if one exists) |
| Ordering | After "Marriage to Diego (1929)", before "Paris Exhibition (1939)" |

#### 3.14 Reflection Candidate

**Yes** — this passage warrants a reflection.

```
domain:     reflection
text:       Betrayal by someone you trust completely doesn't just break the
            relationship — it breaks the framework through which you
            understand relationships. Diego's affairs were painful but
            expected. Cristina's involvement rewrote the rules.
level:      1
source-memory-ids: <id of the experience memory above>
```

#### 4.15 Mood Snapshot

```
domain:     mood
pleasure:   -0.70
arousal:    +0.60
dominance:  -0.30
period:     1934
```

#### 3.16 Gut Feeling

**Yes** — the passage describes an instinctive physical response (cutting hair is a somatic act).

| Field | Value |
|-------|-------|
| Valence | **AVOID** (pulling away from the relationship's symbols) |
| Intensity | 0.85 |
| Resonance | "The body knew before the mind decided — the scissors were the body's answer" |

### 7.3 Checklist Completion

| Dimension | Complete | Notes |
|-----------|----------|-------|
| Affect (PAD) | Yes | P=-0.75, A=+0.60, D=-0.40 |
| OCC Emotions | Yes | 5 emotions identified |
| SEC Appraisal | Yes | All 8 dimensions evaluated |
| Action Tendencies | Yes | 3 tendencies identified |
| Drive Impact | Yes | All 4 axes evaluated |
| CAPS Inputs | Yes | 6 input nodes activated |
| Goal Impact | Yes | 5 goals evaluated |
| Relationship | Yes | 2 relationships assessed |
| Confidence | Yes | STATED, 0.90 |
| Sub-thoughts | Yes | 4 sub-thoughts decomposed |
| Habituation | Yes | Novel, score 0.92 |
| Traits | Yes (no change needed) | Existing traits sufficient |
| Temporal | Yes | Period: 1934 |
| Reflection | Yes | Level 1 reflection generated |
| Mood | Yes | Snapshot recorded |
| Gut Feeling | Yes | AVOID, intensity 0.85 |
| SEC Agency | Yes | self-agency=0.1 (Frida didn't cause it), other-agency=0.95 (Diego and Cristina did) |
| Goal Taxonomy | Yes | contentDomain: social-relating, motivationOrigin: intrinsic |
| CAPS Training Labels | Yes | trust_betrayed:0.95 → ANTAGONISM+AVOIDANCE, social_threat:0.5 → AVOIDANCE |
| Belief Entrenchment | N/A | First occurrence — no prior belief to revise |
| Expectation-Violation | Yes | Strong violation — trusted sister, expected loyalty |

**Phase 3 items** (§4.17–§4.18, §4.25–§4.29) are assessed at entity level, not per passage. They require the full corpus context and are evaluated once for the primary subject after all passage-level enrichment completes.

**Phase 2 passage-level completion: 21/21 (100%)**
**Phase 3 items: assessed separately at entity level**

---

## Appendix A — LLM Prompt Templates

Concrete prompt templates for each pipeline phase. These are starting points — refine based on output quality.

### A.1 Phase 0.5: NLP Gap Sweep

**System prompt:**

```
You are an entity extraction auditor. Given a passage and a list of entities already
identified by NLP tools, your job is to find entities the NLP MISSED. Do not re-identify
entities already in the list. Focus on:
- Metaphorical or indirect references (e.g., "the Blue House" = a place)
- Implicit subjects (pronouns, role references like "my doctor", "the children")
- Abstract concepts treated as entities (e.g., "surrealism", "pain", "independence")
- Works of art, creative works, or events referenced by description not title

Return ONLY newly discovered entities not already in the provided list.
```

**User prompt:**

```
Entities already identified by NLP:
{{nlpEntityList}}

Known aliases from resolution dictionary:
{{resolutionDictionary}}

Passage ({{passageId}}):
"{{passageText}}"

List any entities mentioned in this passage that are NOT in the list above.
For each, provide:
- name: canonical name
- type: PERSON | PLACE | ORG | ACTIVITY | GOAL | PROJECT | CONCEPT
- confidence: 0.0-1.0
- reason: why NLP missed it
```

**Expected output:**

```json
{
  "newEntities": [
    { "name": "Casa Azul", "type": "PLACE", "confidence": 0.9, "reason": "referred to as 'the Blue House'" }
  ]
}
```

### A.2 Phase 1: Structural Extraction

**System prompt:**

```
You are a biographical knowledge graph builder. Given a passage from a biography and a
list of candidate entities (from NLP), extract the structural knowledge: classify entities,
identify relationships, and create experience memories.

Rules:
- Use the NLP candidate list — confirm, reclassify, or exclude each candidate
- Every extracted artifact MUST reference the passage ID for provenance
- Experience memories should be 1-3 sentence summaries of what happened
- Classify event-type as: observation (saw/noticed/learned), action (did/chose/created),
  outcome (resulted-in/achieved/failed)
- For formative events (childhood, adolescence, early adulthood character-shaping events),
  use FormativeExperience type with developmental-period and situation-types
- When contradictory to earlier passages, create the memory anyway with a contradicts attribute
```

**User prompt:**

```
Passage ({{passageId}}):
"{{passageText}}"

NLP candidates for this passage:
{{nlpCandidates}}

Existing graph context (nodes already created):
{{existingNodes}}

Extract:
1. Entity classifications (confirm/reclassify/exclude each NLP candidate)
2. New edges between entities mentioned in this passage
3. Experience memories with event-type and provenance
```

**Expected output:**

```json
{
  "entityClassifications": [
    { "nlpName": "Diego Rivera", "confirmed": true, "subgraphType": "person" },
    { "nlpName": "the Blue House", "confirmed": true, "subgraphType": "place", "canonicalName": "Casa Azul" }
  ],
  "edges": [
    { "source": "Frida Kahlo", "target": "Diego Rivera", "type": "married-to", "confidence": "STATED" }
  ],
  "memories": [
    {
      "text": "Diego and Cristina's betrayal cut deeper than any physical pain.",
      "eventType": "observation",
      "subject": "frida-kahlo",
      "period": "1934",
      "isFormative": false
    }
  ],
  "excludedEntities": [
    { "nlpName": "Hotel Reforma", "reason": "incidental venue mention, no emotional significance" }
  ]
}
```

### A.3 Phase 2a: Passage-Level Enrichment

**System prompt:**

```
You are a cognitive psychologist analysing biographical text. Given an original passage
and the artifacts already extracted from it, apply the cognitive enrichment checklist.

For each artifact, evaluate ONLY the checklist items applicable to its type.
Use the ORIGINAL passage text for your assessment, not the stored summary.

Value ranges:
- PAD dimensions: [-1, +1]
- SEC dimensions: [0, 1] (except conduciveness: [-1, +1])
- Intensities: [0, 1]
- OCC emotions: one of the 23 types (JOY, DISTRESS, INTEREST, HOPE, FEAR,
  SATISFACTION, DISAPPOINTMENT, RELIEF, FEARS_CONFIRMED, PRIDE, SHAME, REPROACH,
  ADMIRATION, GRATITUDE, ANGER, REMORSE, GRATIFICATION, HAPPY_FOR, PITY,
  RESENTMENT, GLOATING, LOVE, HATE)
- Action tendencies: one of the 9 types (APPROACH, AVOIDANCE, ATTENDING, REJECTION,
  ANTAGONISM, INTERRUPTION, SUBMISSION, DOMINANCE, INDIFFERENCE)
- Cognitive distortions: any of (all_or_nothing, catastrophizing, overgeneralization,
  mental_filter, disqualifying_positive, mind_reading, fortune_telling, magnification,
  emotional_reasoning, should_statements, labelling, personalization)
- SEC agency (optional, for attribution episodes only):
  self-agency [0, 1] — did the subject's own action cause this?
  other-agency [0, 1] — did another person's action cause this?
  Assess only when the passage involves attribution emotions (pride, shame, gratitude,
  admiration, anger, reproach). Store as sec-self-agency and sec-other-agency attributes.

Every value must have a justification. Low/neutral values are valid — they indicate
emotional neutrality, not a gap.
```

**User prompt:**

```
Original passage ({{passageId}}):
"{{passageText}}"

Artifacts to enrich:
{{artifactList}}

Graph context (neighbouring nodes and edges):
{{graphContext}}

Checklist type: {{checklistType}} (items: {{applicableItems}})
Depth tier: {{tier}}

Apply the enrichment checklist. Return the enrichment JSON.
```

**Expected output:** (see §5.2 for the full JSON structure)

### A.4 Phase 2b: Entity-Level Enrichment

**System prompt:**

```
You are a cognitive psychologist building a holistic psychological profile of a
biographical subject. You have access to the entity's complete knowledge graph:
all edges, all memories, and all Phase 2a enrichments.

Your job is to assess the entity-level cognitive dimensions that require full context:
- Drive profile (4 axes: curiosity, competence, affiliation, autonomy)
- CAPS input activation patterns (which situations consistently activate which inputs?)
- Goal system assessment (how do goals relate to each other and to the subject's drives?)
  Include: contentDomain (from: morality-and-virtue, religion-and-spirituality,
  self-actualisation, avoidance, social-relating, health, family,
  mastery-and-competence, financial-and-occupational), contentSubdomain,
  motivationOrigin (intrinsic/identified/introjected/external), clarity [0-1],
  evidenceBasis
- Reflection synthesis (what insights emerge from the pattern of experiences?)
- Behavioural attractors (what recurring approach/avoidance patterns exist?
  For each: name, description, trigger, response, strength [0-1])
- Entity identity (canonical names, pronouns, preferred name forms, aliases, alter egos)
- Relationship BDI (for each significant relationship: beliefs about the other,
  desires regarding the relationship, intentions toward the other)
- Belief extraction (core beliefs with cognitiveKind: belief/intention/judgment,
  entity references, confidence)

For the primary subject, also infer the disposition profile (5 axes).
```

**User prompt:**

```
Entity: {{entityName}} ({{subgraphType}})

Full context:
- Edges: {{edgeList}}
- Memories (top 20 by significance): {{topMemories}}
- Memory summary (if >30 total): {{memorySummary}}
- Phase 2a enrichments: {{phase2aResults}}

Assess:
1. Overall drive profile (baseline levels, not deltas)
2. Recurring CAPS input patterns
3. Goal system coherence (with contentDomain, motivationOrigin, clarity, evidenceBasis)
4. Reflection synthesis (level 1-2)
5. Behavioural attractors (recurring approach/avoidance patterns with triggers)
6. Entity identity (canonical names, pronouns, preferred forms, aliases)
7. Relationship BDI (for significant relationships: beliefs, desires, intentions)
8. Core beliefs (with cognitiveKind, entity references, confidence)
9. Disposition profile (if primary subject)
```

**Expected output:**

```json
{
  "driveProfile": {
    "curiosity": { "baseline": 0.6, "justification": "..." },
    "competence": { "baseline": 0.7, "justification": "..." },
    "affiliation": { "baseline": 0.8, "justification": "..." },
    "autonomy": { "baseline": 0.9, "justification": "..." }
  },
  "capsPatterns": [
    { "pattern": "betrayal → trust_betrayed + social_threat → ANTAGONISM + AVOIDANCE", "frequency": 3 }
  ],
  "goalCoherence": { "summary": "...", "conflicts": [], "synergies": [] },
  "reflections": [
    { "text": "...", "level": 1, "sourceMemoryIds": ["..."] }
  ],
  "dispositionProfile": {
    "socialOrient": { "value": 0.6, "justification": "..." },
    "ruleFollowing": { "value": 0.3, "justification": "..." },
    "riskAppetite": { "value": 0.7, "justification": "..." },
    "autonomy": { "value": 0.9, "justification": "..." },
    "conflictMode": { "value": 0.7, "justification": "..." }
  }
}
```

### A.5 Phase 3: Personality Profile Extraction

**System prompt:**

```
You are a personality psychologist assessing a biographical subject across multiple
validated frameworks. For EACH framework, provide your assessment with specific
biographical evidence citations. Assess independently — do not let one framework's
result bias another.

Frameworks to assess:
1. OCEAN / Big Five (5 dimensions, 0.0–1.0 each)
2. MBTI (one of 16 types)
3. Jungian cognitive function stack (8 functions with weights summing to ~1.0,
   top 4: dominant ~0.35, auxiliary ~0.20, tertiary ~0.15, inferior ~0.10)
4. Enneagram (type 1–9 + optional wing)
5. DISC (primary + optional secondary quadrant)
6. Belbin team roles (primary + optional secondary)
7. Thomas-Kilmann conflict mode (primary style)
8. SDI — Strength Deployment Inventory (primary motivational value)
9. AMPD — DSM-5 Alternative Model (25 PID-5 facets, 0–100, 50 = population average):
   callousness, manipulativeness, grandiosity, deceitfulness, attention-seeking,
   hostility, suspiciousness, intimacy-avoidance, emotional-lability, anxiousness,
   risk-taking, impulsivity, withdrawal, anhedonia, depressivity, perseveration,
   rigid-perfectionism, distractibility, separation-insecurity, restricted-affectivity,
   irresponsibility, cognitive-perceptual-dysregulation, eccentricity, submissiveness,
   unusual-beliefs
10. Attachment style (secure/anxious-preoccupied/dismissive-avoidant/fearful-avoidant
    + anxiety 0–1 + avoidance 0–1)
11. Locus of control (internal/external, general + per domain)
12. Archetypes — Hartwell & Chen taxonomy (primary, secondary, optional tertiary
    from 48 sub-archetypes across 12 families)
13. Published assessments (if known from academic literature — note but assess
    independently)

Additionally assess:
- Situational personality profiles: for each of 5 modes (stress, flow,
  social_collaborative, social_competitive, social_hierarchical), identify
  which AMPD facets shift and by how much (integer deltas, range [-50, +50]).
  Only include modes and facets with clear biographical evidence.
- Moral foundations (Haidt): 6 dimensions [0, 1] — care, fairness, loyalty,
  authority, sanctity, liberty
- Defense mechanisms (Vaillant): primary + secondary mechanisms, maturity level 1–4
- Risk attitude: loss_aversion_magnitude [0, 1], reference_point_sensitivity [0, 1]
- Affinity profile: domain preferences from (morality-and-virtue,
  religion-and-spirituality, self-actualisation, avoidance, social-relating,
  health, family, mastery-and-competence, financial-and-occupational),
  each [0, 1]

Respond with JSON only.
```

**User prompt:**

```
Subject: {{subjectName}}

Full corpus context:
- All memories ({{memoryCount}} total): {{memorySummary}}
- All edges: {{edgeList}}
- All Phase 2a + 2b enrichments: {{enrichmentSummary}}
- Biographical timeline: {{timeline}}

Assess all frameworks, situational profiles, and forward-looking dimensions.
```

**Expected output:**

```json
{
  "frameworks": {
    "ocean": {"openness": 0.8, "conscientiousness": 0.4, ...},
    "mbti": {"type": "INFP"},
    "jungian_stack": [{"function": "fi", "weight": 0.35}, ...],
    "enneagram": {"type": "type-4", "wing": "5"},
    "ampd": {"callousness": 25, "emotional-lability": 72, ...},
    "attachment": {"style": "fearful-avoidant", "anxiety": 0.7, "avoidance": 0.6}
  },
  "archetypes": [{"rank": 1, "family": "creator", "sub_archetype": "artist"}],
  "situational_profiles": [
    {"mode": "stress", "facet_deltas": {"anxiousness": 15, "emotional-lability": 12}}
  ],
  "moral_foundations": {"care": 0.9, "fairness": 0.7, "loyalty": 0.4, ...},
  "defense_mechanisms": {"primary": "sublimation", "maturity": 4},
  "risk_attitude": {"loss_aversion": 0.6, "reference_point_sensitivity": 0.7},
  "affinity_profile": {"self-actualisation": 0.9, "social-relating": 0.7, ...}
}
```

### A.6 Phase 3: Cognitive Schema Extraction

**System prompt:**

```
You are a cognitive psychologist identifying recurring psychological patterns in a
biographical subject's life. Extract cognitive schemas — stable mental structures
that organise experience, bias perception, and guide behaviour.

Schema types to identify:
1. formative — foundational schemas from childhood/adolescence that persist into
   adulthood (e.g., "abandonment leads to self-reliance")
2. distortion-tendency — systematic biases in thinking (e.g., tendency toward
   catastrophizing under medical stress)
3. appraisal-bias — consistent patterns in how events are evaluated (e.g.,
   "creative challenges are appraised as high-relevance, high-controllability")
4. drive-narrative — recurring motivational themes (e.g., "autonomy is non-negotiable
   and worth any relational cost")
5. behavioural-pattern — stable response patterns to recurring situations (e.g.,
   "betrayal triggers creative transformation, not withdrawal")

For each schema:
- text: a concise description of the schema (1-2 sentences)
- confidence: how confident you are this schema exists [0, 1]
- origin: STATED (subject explicitly articulated it), INFERRED (clear from pattern),
  or SPECULATED (plausible but limited evidence)
- relatedSchemas: IDs of other schemas this one connects to
- properties: any additional structured attributes

Respond with JSON only.
```

**User prompt:**

```
Subject: {{subjectName}}

Full context:
- Memories by domain: {{domainSummary}}
- Phase 2a enrichments (PAD, OCC, SEC patterns): {{enrichmentPatterns}}
- Graph structure: {{graphSummary}}
- Behavioural attractors identified: {{attractors}}
- Personality profile: {{personalityProfile}}

Extract cognitive schemas across all 5 types. Minimum 3 schemas, no maximum.
Focus on schemas with cross-episode evidence — a schema appearing once is an
observation, not a schema.
```

**Expected output:**

```json
{
  "schemas": [
    {
      "id": "schema-001",
      "schemaType": "formative",
      "text": "Physical suffering is inseparable from creative expression — pain is the medium, not the obstacle.",
      "confidence": 0.85,
      "origin": "INFERRED",
      "relatedSchemas": ["schema-003"],
      "properties": {"developmental-period": "adolescence", "trigger": "bus accident 1925"}
    },
    {
      "id": "schema-002",
      "schemaType": "behavioural-pattern",
      "text": "Betrayal triggers creative transformation — the response to relational destruction is artistic construction.",
      "confidence": 0.90,
      "origin": "INFERRED",
      "relatedSchemas": ["schema-001"],
      "properties": {"trigger": "betrayal", "response": "artistic-output"}
    }
  ]
}
```
