# Biography Source Authoring

**Pipeline stage: Authoring** — LLM writes biography prose guided by the entity inventory.

Prescriptive guidance for authoring biography source documents for the cognitive extraction pipeline. This document defines the three-agent authoring quality pipeline: Author, Adversary, and Judge.

**Companion document:** `cognitive-extraction-methodology.md` — defines the Extraction stage that consumes these biographies.

**Pipeline context:** This document covers the **Authoring** stage of the five-stage pipeline (Inventory → **Authoring** → Extraction → Gestation → Assembly). The Authoring stage produces the biography source text that the Extraction stage processes into structured data. For the Inventory stage, see the entity catalog step in `quickstart.md`. For the full pipeline, see `quickstart.md`.

---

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

### 0.2a Dimension Exemplars — RICH vs THIN Source Material

For each §0.2 dimension, what thick authoring looks like versus what produces impoverished extraction. Measured evidence from the richness scorer across 5 existing corpora confirms which dimensions are hardest to author well: **theory of mind** (2/5 THIN), **defense mechanisms** (1/5 THIN, 2/5 ADEQUATE), **habituation** (2/5 ADEQUATE), and **relationships** (2/5 ADEQUATE).

| Dimension | RICH source material | THIN source material |
|-----------|---------------------|---------------------|
| **Affect** | "She felt the familiar tightening in her chest — not rage, exactly, but a cold certainty that something fundamental had broken between them." | "She was upset about the situation." |
| **OCC emotions** | "The telegram brought a rush of pride so intense it startled her — she had never expected to feel vindicated by an institution she despised." | "She felt happy about the news." |
| **SEC appraisal** | "He assessed the situation methodically: this was a threat to everything he had built, but one he could contain if he acted within the week." | "He thought about what to do." |
| **Action tendencies** | "Every instinct told her to walk out, but she forced herself to sit, hands folded, waiting for him to finish — the stillness itself a form of defiance." | "She decided to stay." |
| **Drive impact** | "The discovery sparked a hunger she hadn't felt since her student days — the thrill of a question no one had thought to ask." | "She found the work interesting." |
| **CAPS inputs** | "His father's criticism landed in a place that had grown calloused over twenty years, but the callous cracked — this time the old man was right." | "His father criticized him." |
| **Goal system** | "She realized the gallery show was no longer the point — it had become a proxy for proving to her mother that art was not frivolity." | "She wanted to have a gallery show." |
| **Relationships** | "He trusted her judgment on scientific matters implicitly but had learned never to ask her opinion on his children — she saw weakness where he saw tenderness." | "They had a good working relationship." |
| **Cognitive distortions** | "He took the committee's silence as proof that they agreed with his critics — a conclusion that required ignoring three letters of support already on record." | "He worried about the committee." |
| **Moral reasoning** | "He knew the servants would suffer if he left — but staying meant lending his name to a regime he found repugnant. He chose reputation over responsibility and told himself it was the other way around." | "He decided to leave because it was the right thing." |
| **Defense mechanisms** | "She funneled the humiliation of the public scandal into a six-month painting frenzy that produced her most technically accomplished work — creation as the antidote to destruction." | "She coped well with the scandal." |
| **Theory of mind** | "She could see him rehearsing his excuse in the hallway — the way he straightened his cuffs meant he was about to lie. She had been right about this three times before, and twice she had been wrong." | "She didn't know what he was thinking." |
| **Cultural context** | "In 1930s Mexico, a woman who painted and drank with the muralists was either an artist's wife or a scandal — Frida chose to be both and dared anyone to say which." | "She lived in Mexico." |
| **Sub-thoughts** | "Three things hit her simultaneously: relief that it was over, guilt that relief was her first reaction, and a cold recognition that she had been rehearsing this moment for months." | "She had mixed feelings." |
| **Habituation** | "The first time Diego disappeared for a week she couldn't eat. By the third time she still couldn't eat, but she could paint. By the seventh she ate, painted, and took a lover." | "He kept leaving and she got used to it." |

#### Writing Guidance for Weak Dimensions

**Theory of mind** (THIN in 2/5 corpora). Authors under-write this dimension because it requires showing *what the subject believed someone else was thinking* — not just what the other person did. Three patterns to include:

1. **Accurate reading:** The subject correctly anticipates someone's reaction. "He knew Darwin would refuse the honor — the old man's distaste for ceremony was genuine, not performance."
2. **Misreading:** The subject misjudges someone's motives. "She assumed his withdrawal meant disapproval. Years later she learned he had been protecting her from news of his diagnosis."
3. **Metacognition about reading:** The subject reflects on their own ability to understand others. "He prided himself on reading a room, though Josephine had pointed out — correctly — that he confused agreement with loyalty."

