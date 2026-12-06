# Biography Source Authoring

Prescriptive guidance for authoring biography source documents for the cognitive extraction pipeline. This document defines the three-agent authoring quality pipeline: Author, Adversary, and Judge.

**Companion document:**  — defines the extraction process that consumes these biographies.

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
| **Adversary** | Finds gaps the Author missed | `biography.md` + `omissions.yaml` | `gaps.yaml` |
| **Judge** | Decides what gets incorporated | `omissions.yaml` + `gaps.yaml` | `inclusions.yaml` (scored decisions) |

After the Judge decides, the Author incorporates the approved additions and the cycle repeats once (two passes total).

#### Step 1: Author writes + records omissions

The Author produces the biography AND a companion `omissions.yaml` listing what was deliberately excluded and why. This is not optional — the act of authoring involves hundreds of scope decisions, and those decisions are lost the moment the agent finishes unless captured.

```yaml
# omissions.yaml
omissions:
  - topic: "Relationship with sister Cristina after Diego's affair (1936-1954)"
    reason: "Sources document external events but not internal states for this period"
    dimensions_affected: [relationships, habituation, theory_of_mind]
    source_available: partial
```

#### Step 2: Adversary identifies gaps

A fresh agent — no knowledge of the Author's reasoning — reads only `biography.md` and identifies what's missing. It also reads `omissions.yaml` to challenge the Author's justifications. The Adversary must be hostile: assume the Author was lazy or uninformed.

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
    description: "The most psychologically complex sibling dynamic in the corpus. 18 years of daily contact after betrayal — how did trust rebuild, or not?"
    dimensions_affected: [relationships, habituation, theory_of_mind, defense_mechanisms]
    source_available: inferrable
    adversary_recommendation: include
    challenges_omission: "Author claimed insufficient source material, but §8 contains enough to infer the trajectory"

  - topic: "Theory of Mind failures — when Frida misread people"
    category: thin_dimension
    description: "Every person she assesses is assessed correctly. Real ToM extraction needs failures."
    dimensions_affected: [theory_of_mind]
    source_available: yes
    adversary_recommendation: include
```

#### Step 3: Judge scores and decides

The Judge reviews both `omissions.yaml` and `gaps.yaml` and scores each candidate against **inclusion dimensions**. The Judge does not write prose — it produces structured scores so decisions are traceable and debatable.

**Inclusion dimensions:**

| Dimension | Question | Score range |
|-----------|----------|-------------|
| **Extraction value** | How many §0.2 cognitive dimensions does this content serve? | 0–15 (count of dimensions affected) |
| **Uniqueness** | Does any existing passage already cover this? | 0.0 (fully covered) – 1.0 (entirely absent) |
| **Pattern contribution** | Does this reveal or complete a recurring psychological pattern? | 0.0 (isolated episode) – 1.0 (completes a cross-biography pattern) |
| **Contradiction depth** | Does this surface or deepen an internal tension? | 0.0 (no tension) – 1.0 (central unresolved contradiction) |
| **Source reliability** | How well-evidenced is this content? | 0.0 (speculative) – 1.0 (documented/canonical) |
| **Relationship richness** | Does this involve specific named people in specific interactions? | 0.0 (no people) – 1.0 (deep interpersonal scene) |
| **Temporal coverage** | Does this fill a gap in the chronological spine? | 0.0 (period already covered) – 1.0 (entire life phase missing) |

**Decision output** (`inclusions.yaml`):

```yaml
# inclusions.yaml
decisions:
  - topic: "Cristina relationship post-reconciliation"
    source: gaps.yaml  # or omissions.yaml
    scores:
      extraction_value: 4      # relationships, habituation, ToM, defense mechanisms
      uniqueness: 0.9           # no existing passage covers this period
      pattern_contribution: 0.8 # completes the betrayal-recovery arc
      contradiction_depth: 0.7  # tension between dependency and resentment
      source_reliability: 0.5   # inferrable but not directly documented
      relationship_richness: 0.9
      temporal_coverage: 0.8    # 1936-1954 is a gap
    composite: 0.80             # weighted mean
    verdict: INCLUDE
    reason: "High extraction value across 4 dimensions, fills an 18-year gap, completes the betrayal arc"

  - topic: "Gift-giving as attachment behavior"
    source: gaps.yaml
    scores:
      extraction_value: 2
      uniqueness: 0.6
      pattern_contribution: 0.4
      contradiction_depth: 0.1
      source_reliability: 0.7
      relationship_richness: 0.3
      temporal_coverage: 0.1
    composite: 0.37
    verdict: OMIT
    reason: "Low composite — the pattern is real but adding a passage for it doesn't serve enough dimensions"
```

**Composite score thresholds:**

| Composite | Verdict |
|-----------|---------|
| ≥ 0.6 | **INCLUDE** — Author must add content for this topic |
| 0.4–0.6 | **AUTHOR'S DISCRETION** — Include if it fits naturally; don't force it |
| < 0.4 | **OMIT** — Not worth the word investment |

#### Step 4: Author incorporates + second pass

The Author incorporates all INCLUDE items and any AUTHOR'S DISCRETION items they choose. Then one more Adversary pass runs as the quality gate. If the second pass finds only items below 0.6 composite, the biography is ready for extraction.

#### Why three agents, not one?

A single author asked to "also identify what you left out" produces shallow omissions — they rationalise their own choices. A single adversary without the author's omissions manifest searches blind and duplicates known decisions. The Judge with structured scoring prevents both the author's self-justification and the adversary's severity from driving decisions — the dimensions make the reasoning visible and debatable.
