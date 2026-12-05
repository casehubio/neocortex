# Extraction Scripts for Methodology-Prescribed Dimensions — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #1289 — Epic: Implement extraction scripts for all methodology-prescribed dimensions
**Issue group:** #594, #604, #591, #598, #602, #543, #490, #790, #600, #538, #416

**Goal:** Add extraction prompts and Java import handlers for 14 methodology-prescribed dimensions (§4.22–§4.35) that currently have zero extraction coverage, then verify 4 existing scripts against methodology.

**Architecture:** Each dimension needs up to 3 deliverables: (1) extraction prompt additions to the appropriate enrichment script (`enrich_cognitive.py`, `enrich_entity.py`, `extract_personality.py`, or `extract_structure.py`), (2) a Java import handler in `memory-seeding` (entry record + type constant + BiographyProfile field + handler class + BiographyLoader wiring), (3) assembly/coverage updates in `assemble_corpus.py`. Dimensions group by extraction phase — passage-level dimensions extend one script, entity-level another, etc.

**Tech Stack:** Python 3 (extraction scripts, Anthropic SDK), Java 21 (handlers, Quarkus CDI), JUnit 5 + AssertJ (tests), InMemoryMindMapStore/InMemoryCaseMemoryStore (test stores)

## Global Constraints

- Extraction prompts use Haiku-class models via `llm_client.py`
- All handler classes are `@ApplicationScoped implements BiographyHandler`
- Entry records use `@JsonIgnoreProperties(ignoreUnknown = true)` for forward compatibility
- Idempotency: handlers check `store.resolveNode()` before creating duplicates
- Provenance: all imported nodes carry `provenance=biographical-import` and `template-ref=<type>.yaml#<id>`
- Confidence: use `PlaceHandler.resolveOrigin()` for ConfidenceOrigin parsing
- BiographyProfile is a record — adding a field requires a backward-compatible secondary constructor
- BiographyLoader: new types need a `case` in the `switch`, a `*File` record, and a list parameter in `loadFile()`
- ENRICHMENT_EXPECTATIONS in `assemble_corpus.py` must be updated for new enrichment keys
- Existing tests use the 16-arg BiographyProfile constructor — new fields must not break them

---

## Batch 1: Phase 2a Passage-Level Extraction Prompts

Extends `enrich_cognitive.py` with 3 new checklist items and updates `assemble_corpus.py` coverage expectations. No Java handler changes — these dimensions produce memory attributes, not new YAML types.

### Task 1: Add Belief Extraction prompt to `enrich_cognitive.py`

§4.24 prescribes extracting beliefs at passage level. The BeliefHandler already exists for YAML import, but `enrich_cognitive.py` doesn't produce belief-related attributes on memories. This task adds the checklist item so each memory is annotated with any beliefs it reveals.

**Files:**
- Modify: `biographies/scripts/enrich_cognitive.py` — add checklist item §15 and `apply_enrichment` key
- Modify: `biographies/scripts/assemble_corpus.py` — add `belief_extraction` to ENRICHMENT_EXPECTATIONS
- Test: manual — run extraction on a sample passage and verify JSON output contains belief fields

**Interfaces:**
- Consumes: existing `CHECKLIST_PROMPT`, `apply_enrichment()`, `validate_enrichment()` patterns
- Produces: `belief_extraction` key on memory objects with structure `{"beliefs": [{"text": "...", "cognitive_kind": "...", "confidence": 0.0-1.0, "entity_refs": ["..."]}]}`

- [ ] **Step 1: Add belief extraction checklist item to CHECKLIST_PROMPT**

After item 14 (Temporal Anchoring), add:

```python
### 15. Belief Extraction (when the passage reveals a held belief)
- belief_extraction: {"beliefs": [{"text": "belief statement", "cognitive_kind": "core-belief|assumption|inference|value|schema", "confidence": 0.0-1.0, "entity_refs": ["entity the belief is about"]}]}
Cognitive kinds:
  core-belief: Fundamental self/world belief ("I am defined by my suffering")
  assumption: Conditional rule about how the world works ("Art requires pain")
  inference: Conclusion drawn from experience ("Diego cannot be faithful")
  value: Ethical or aesthetic principle ("Political art serves the revolution")
  schema: Generalised knowledge structure ("Doctors prolong suffering")
If no beliefs present, omit this field.
```

- [ ] **Step 2: Add `belief_extraction` to `apply_enrichment()` key list**

In the `apply_enrichment` function, add `'belief_extraction'` to the `extra_key` tuple at line ~193:

```python
for extra_key in ('pad', 'pad_justification', 'occ_emotions', 'sec', 'action_tendencies',
                  'cognitive_distortions', 'drive_impact', 'drive_justification',
                  'sub_thoughts', 'confidence', 'confidence_justification',
                  'habituation', 'caps_inputs', 'caps_expected_outputs',
                  'goal_impacts', 'relationship', 'gut_feeling', 'temporal_period',
                  'belief_extraction'):
```

- [ ] **Step 3: Add `belief_extraction` to ENRICHMENT_EXPECTATIONS in `assemble_corpus.py`**

Add `'belief_extraction'` to the `'recommended'` list for the `'experience'` domain:

```python
'experience': {
    'required': ['pad', 'occ_emotions', 'sec_appraisal', 'action_tendencies',
                 'sub_thoughts', 'drive_impact', 'confidence', 'habituation',
                 'caps_inputs', 'goal_impacts'],
    'recommended': ['cognitive_distortions', 'gut_feeling', 'relationship',
                    'belief_extraction'],
},
```

- [ ] **Step 4: Commit**

```bash
git add biographies/scripts/enrich_cognitive.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add belief extraction prompt to enrich_cognitive.py

§4.24 passage-level belief annotation — produces belief_extraction
attribute on experience memories with cognitive_kind, confidence,
and entity_refs.

Refs #1289"
```

### Task 2: Add Expectation-Violation prompt to `enrich_cognitive.py`

§4.32 prescribes identifying expectation-violation episodes at passage level. When a passage describes something the subject didn't expect, annotate with prediction error metadata.

**Files:**
- Modify: `biographies/scripts/enrich_cognitive.py` — add checklist item §16 and `apply_enrichment` key
- Modify: `biographies/scripts/assemble_corpus.py` — add to ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing `CHECKLIST_PROMPT`, `apply_enrichment()` patterns
- Produces: `expectation_violation` key on memory objects with structure `{"expected": "...", "actual": "...", "prediction_error": 0.0-1.0, "domain": "social|physical|professional|emotional"}`

- [ ] **Step 1: Add expectation-violation checklist item to CHECKLIST_PROMPT**

After the belief extraction item (§15), add:

```python
### 16. Expectation-Violation Episodes (when the subject's expectations were violated)
- expectation_violation: {"expected": "what subject expected", "actual": "what actually happened", "prediction_error": 0.0-1.0, "domain": "social|physical|professional|emotional"}
  prediction_error: 0.0 = outcome matched expectations; 1.0 = opposite of expectations
  domain: social (interpersonal), physical (bodily/environmental), professional (career/achievement), emotional (feeling/reaction)
  ONLY record when the biography provides evidence of prior expectations — do not infer unstated expectations.
If no expectation violation present, omit this field.
```

- [ ] **Step 2: Add `expectation_violation` to `apply_enrichment()` key list**

```python
'belief_extraction', 'expectation_violation'):
```

- [ ] **Step 3: Add validation for expectation_violation in `validate_enrichment()`**

```python
ev = enrichment.get('expectation_violation', {})
if isinstance(ev, dict):
    check_range(ev.get('prediction_error'), 0.0, 1.0, "prediction_error")
```

- [ ] **Step 4: Add to ENRICHMENT_EXPECTATIONS**

Add `'expectation_violation'` to `'recommended'` for `'experience'` domain.

- [ ] **Step 5: Commit**

```bash
git add biographies/scripts/enrich_cognitive.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add expectation-violation prompt to enrich_cognitive.py

§4.32 passage-level expectation-violation detection — produces
expectation_violation attribute with prediction error magnitude
and domain classification.

Refs #1289, Refs #600"
```

### Task 3: Add CAPS Training Label prompt to `enrich_cognitive.py`

§4.35 prescribes annotating each experience memory with CAPS situation categories for training data. This is distinct from §4.6 (CAPS input activation levels) — §4.35 is a higher-level category classification.

**Files:**
- Modify: `biographies/scripts/enrich_cognitive.py` — add checklist item §17 and `apply_enrichment` key
- Modify: `biographies/scripts/assemble_corpus.py` — add to ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing `CHECKLIST_PROMPT`, `apply_enrichment()` patterns
- Produces: `caps_training_labels` key on memory objects with structure `{"categories": [{"category": "...", "confidence": 0.0-1.0}]}`

- [ ] **Step 1: Add CAPS training label checklist item to CHECKLIST_PROMPT**

After the expectation-violation item (§16), add:

```python
### 17. CAPS Training Label Annotation (situation category classification)
- caps_training_labels: {"categories": [{"category": "relationship|threat|achievement|social|resource|autonomy|consequence|social_context", "confidence": 0.0-1.0}]}
  This is DIFFERENT from §10 CAPS Input Activation. §10 identifies which specific input nodes are activated.
  This item identifies which SITUATION CATEGORY the experience belongs to — a higher-level classification.
  Each experience may map to multiple categories. Only include categories with confidence > 0.3.
  Categories: relationship (trust, intimacy, rejection), threat (criticism, danger, abandonment),
  achievement (success, failure, challenge), social (groups, comparison, norms),
  resource (scarcity, abundance, gain/loss), autonomy (choice, agency, novelty/routine),
  consequence (outcome evaluation), social_context (others' distress, trust context)
If no clear category, omit this field.
```

- [ ] **Step 2: Add `caps_training_labels` to `apply_enrichment()` key list**

```python
'expectation_violation', 'caps_training_labels'):
```

- [ ] **Step 3: Add validation**

```python
caps_labels = enrichment.get('caps_training_labels', {})
if isinstance(caps_labels, dict):
    for cat in caps_labels.get('categories', []):
        if isinstance(cat, dict):
            check_range(cat.get('confidence'), 0.0, 1.0, "CAPS label confidence")
```

- [ ] **Step 4: Add to ENRICHMENT_EXPECTATIONS**

Add `'caps_training_labels'` to `'recommended'` for `'experience'` domain.

- [ ] **Step 5: Commit**