Include at least one of each across the biography. The pipeline extracts `theory_of_mind` entries with accuracy tagging (accurate/inaccurate/unknown), so passages need enough context for the extraction agent to judge.

**Defense mechanisms** (THIN in 1/5, ADEQUATE in 2/5). The problem is not absence — everyone has defenses — but authorial sympathy. Authors describe coping *as a virtue* rather than *as a pattern*. Write the behavior, not the clinical label:

- **Sublimation:** "He poured the fury of the rejection into redesigning the entire fortification system in a single night" — not "he sublimated his anger."
- **Intellectualization:** "She responded to the diagnosis by reading every published paper on the condition, assembling a bibliography before she allowed herself to cry" — not "she intellectualized."
- **Denial:** "He insisted the tremor was fatigue long after his physicians had stopped pretending to agree" — not "he was in denial."
- **Projection:** "She accused her sister of jealousy — the same jealousy she had described in her own diary three weeks earlier" — not "she projected."

Show the defense recurring across situations to establish a pattern. A single instance is anecdotal; three instances in different contexts make a personality trait.

**Habituation** (ADEQUATE in 2/5). This requires the **same stimulus type recurring across multiple passages** with the subject's response changing. Authors write each episode as self-contained, losing the longitudinal signal. Techniques:

1. **Explicit callbacks:** "When the reviews were hostile again — the fourth time now — she noticed she reached for her sketchbook before she reached for the bottle. Progress, perhaps."
2. **Diminishing response:** "The first border crossing had terrified him. By the tenth, it was merely tedious. By the fiftieth, he barely noticed the guards."
3. **Sensitization (the opposite):** "Each subsequent surgery was harder, not easier — his body had learned to anticipate the pain before it arrived."

The pipeline looks for `habituation.echoes` and `habituation.repetition_count`. Without recurring stimuli across passages, these fields are empty.

**Cognitive distortions** (measured RICH across corpora, but identified by adversarial review as "too sympathetic"). Every person has systematic thinking biases. The challenge is authorial honesty:

- **Don't excuse:** "His catastrophizing about the expedition was, in retrospect, well-founded" avoids the point. Write: "He catastrophized about every expedition — this time the disaster he predicted actually happened, which reinforced his belief that his anxiety was prophetic rather than habitual."
- **Don't omit:** A biography that describes only moments of clear thinking omits half the subject's cognitive life. Include the bad reasoning alongside the good.
- **Name the pattern, not the label:** "She generalized from one hostile reviewer to 'the entire establishment is against me'" is extractable. "She showed all-or-nothing thinking" is not — it tells instead of shows.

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

### 0.7 Authoring Quality Pipeline

Biography authoring is a **three-agent pipeline**, not a single-author task. The extraction pipeline cannot extract what the source doesn't contain — gaps in the biography become permanent holes in the cognitive model. A single author, no matter how capable, has blind spots. The pipeline catches them.

#### Agents

| Agent | Role | Input | Output |
|-------|------|-------|--------|
| **Author** | Writes the biography | Subject identity, §0 guidance, source material | `biography.md` + `omissions.yaml` |
| **Adversary** | Finds gaps the Author missed | Phase A: `biography.md` only. Phase B: adds `omissions.yaml` | `gaps.yaml` |
| **Judge** | Decides what gets incorporated | `omissions.yaml` + `gaps.yaml` + corpus coverage matrix | `inclusions.yaml` (scored decisions) |

After the Judge decides, the Author incorporates the approved additions. The Author may appeal any INCLUDE verdict with evidence. The cycle repeats once (two full passes: Author → Adversary → Judge → incorporate → Adversary → Judge → done).

#### Step 1: Author writes + records omissions

The Author produces the biography AND a companion `omissions.yaml` listing what was deliberately excluded and why. This is not optional — the act of authoring involves hundreds of scope decisions, and those decisions are lost the moment the agent finishes unless captured.

The manifest captures **intentional** scope decisions. It cannot capture what the Author didn't know they missed — that is the Adversary's job.

```yaml
# omissions.yaml
omissions:
  - topic: "Relationship with sister Cristina after Diego's affair (1936-1954)"
    reason: "Sources document external events but not internal states for this period"
    dimensions_affected: [relationships, habituation, theory_of_mind]
    source_available: partial
    author_recommendation: include_if_inferrable
```

#### Step 2: Adversary identifies gaps (two-phase)

A fresh agent with no knowledge of the Author's reasoning. The Adversary works in two phases to preserve independence:

**Phase A — Blind scan:** Read only `biography.md`. Identify everything that's missing without being primed by the Author's decisions. This catches genuine blind spots.

**Phase B — Manifest challenge:** Now read `omissions.yaml`. Challenge the Author's justifications: "you said insufficient source material, but §8 contains enough to infer the trajectory." Also flag any blind-spot findings from Phase A that the Author didn't even list in their manifest.

The Adversary assesses five categories:

| Category | What to look for |
|----------|-----------------|
| **Missing life periods** | Years, decades, or phases unaccounted for. For fictional characters: canonical scenes or arcs absent. |
| **Missing relationships** | Important people not covered or mentioned only in passing. Name specific people. |
| **Thin cognitive dimensions** | Which of the 15 §0.2 dimensions lack material for RICH extraction? |
| **Missing psychological patterns** | Recurring coping mechanisms, cognitive errors, relationship patterns not articulated. Especially: habituation trajectories, Theory of Mind failures, cognitive distortions the subject doesn't recognise. |
| **Missing contradictions** | Tensions between stated values and behavior, between competing drives, between self-perception and others' perception. |

Each finding goes into `gaps.yaml`:

```yaml
# gaps.yaml
gaps:
  - topic: "Cristina relationship post-reconciliation (1936-1954)"
    category: missing_relationship
    found_in: blind_scan  # or manifest_challenge
    description: "The most psychologically complex sibling dynamic in the corpus. 18 years of daily contact after betrayal — how did trust rebuild, or not?"
    dimensions_affected: [relationships, habituation, theory_of_mind, defense_mechanisms]
    source_available: inferrable
    adversary_recommendation: include
    challenges_omission: "Author claimed insufficient source material, but §8 contains enough to infer the trajectory"
```

#### Step 3: Judge scores and decides

The Judge reviews `omissions.yaml`, `gaps.yaml`, and the **corpus coverage matrix** (which §0.2 dimensions are thin across all biographies in the corpus). The Judge does not write prose — it produces structured scores so decisions are traceable and debatable.

**Inclusion dimensions** (all normalized to 0.0–1.0):

| Dimension | Question | Score |
|-----------|----------|-------|
| **Extraction value** | What fraction of §0.2 cognitive dimensions does this content serve? | count / 15 |
| **Uniqueness** | Does any existing passage already cover this? | 0.0 (fully covered) – 1.0 (entirely absent) |
| **Pattern contribution** | Does this reveal or complete a recurring psychological pattern? | 0.0 (isolated episode) – 1.0 (completes a cross-biography pattern) |
| **Contradiction depth** | Does this surface or deepen an internal tension? | 0.0 (no tension) – 1.0 (central unresolved contradiction) |
| **Source reliability** | How well-evidenced is this content? | 0.0 (speculative) – 1.0 (documented/canonical) |
| **Relationship richness** | Does this involve specific named people in specific interactions? | 0.0 (no people) – 1.0 (deep interpersonal scene) |
| **Temporal coverage** | Does this fill a gap in the chronological spine? | 0.0 (period already covered) – 1.0 (entire life phase missing) |
| **Emotional diversity** | Does this introduce an OCC emotion type not yet represented? | 0.0 (all emotions already covered) – 1.0 (introduces a novel emotion) |
| **Network density** | Does this create edges between non-subject nodes? | 0.0 (star topology — only subject↔entity) – 1.0 (rich inter-entity edges) |

**Composite:** unweighted mean of all 9 dimensions. All dimensions are 0.0–1.0, so the composite is directly comparable.

**Decision output** (`inclusions.yaml`):

```yaml
# inclusions.yaml
decisions:
  - topic: "Cristina relationship post-reconciliation"
    source: gaps.yaml
    scores:
      extraction_value: 0.27   # 4/15 dimensions
      uniqueness: 0.9
      pattern_contribution: 0.8
      contradiction_depth: 0.7
      source_reliability: 0.5
      relationship_richness: 0.9
      temporal_coverage: 0.8
      emotional_diversity: 0.3  # shame, resentment partially covered elsewhere
      network_density: 0.6      # Cristina↔Diego edge, not just Frida↔Cristina
    composite: 0.64
    corpus_boost: 0.15         # defense_mechanisms + theory_of_mind + relationships
    adjusted_composite: 0.79
    verdict: INCLUDE
    reason: "Above threshold — fills an 18-year gap, completes the betrayal arc, corpus boost from 3 weak dimensions"

  - topic: "Gift-giving as attachment behavior"
    source: gaps.yaml
    scores:
      extraction_value: 0.13   # 2/15
      uniqueness: 0.6
      pattern_contribution: 0.4
      contradiction_depth: 0.1
      source_reliability: 0.7
      relationship_richness: 0.3
      temporal_coverage: 0.1
      emotional_diversity: 0.0
      network_density: 0.1
    composite: 0.27
    corpus_boost: 0.0
    adjusted_composite: 0.27
    verdict: OMIT
    reason: "Below threshold — the pattern is real but doesn't serve enough dimensions"
```