```bash
git add biographies/scripts/enrich_cognitive.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add CAPS training label prompt to enrich_cognitive.py

§4.35 situation category classification for CAPS training data —
produces caps_training_labels with category and confidence for
each experience memory.

Refs #1289, Refs #416"
```

### Task 4: Add Belief Entrenchment prompt to `enrich_cognitive.py`

§4.30 prescribes tracking belief entrenchment when a passage shows a belief being challenged, reinforced, or revised. This is passage-level (Phase 2a) — the entity-level accumulation (revision count) is a separate Phase 2b task.

**Files:**
- Modify: `biographies/scripts/enrich_cognitive.py` — add checklist item §18 and `apply_enrichment` key
- Modify: `biographies/scripts/assemble_corpus.py` — add to ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing `CHECKLIST_PROMPT`, `apply_enrichment()` patterns
- Produces: `belief_entrenchment` key on memory objects with structure `{"belief": "...", "direction": "reinforced|challenged|revised", "resistance": 0.0-1.0}`

- [ ] **Step 1: Add belief entrenchment checklist item to CHECKLIST_PROMPT**

After the CAPS training label item (§17), add:

```python
### 18. Belief Entrenchment (when a belief is being challenged, reinforced, or revised)
- belief_entrenchment: {"belief": "the belief text", "direction": "reinforced|challenged|revised", "resistance": 0.0-1.0}
  direction: reinforced (belief strengthened by experience), challenged (belief tested but held), revised (belief changed)
  resistance: 0.0 = readily changed; 1.0 = firmly entrenched despite challenge
  A belief reinforced AFTER a challenge shows high resistance (closer to 1.0).
  A belief revised quickly shows low resistance (closer to 0.0).
  ONLY record when the passage explicitly describes a belief being tested or changed.
If no belief entrenchment present, omit this field.
```

- [ ] **Step 2: Add `belief_entrenchment` to `apply_enrichment()` key list**

```python
'caps_training_labels', 'belief_entrenchment'):
```

- [ ] **Step 3: Add validation**

```python
be = enrichment.get('belief_entrenchment', {})
if isinstance(be, dict):
    check_range(be.get('resistance'), 0.0, 1.0, "entrenchment resistance")
```

- [ ] **Step 4: Add to ENRICHMENT_EXPECTATIONS**

Add `'belief_entrenchment'` to `'recommended'` for `'experience'` domain.

- [ ] **Step 5: Commit**

```bash
git add biographies/scripts/enrich_cognitive.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add belief entrenchment prompt to enrich_cognitive.py

§4.30 passage-level belief entrenchment tracking — produces
belief_entrenchment attribute with direction (reinforced/challenged/revised)
and resistance magnitude.

Refs #1289, Refs #490"
```

---

## Batch 2: Phase 2b Entity-Level Extraction Prompts

Extends `enrich_entity.py` with 4 new dimensions. These are assessed per-entity (relationship or goal), not per-memory.

### Task 5: Add Relationship BDI prompt to `enrich_entity.py`

§4.23 prescribes annotating relationship memories with BDI (beliefs, desires, intentions) about each relationship. This extends the existing goals+relationships LLM call.

**Files:**
- Modify: `biographies/scripts/enrich_entity.py` — extend the relationships LLM call prompt with BDI fields
- Modify: `biographies/scripts/assemble_corpus.py` — add to `'relationship'` ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing entity-level enrichment pattern (per-entity LLM calls)
- Produces: `bdi_beliefs`, `bdi_desires`, `bdi_intentions` attributes on relationship memories

- [ ] **Step 1: Read `enrich_entity.py` to find the relationships enrichment call**

Identify the system prompt constant for the goals+relationships call and understand the response format.

- [ ] **Step 2: Extend the relationships prompt with BDI fields**

Add to the relationships section of the LLM prompt:

```python
### Relationship BDI (Beliefs, Desires, Intentions about this relationship)
For each relationship, assess:
- bdi_beliefs: What does the subject believe about this person/relationship? (list of strings)
- bdi_desires: What does the subject want from this relationship? (list of strings)
- bdi_intentions: What does the subject plan to do regarding this relationship? (list of strings)
```

- [ ] **Step 3: Wire BDI fields into the relationship entity output**

In the response processing, extract `bdi_beliefs`, `bdi_desires`, `bdi_intentions` from the LLM response and stamp them onto the relationship entries in the enriched corpus.

- [ ] **Step 4: Add to ENRICHMENT_EXPECTATIONS**

Add `'bdi_beliefs'`, `'bdi_desires'`, `'bdi_intentions'` to `'recommended'` for the `'relationship'` domain.

- [ ] **Step 5: Commit**

```bash
git add biographies/scripts/enrich_entity.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add relationship BDI prompt to enrich_entity.py

§4.23 entity-level BDI annotation — produces bdi_beliefs,
bdi_desires, bdi_intentions attributes on relationship memories.

Refs #1289"
```

### Task 6: Add Theory of Mind prompt to `enrich_entity.py`

§4.27 prescribes assessing the subject's theory of mind about central-tier entities — what they believe others believe, desire, and know.

**Files:**
- Modify: `biographies/scripts/enrich_entity.py` — extend relationships prompt or add new call
- Modify: `biographies/scripts/assemble_corpus.py` — add to ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing entity-level enrichment pattern
- Produces: `tom_beliefs`, `tom_desires`, `tom_knowledge`, `tom_accuracy` attributes on relationship memories

- [ ] **Step 1: Extend the relationships prompt with Theory of Mind fields**

```python
### Theory of Mind (what does the subject believe this person believes/wants/knows?)
- tom_beliefs: What does the subject think this person believes? (list of strings)
- tom_desires: What does the subject think this person wants? (list of strings)
- tom_knowledge: What does the subject think this person knows? (list of strings)
- tom_accuracy: How accurate is the subject's model of this person? [0.0-1.0]
  0.0 = completely wrong mental model; 1.0 = highly accurate understanding
  Assess from biographical evidence of predictions vs outcomes.
```

- [ ] **Step 2: Wire ToM fields into relationship entity output**

- [ ] **Step 3: Add to ENRICHMENT_EXPECTATIONS**

Add `'tom_beliefs'`, `'tom_desires'`, `'tom_knowledge'`, `'tom_accuracy'` to `'recommended'` for `'relationship'`.

- [ ] **Step 4: Commit**

```bash
git add biographies/scripts/enrich_entity.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add Theory of Mind prompt to enrich_entity.py

§4.27 entity-level ToM annotation — produces tom_beliefs, tom_desires,
tom_knowledge, tom_accuracy attributes on relationship memories.

Refs #1289, Refs #591"
```

### Task 7: Add Per-Relationship Cognitive State prompt to `enrich_entity.py`

§4.31 prescribes annotating relationship memories with a full cognitive state snapshot of the relationship itself (not the interaction event).

**Files:**
- Modify: `biographies/scripts/enrich_entity.py` — extend relationships prompt
- Modify: `biographies/scripts/assemble_corpus.py` — add to ENRICHMENT_EXPECTATIONS

**Interfaces:**
- Consumes: existing entity-level enrichment pattern
- Produces: `rel_pleasure`, `rel_arousal`, `rel_dominance`, `rel_trust`, `rel_sec_relevance`, `rel_sec_conduciveness`, `rel_sec_controllability`, `rel_gut_valence`, `rel_gut_intensity`, `rel_goal_relevance` attributes

- [ ] **Step 1: Extend relationships prompt with per-relationship cognitive state**

```python
### Per-Relationship Cognitive State (the relationship itself, not specific interactions)
- rel_pleasure: [-1.0, 1.0] overall emotional valence of the relationship
- rel_arousal: [-1.0, 1.0] activation level of the relationship
- rel_dominance: [-1.0, 1.0] sense of control within the relationship
- rel_trust: [0.0, 1.0] current trust level
- rel_sec_relevance: [0.0, 1.0] how relevant is this relationship to the subject?
- rel_sec_conduciveness: [-1.0, 1.0] does this relationship help or hinder the subject?
- rel_sec_controllability: [0.0, 1.0] how much control does the subject have?
- rel_gut_valence: "APPROACH" | "AVOID" | "CAUTIOUS"
- rel_gut_intensity: [0.0, 1.0]
- rel_goal_relevance: [0.0, 1.0] relevance to the subject's active goals
```

- [ ] **Step 2: Wire per-relationship fields into relationship entity output**

- [ ] **Step 3: Add validation for per-relationship ranges**

- [ ] **Step 4: Add to ENRICHMENT_EXPECTATIONS**

- [ ] **Step 5: Commit**

```bash
git add biographies/scripts/enrich_entity.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add per-relationship cognitive state to enrich_entity.py

§4.31 entity-level relationship cognitive state — produces PAD, trust,
SEC, gut feeling, and goal relevance attributes per relationship.

Refs #1289, Refs #790"
```

### Task 8: Add Motivation Taxonomy prompt to `enrich_entity.py`

§4.33 prescribes tagging goals with Talevich Y-level domains and W-level types, plus cross-tier edges. This extends the existing goals enrichment.

**Files:**
- Modify: `biographies/scripts/enrich_entity.py` — extend goals enrichment prompt
- Modify: `biographies/scripts/assemble_corpus.py` — update goal ENRICHMENT_EXPECTATIONS if applicable

**Interfaces:**
- Consumes: existing entity-level enrichment pattern, GoalHandler already reads `contentDomain`, `contentSubdomain`
- Produces: `content_domain` (G7), `content_subdomain` (G8), cross-tier edge metadata on goal entries

- [ ] **Step 1: Read enrich_entity.py goals section to understand what's already extracted**

- [ ] **Step 2: Extend goals prompt with motivation taxonomy fields**

```python
### Motivation Taxonomy (Talevich Y-level and W-level classification)
For each goal, classify:
- content_domain: Y-level domain — one of: achievement, affiliation, altruism, autonomy, balance, closure, engagement, mastery-and-competence, self-expression
- content_subdomain: W-level type — e.g., achievement, power, intimacy, nurturance, etc. (25 Talevich types)
- motivation_origin: "intrinsic" | "extrinsic" | "internalised" | "identified"
- cross_tier_links: [{"target_goal": "goal name", "relationship": "contributes-to|decomposes-into"}]
```

- [ ] **Step 3: Wire taxonomy fields into goal entity output**

- [ ] **Step 4: Commit**