**Composite score thresholds:**

| Composite | Verdict |
|-----------|---------|
| ≥ 0.55 | **INCLUDE** — Author must add content or appeal with evidence |
| 0.35–0.55 | **AUTHOR'S DISCRETION** — Include if it fits naturally; don't force it |
| < 0.35 | **OMIT** — Not worth the word investment |

These thresholds were validated on the Frida Kahlo biography (#1302): 22 findings produced 8 INCLUDE (36%), 13 DISCRETION (59%), 1 OMIT (5%). The selectivity is appropriate — the pipeline catches important gaps without accepting everything.

**Corpus coverage boost:** When a gap serves a dimension that is THIN or ADEQUATE across the corpus (per the coverage matrix), the Judge adds +0.05 to the composite per weak dimension served, up to +0.15 max. This ensures the corpus doesn't share the same blind spots. During validation, the boost elevated 3 items from DISCRETION to INCLUDE — all serving genuinely weak dimensions (defense mechanisms, theory of mind, relationships).

#### Step 4: Author appeals (optional)

The Author may appeal any INCLUDE verdict by providing evidence the Judge didn't have:
- Source material that doesn't exist ("no primary sources document Atticus's childhood")
- Factual errors in the Adversary's finding
- An existing passage that already covers the topic (with specific passage reference)

Appeals go back to the Judge for re-scoring. The appeal mechanism prevents the pipeline from forcing content that can't be credibly written.

#### Step 5: Author incorporates + second pass

The Author incorporates all INCLUDE items (minus successful appeals) and any AUTHOR'S DISCRETION items they choose. Then one more full cycle runs:

1. Second Adversary pass (same two-phase: blind scan → manifest challenge, using the updated biography)
2. Second Judge pass (scores any new findings)
3. Quality gate: if no second-pass finding scores ≥ 0.55 composite, the biography is ready for extraction

#### Corpus-level awareness

The Judge receives a **corpus coverage matrix** showing which §0.2 dimensions are thin across all biographies in the corpus. If habituation is weak in 4 of 5 biographies, the Judge should boost habituation-related content in the remaining one. This prevents the entire corpus from sharing the same blind spots.

The coverage matrix is computed by the dimensional richness scorer (`dimensional_richness.py`) from existing engrams. Current matrix (from `richness-matrix.json`):

```
            Affect  OCC  SEC  Action  Drive  CAPS  Goals  Rel  Distort  Moral  Defense  ToM  Cultural  Sub-thought  Habit
Atticus     RICH    RICH RICH RICH    RICH   RICH  RICH   RICH RICH     RICH   RICH     RICH RICH      RICH         ADQ
Darwin      RICH    RICH RICH RICH    RICH   RICH  RICH   ADQ  RICH     RICH   ADQ      THIN RICH      RICH         RICH
Frida       RICH    RICH RICH RICH    RICH   RICH  RICH   RICH RICH     RICH   THIN     RICH RICH      RICH         RICH
Marcus      RICH    RICH RICH RICH    RICH   RICH  RICH   RICH RICH     RICH   ADQ      RICH RICH      RICH         RICH
Napoleon    RICH    RICH RICH RICH    RICH   RICH  RICH   ADQ  RICH     RICH   RICH     THIN RICH      RICH         ADQ
```

Weak dimensions: **Theory of mind** (2/5 THIN), **Defense mechanisms** (1/5 THIN, 2/5 ADEQUATE), **Habituation** (2/5 ADEQUATE), **Relationships** (2/5 ADEQUATE). The Judge should boost these dimensions when scoring findings.

#### Why three agents, not one?

A single author asked to "also identify what you left out" produces shallow omissions — they rationalise their own choices. A single adversary without the author's omissions manifest searches blind and duplicates known decisions. The Judge with structured scoring prevents both the author's self-justification and the adversary's severity from driving decisions — the dimensions make the reasoning visible and debatable. The two-phase adversarial review (blind scan then manifest challenge) preserves the Adversary's independence while still leveraging the Author's self-knowledge.