```bash
git add biographies/scripts/enrich_entity.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add motivation taxonomy prompt to enrich_entity.py

§4.33 entity-level motivation taxonomy — produces content_domain,
content_subdomain, motivation_origin, and cross-tier goal links.

Refs #1289, Refs #538"
```

---

## Batch 3: Phase 1 Cultural Context Extraction Prompt

The CulturalContextHandler already exists. This batch adds the extraction prompt to `extract_structure.py`.

### Task 9: Add Cultural Context extraction prompt to `extract_structure.py`

§4.22 prescribes extracting cultural context nodes at Phase 1 (structural extraction). The handler exists — this adds the prompt that feeds it.

**Files:**
- Modify: `biographies/scripts/extract_structure.py` — add cultural context extraction section
- Modify: `biographies/scripts/assemble_corpus.py` — ensure cultural context coverage tracking

**Interfaces:**
- Consumes: existing Phase 1 structural extraction pattern
- Produces: cultural context entries in corpus with norm properties and association edges

- [ ] **Step 1: Read `extract_structure.py` to understand the entity/edge extraction pattern**

- [ ] **Step 2: Add cultural context extraction to the structural prompt**

```python
### Cultural Context
Extract cultural norms, values, and societal influences that shape the subject.
For each cultural context:
- description: what is the cultural influence?
- norms: [{"name": "norm name", "strength": 0.0-1.0, "description": "how this norm manifests"}]
- context_properties: {"key": "value"} additional metadata
- associations: [{"name": "entity name", "type": "edge type"}] related entities
```

- [ ] **Step 3: Wire cultural context entries into the corpus output**

Ensure they are written as separate entries with `type: cultural-context` for the assembly step to pick up.

- [ ] **Step 4: Commit**

```bash
git add biographies/scripts/extract_structure.py biographies/scripts/assemble_corpus.py
git commit -m "feat(extraction): add cultural context prompt to extract_structure.py

§4.22 Phase 1 cultural context extraction — produces cultural-context
entries with norms, properties, and association edges.

Refs #1289"
```

---

## Batch 4: Phase 3 Subject-Level Extraction Script

New script for subject-level dimensions assessed once from the full corpus: Moral Foundations, Defense Mechanisms, Decision-Making Profile, and Affinity Profile. Plus Java handlers for each.

### Task 10: Create `extract_subject_profile.py` with Moral Foundations

§4.25 prescribes scoring 6 Haidt moral foundations for the primary subject. This is the first dimension in a new Phase 3 script.

**Files:**
- Create: `biographies/scripts/extract_subject_profile.py` — new Phase 3 script
- Modify: `biographies/scripts/assemble_corpus.py` — add subject profile integration
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsEntry.java`
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsHandler.java`
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyTemplateTypes.java` — add constant + layer
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyProfile.java` — add field
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyLoader.java` — add case + File record
- Create: `memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsHandlerTest.java`

**Interfaces:**
- Consumes: `llm_client.py`, `pipeline_state.py`, full corpus JSON
- Produces: `moral_foundations` key in corpus with 6 scores; `MoralFoundationsEntry` for YAML import; MindMap entity properties via handler

- [ ] **Step 1: Write MoralFoundationsHandlerTest**

```java
package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MoralFoundationsHandlerTest {

    @Test
    void writesMoralFoundationScores() {
        var store = new InMemoryMindMapStore();
        var handler = new MoralFoundationsHandler(store);

        var entry = new MoralFoundationsEntry("mf1", "subject-1",
            0.9, 0.7, 0.3, 0.2, 0.6, 0.8,
            Map.of("care", "Acts of compassion throughout life"));

        handler.handle(profileWith(List.of(entry)), "agent-1", "tenant-1");

        var nodes = store.search(
            MindMapQuery.of("tenant-1", 10).withText("subject-1"));
        assertThat(nodes).isNotEmpty();
        var node = nodes.stream()
            .filter(n -> n.properties().containsKey("moral-care"))
            .findFirst();
        assertThat(node).isPresent();
        assertThat(node.get().properties()).containsEntry("moral-care", "0.9");
        assertThat(node.get().properties()).containsEntry("moral-fairness", "0.7");
        assertThat(node.get().properties()).containsEntry("moral-loyalty", "0.3");
        assertThat(node.get().properties()).containsEntry("moral-authority", "0.2");
        assertThat(node.get().properties()).containsEntry("moral-sanctity", "0.6");
        assertThat(node.get().properties()).containsEntry("moral-liberty", "0.8");
    }

    @Test
    void skipsExistingMoralFoundations() {
        var store = new InMemoryMindMapStore();
        var handler = new MoralFoundationsHandler(store);

        var entry = new MoralFoundationsEntry("mf1", "subject-1",
            0.9, 0.7, 0.3, 0.2, 0.6, 0.8, Map.of());
        var profile = profileWith(List.of(entry));

        handler.handle(profile, "agent-1", "tenant-1");
        handler.handle(profile, "agent-1", "tenant-1");

        var nodes = store.search(
            MindMapQuery.of("tenant-1", 10).withText("subject-1"));
        long moralNodes = nodes.stream()
            .filter(n -> n.properties().containsKey("moral-care"))
            .count();
        assertThat(moralNodes).isEqualTo(1);
    }

    private BiographyProfile profileWith(List<MoralFoundationsEntry> entries) {
        return new BiographyProfile("a1", "t1",
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            entries, List.of(), List.of(), List.of());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=MoralFoundationsHandlerTest -DfailIfNoTests=false`
Expected: compilation failure — MoralFoundationsEntry, MoralFoundationsHandler don't exist

- [ ] **Step 3: Create MoralFoundationsEntry record**

```java
package io.casehub.neocortex.memory.seeding.biography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoralFoundationsEntry(
    String id,
    @JsonProperty("entity_ref") String entityRef,
    @JsonProperty("moral_care") Double moralCare,
    @JsonProperty("moral_fairness") Double moralFairness,
    @JsonProperty("moral_loyalty") Double moralLoyalty,
    @JsonProperty("moral_authority") Double moralAuthority,
    @JsonProperty("moral_sanctity") Double moralSanctity,
    @JsonProperty("moral_liberty") Double moralLiberty,
    Map<String, String> evidence
) {}
```

- [ ] **Step 4: Create MoralFoundationsHandler**

```java
package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class MoralFoundationsHandler implements BiographyHandler {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    @Override public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private final MindMapStore store;

    @Inject
    public MoralFoundationsHandler(MindMapStore store) { this.store = store; }

    @Override public Set<String> handledTypes() {
        return Set.of(BiographyTemplateTypes.MORAL_FOUNDATIONS);
    }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.moralFoundations()) {
            String targetId = resolveEntity(entry.entityRef(), tenantId);
            if (targetId == null) continue;

            MindMapNode node = store.getNode(targetId, tenantId);
            if (node != null && node.properties().containsKey("moral-care")) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");
            props.put("template-ref", "moral-foundations.yaml#" + entry.id());
            if (entry.moralCare() != null) props.put("moral-care", String.valueOf(entry.moralCare()));
            if (entry.moralFairness() != null) props.put("moral-fairness", String.valueOf(entry.moralFairness()));
            if (entry.moralLoyalty() != null) props.put("moral-loyalty", String.valueOf(entry.moralLoyalty()));
            if (entry.moralAuthority() != null) props.put("moral-authority", String.valueOf(entry.moralAuthority()));
            if (entry.moralSanctity() != null) props.put("moral-sanctity", String.valueOf(entry.moralSanctity()));
            if (entry.moralLiberty() != null) props.put("moral-liberty", String.valueOf(entry.moralLiberty()));
            if (entry.evidence() != null) {
                entry.evidence().forEach((k, v) -> props.put("moral-evidence-" + k, v));
            }

            store.updateNode(targetId, NodeUpdate.of().withProperties(props), tenantId);
        }
    }

    private String resolveEntity(String name, String tenantId) {
        if (name == null) return null;
        for (var sg : store.listSubgraphs(tenantId)) {
            MindMapNode node = store.resolveNode(name, sg.id(), tenantId);
            if (node != null) return node.id();
        }
        return null;
    }
}
```

- [ ] **Step 5: Add BiographyTemplateTypes constant and layer**

Add `public static final String MORAL_FOUNDATIONS = "moral-foundations";` and `Map.entry(MORAL_FOUNDATIONS, 7)` to LAYER_MAP.

- [ ] **Step 6: Add BiographyProfile field**

Add `List<MoralFoundationsEntry> moralFoundations` as 17th field. Add backward-compatible 16-arg constructor that passes `null` for new field.

- [ ] **Step 7: Wire BiographyLoader**

Add `case BiographyTemplateTypes.MORAL_FOUNDATIONS ->` to the switch, add `MoralFoundationsFile` record, add list parameter to `loadFile()`, add to `loadAll()`.

- [ ] **Step 8: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=MoralFoundationsHandlerTest`
Expected: PASS

- [ ] **Step 9: Create the extraction script skeleton**

Create `biographies/scripts/extract_subject_profile.py`:

```python
#!/usr/bin/env python3
"""Phase 3: Subject-level profile extraction.

Assess dimensions that require the full corpus for a holistic view:
- Moral Foundations (Haidt 6 dimensions)
- Defense Mechanisms (Vaillant hierarchy)
- Decision-Making Profile (risk + temporal discounting)
- Affinity Profile (domain affinities + reward profile)

Usage: extract_subject_profile.py <enriched.json> -o subject_profile.json
"""

import argparse
import json
import sys
import time

from llm_client import create_client, model_id
from pipeline_state import atomic_write

MORAL_FOUNDATIONS_PROMPT = """You are a moral psychologist analysing a biographical subject through the lens of Haidt's Moral Foundations Theory.

Given the full biographical corpus, score the subject on each of 6 moral foundations. Base scores on biographical EVIDENCE, not assumptions.

Foundations:
1. Care/Harm (moral-care): Value placed on preventing suffering and protecting the vulnerable
2. Fairness/Cheating (moral-fairness): Value placed on justice, reciprocity, and proportionality
3. Loyalty/Betrayal (moral-loyalty): Value placed on group allegiance, patriotism, self-sacrifice
4. Authority/Subversion (moral-authority): Value placed on social hierarchy, deference, tradition
5. Sanctity/Degradation (moral-sanctity): Value placed on purity, sacredness, bodily integrity
6. Liberty/Oppression (moral-liberty): Value placed on individual freedom, resistance to domination

Respond with JSON:
{
  "moral_care": 0.0-1.0,
  "moral_fairness": 0.0-1.0,
  "moral_loyalty": 0.0-1.0,
  "moral_authority": 0.0-1.0,
  "moral_sanctity": 0.0-1.0,
  "moral_liberty": 0.0-1.0,
  "evidence": {"care": "...", "fairness": "...", "loyalty": "...", "authority": "...", "sanctity": "...", "liberty": "..."}
}"""


def extract_moral_foundations(client, corpus_summary):
    """Extract moral foundation scores from full corpus."""
    try:
        response = client.messages.create(
            model=model_id(),
            max_tokens=2048,
            system=MORAL_FOUNDATIONS_PROMPT,
            messages=[{'role': 'user', 'content': corpus_summary}],
        )
        text = response.content[0].text
        start = text.find('{')
        end = text.rfind('}') + 1
        if start >= 0 and end > start:
            return json.loads(text[start:end])
    except Exception as e:
        print(f"  Warning: moral foundations extraction failed: {e}", file=sys.stderr)
    return None


def build_corpus_summary(enriched):
    """Build a text summary of the full corpus for subject-level assessment."""
    lines = []
    for mem in enriched.get('memories', []):
        lines.append(mem.get('text', ''))
    return '\n---\n'.join(lines[:100])  # Cap at 100 memories for context window


def main():
    parser = argparse.ArgumentParser(description='Phase 3: subject-level profile extraction')
    parser.add_argument('enriched', help='Path to enriched corpus JSON')
    parser.add_argument('-o', '--output', required=True, help='Output path')
    args = parser.parse_args()

    client = create_client()

    with open(args.enriched, 'r') as f:
        enriched = json.load(f)

    corpus_summary = build_corpus_summary(enriched)
    result = {}

    print("  Extracting moral foundations...")
    mf = extract_moral_foundations(client, corpus_summary)
    if mf:
        result['moral_foundations'] = mf

    enriched['subject_profile'] = result
    atomic_write(args.output, enriched)
    print(f"  Subject profile written to {args.output}")


if __name__ == '__main__':
    main()
```

- [ ] **Step 10: Commit**

```bash
git add memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsEntry.java
git add memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsHandler.java
git add memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/biography/MoralFoundationsHandlerTest.java
git add memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyTemplateTypes.java
git add memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyProfile.java
git add memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/BiographyLoader.java
git add biographies/scripts/extract_subject_profile.py
git commit -m "feat(seeding): add moral foundations handler and extraction script

§4.25 Moral Foundations (Haidt 6 dimensions) — MoralFoundationsEntry,
MoralFoundationsHandler, extract_subject_profile.py Phase 3 script.

Refs #1289, Refs #594"
```

### Task 11: Add Defense Mechanisms to `extract_subject_profile.py` and handler

§4.26 prescribes identifying defense mechanisms using Vaillant's hierarchy.

**Files:**
- Modify: `biographies/scripts/extract_subject_profile.py` — add defense mechanisms prompt
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/DefenseMechanismsEntry.java`
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/DefenseMechanismsHandler.java`
- Modify: BiographyTemplateTypes, BiographyProfile, BiographyLoader
- Create: `memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/biography/DefenseMechanismsHandlerTest.java`

**Interfaces:**
- Consumes: `extract_subject_profile.py` pattern from Task 10
- Produces: `defense_mechanisms` in corpus; `defense-primary`, `defense-secondary-*`, `defense-maturity`, `defense-evidence` entity properties

- [ ] **Step 1: Write DefenseMechanismsHandlerTest**

Test that handler writes primary defense mechanism, secondary mechanisms, maturity level, and evidence as entity properties. Test idempotency.

- [ ] **Step 2: Create DefenseMechanismsEntry record**

Fields: `id`, `entityRef`, `primary` (String), `secondary` (List<String>), `maturity` (String: pathological/immature/neurotic/mature), `evidence` (Map<String, String>).

- [ ] **Step 3: Create DefenseMechanismsHandler**

Resolves entity, writes `defense-primary`, `defense-secondary-{n}`, `defense-maturity`, and evidence properties via `store.updateNode()`.

- [ ] **Step 4: Wire BiographyTemplateTypes, BiographyProfile, BiographyLoader**

Constant `DEFENSE_MECHANISMS = "defense-mechanisms"`, layer 7, new field `defenseEntries`.

- [ ] **Step 5: Add defense mechanisms prompt to `extract_subject_profile.py`**

LLM prompt using Vaillant's hierarchy categories: pathological (denial, projection), immature (acting out, passive aggression), neurotic (intellectualization, repression), mature (sublimation, humour, altruism).

- [ ] **Step 6: Run tests, commit**

```bash
git commit -m "feat(seeding): add defense mechanisms handler and extraction

§4.26 Defense Mechanisms (Vaillant hierarchy) — primary, secondary,
maturity level, evidence properties.

Refs #1289, Refs #604"
```

### Task 12: Add Decision-Making Profile to `extract_subject_profile.py` and handler

§4.28 prescribes extracting risk attitude and temporal discounting profiles.

**Files:**
- Modify: `biographies/scripts/extract_subject_profile.py` — add decision-making prompt
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/DecisionMakingEntry.java`
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/DecisionMakingHandler.java`
- Modify: BiographyTemplateTypes, BiographyProfile, BiographyLoader
- Create: `memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/biography/DecisionMakingHandlerTest.java`

**Interfaces:**
- Produces: `risk-gains`, `risk-losses`, `loss-aversion`, `temporal-discount-rate` entity properties

- [ ] **Step 1-6: Follow same pattern as Tasks 10-11**

Decision-making entry fields: `riskGains` [0,1], `riskLosses` [0,1], `lossAversion` [0,1], `temporalDiscountRate` [0,1], `domainRates` (Map<String, Double>), `evidence` (Map<String, String>).

- [ ] **Step 7: Commit**

```bash
git commit -m "feat(seeding): add decision-making profile handler and extraction

§4.28 Decision-Making Profile — risk attitude and temporal discounting.

Refs #1289, Refs #598, Refs #602"
```

### Task 13: Add Affinity Profile to `extract_subject_profile.py` and handler

§4.29 prescribes extracting per-domain affinity scores and reward profile dimensions.

**Files:**
- Same pattern as Tasks 10-12
- Create: AffinityProfileEntry, AffinityProfileHandler, test

**Interfaces:**
- Produces: `affinity-{domain}` [0,1] properties + 3 reward profile dimensions

- [ ] **Step 1-6: Follow same pattern**

Affinity entry fields: `affinities` (Map<String, Double> domain→score), `rewardSensitivity` [0,1], `rewardDependence` [0,1], `rewardPersistence` [0,1], `evidence` (Map<String, String>).

- [ ] **Step 7: Commit**

```bash
git commit -m "feat(seeding): add affinity profile handler and extraction

§4.29 Affinity Profile — per-domain affinity scores and reward dimensions.

Refs #1289, Refs #543"
```

---

## Batch 5: Verification of Existing Scripts

Verify that existing extraction scripts produce the output format prescribed by the methodology.

### Task 14: Verify §4.17/§4.18 Personality Profile against methodology

Check `extract_personality.py` output format matches what §4.17 and §4.18 prescribe.

**Files:**
- Read: `biographies/scripts/extract_personality.py`
- Read: methodology §4.17, §4.18
- Modify: `biographies/scripts/extract_personality.py` (if gaps found)

- [ ] **Step 1: Compare extract_personality.py output keys against §4.17 checklist**

§4.17 prescribes 13 frameworks. Verify the script requests all of them.

- [ ] **Step 2: Compare situational personality output against §4.18**

§4.18 prescribes 5 modes with PID-5 delta [-50,+50]. Verify the script's mode format matches.

- [ ] **Step 3: Document gaps and fix if any**

- [ ] **Step 4: Commit if changes made**

### Task 15: Verify §4.7 Goal Taxonomy (G7-G11) against methodology

Check that the goal extraction/enrichment pipeline produces all G7-G11 fields.

**Files:**
- Read: `biographies/scripts/enrich_entity.py` goals section
- Read: `memory-seeding/.../GoalHandler.java`, `GoalEntry.java`
- Read: methodology §4.7

- [ ] **Step 1: Compare GoalEntry fields against §4.7 G7-G11 requirements**

G7: contentDomain, G8: contentSubdomain, G9: motivationOrigin, G10: clarity, G11: evidenceBasis. Verify GoalEntry has all these fields and GoalHandler writes them.

- [ ] **Step 2: Verify enrich_entity.py goal prompt requests these fields**

- [ ] **Step 3: Document gaps and fix if any**

- [ ] **Step 4: Commit if changes made**

### Task 16: Verify §4.19 Cognitive Schemas against methodology

Check CognitiveSchemaHandler against §4.19.

**Files:**
- Read: `memory-seeding/.../CognitiveSchemaHandler.java`, `CognitiveSchemaEntry.java`
- Read: methodology §4.19

- [ ] **Step 1: Verify BiographyLoader handles COGNITIVE_SCHEMA type**

The loader's `loadAll()` method currently doesn't wire cognitive schemas into the loadFile call or the profile construction. Fix if missing.

- [ ] **Step 2: Verify CognitiveSchemaHandler produces the prescribed output**

- [ ] **Step 3: Fix and commit if gaps found**

---

## References

- `biographies/docs/cognitive-extraction-methodology.md` — prescriptive methodology (§4.22–§4.35)
- `biographies/scripts/enrich_cognitive.py` — Phase 2a passage-level extraction template
- `biographies/scripts/enrich_entity.py` — Phase 2b entity-level extraction template
- `biographies/scripts/extract_personality.py` — Phase 3 extraction template
- `biographies/scripts/assemble_corpus.py` — corpus assembly and coverage
- `memory-seeding/src/main/java/.../biography/BiographyHandler.java` — handler SPI
- `memory-seeding/src/main/java/.../biography/BiographyTemplateTypes.java` — type registry
- `memory-seeding/src/main/java/.../biography/BiographyProfile.java` — profile record
- `memory-seeding/src/main/java/.../biography/BiographyLoader.java` — YAML loader
- `memory-seeding/src/main/java/.../biography/BeliefHandler.java` — handler pattern template
- `memory-seeding/src/test/java/.../biography/GoalHandlerTest.java` — test pattern template
- GitHub #1289 — epic issue
- GitHub #594, #604, #591, #598, #602, #543, #490, #790, #600, #538, #416 — dimension-specific issues
