# Methodology Audit and Update — Design Spec

**Issue:** casehubio/neocortex#1282
**Date:** 2026-12-04
**Branch:** issue-1282-audit-methodology-doc
**Target document:** `biographies/docs/cognitive-extraction-methodology.md`

---

## Problem

The extraction methodology (1738 lines) is the single source of truth for what the extraction pipeline produces. The re-run (#1158/#529) extracts exactly what the methodology prescribes — no more. Several capabilities have landed or are planned since the last update:

- **12 dimensions** are implemented in code (handlers, scripts, engine consumers) but not prescribed in the methodology
- **11 dimensions** are planned capabilities where data should be captured now to avoid re-extraction
- **3 existing sections** need updates (OCC emotions, SEC appraisal, goal taxonomy)
- **6 dead schema fields** exist in entry records but handlers never read them

If the methodology is stale, the final re-run produces incomplete data and must be repeated when gaps are discovered.

## Scope

**In scope:**
- Add 23 new enrichment dimensions to §4 (§4.17–§4.35)
- Update 5 existing §4 sections (§4.0b, §4.0c, §4.2, §4.3, §4.7)
- Update §5 (pipeline architecture), §6 (quality gates), §7 (worked example), Appendix A (prompt templates)
- Identify dead schema wiring issues to file separately

**Out of scope:**
- Writing extraction scripts for new dimensions (implementation work)
- Wiring dead schema fields in handlers (separate issues)
- Modifying the existing extraction scripts
- Corpus assembly changes

---

## Changes to Existing Sections

### §4.0b Type-Discriminated Checklist Update

Replace the existing table with this expanded version. The header changes from "Applicable items (§ reference)" to include new sections.

**New entity/memory types to add rows for:**
- **Cultural Context node** — Confidence (4.9), Norms (4.22)
- **Belief node** — Confidence (4.9), Belief system (4.24)
- **Cognitive Schema node** — Confidence (4.9), Schema classification (4.19)

**New columns on existing rows (applicable item references):**

| Entity/Memory type | Existing items | Added items |
|---|---|---|
| **Person node** | All 16 | Personality profile (4.17), Situational personality (4.18), Cognitive schemas (4.19), Entity identity (4.20), Behavioural attractors (4.21), Moral foundations (4.25), Defense mechanisms (4.26), Decision-making profile (4.28), Affinity profile (4.29), CAPS training labels (4.35) |
| **Experience memory** | (unchanged) | Belief entrenchment (4.30), Expectation-violation (4.32), CAPS training labels (4.35) |
| **Relationship memory** | (unchanged) | Relationship BDI (4.23), ToM (4.27), Per-relationship state (4.31) |
| **Goal node** | (unchanged) | Goal taxonomy (update to 4.7), Motivation taxonomy (4.33) |

### §4.0c Two-Pass Enrichment Update

Add Phase 3 after the existing Phase 2b description:

> **Phase 3 — Personality and identity extraction (LLM, one-time per primary subject):** After all Phase 2b entity enrichments complete, run a final extraction pass for the primary biographical subject. This is a holistic assessment requiring the full corpus context — all memories, all edges, the entire graph.
>
> Applicable items: Personality profile (4.17) — 13 frameworks + archetypes. Situational personality (4.18) — per-mode AMPD facet deltas. Moral foundations (4.25). Defense mechanisms (4.26). Decision-making profile (4.28). Affinity profile (4.29).
>
> Phase 3 runs ONCE for the primary subject. Supporting and peripheral entities do not receive Phase 3 treatment.

Update the existing Phase 2b applicable items list to include: Cognitive schemas (4.19), Entity identity (4.20), Behavioural attractors (4.21), Relationship BDI (4.23), Belief extraction (4.24), Theory of Mind (4.27).

### §4.2 OCC Emotion Assessment Update

**Change 1:** Update "22 OCC types" references to "23 OCC types" throughout.

**Change 2:** Add INTEREST to the emotion table between DISTRESS and HAPPY_FOR:

| Branch | Emotion | Ask this question |
|--------|---------|------------------|
| Epistemic | `INTEREST` | Does the subject find this intellectually engaging, curious, or absorbing? (Silvia 2006) |

**Change 3:** Add a normalisation alias table after the 23-type table:

> **Emotion normalisation:** Extraction prompts may produce non-canonical emotion names. The following aliases map to canonical OCC types. Subagents should use canonical names; the pipeline normalises aliases on import.
>
> | Alias | Canonical type |
> |-------|---------------|
> | despair, sadness, grief, melancholy, loss, helplessness, longing, homesickness | DISTRESS |
> | frustration, indignation | ANGER |
> | anxiety, abandonment-anxiety | FEAR |
> | betrayal, contempt | REPROACH |
> | regret, guilt | REMORSE |
> | curiosity, fascination, intrigue | INTEREST |
> | sympathy, sorry-for | PITY |
> | resolve | GRATIFICATION |
> | jealousy | RESENTMENT |
> | awe, inspiration | ADMIRATION |
> | passion | LOVE |
> | yearning, courage, determination | HOPE |
> | defiance, creative-defiance | PRIDE |

**Change 4:** Update the prompt template in Appendix A §A.3 to list 23 emotion types (add INTEREST after DISTRESS in the OCC list).

### §4.3 SEC Appraisal Update

Add two optional dimensions after S8:

| # | Checklist Item | Dimension | Range | Question |
|---|---------------|-----------|-------|----------|
| S9 | **Self-agency** (optional) | `self-agency` | [0, 1] | Did the subject's own action cause or contribute to this outcome? |
| S10 | **Other-agency** (optional) | `other-agency` | [0, 1] | Did another person's action cause or contribute to this outcome? |

> **When to assess agency:** Evaluate self-agency and other-agency ONLY for experiences involving attribution emotions. If the passage describes an action with a clear agent (self or other), these dimensions disambiguate pride vs. gratitude (self-agency high → pride; other-agency high → gratitude/admiration) and anger vs. shame (other-agency high → anger/reproach; self-agency high → shame/remorse). Skip for experiences without clear causal agents.
>
> Store as `sec-self-agency` and `sec-other-agency` attributes. Null when not assessed.

### §4.7 Goal System Assessment Update

Add items G7–G11 after the existing G6:

| # | Checklist Item | Output |
|---|---------------|--------|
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

---

## New Checklist Items

### §4.17 Personality Profile Assessment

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

### §4.18 Situational Personality Assessment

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

### §4.19 Cognitive Schema Extraction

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

### §4.20 Entity Identity Extraction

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

### §4.21 Behavioural Attractor Extraction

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

### §4.22 Cultural Context Extraction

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

### §4.23 Relationship BDI Assessment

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

### §4.24 Belief Extraction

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

### §4.25 Moral Foundations Assessment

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

### §4.26 Defense Mechanism Assessment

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

### §4.27 Theory of Mind Assessment

**Applies to:** Relationship entries involving central-tier entities. Phase 2b (entity-level context required).

Assess the subject's mental model of what another person believes, desires, and knows — the subject's theory of mind about their relationship partners.

| # | Checklist Item | Output |
|---|---------------|--------|
| TM1 | **Attributed beliefs:** What does the subject think the other person believes? | `tom-beliefs` attribute |
| TM2 | **Attributed desires:** What does the subject think the other person wants? | `tom-desires` attribute |
| TM3 | **Attributed knowledge:** What does the subject think the other person knows or doesn't know? | `tom-knowledge` attribute |
| TM4 | **Accuracy assessment:** Based on biographical evidence, is the subject's mental model accurate? | `tom-accuracy` attribute (accurate/partially-accurate/inaccurate/unknown) |

**When to assess:** Only when the biography provides evidence of the subject's beliefs about another person's internal state. Direct quotes ("I knew he wanted to control me") are STATED confidence. Biographer interpretations are INFERRED. Avoid speculating about the subject's mental models without textual evidence.

### §4.28 Decision-Making Profile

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

### §4.29 Affinity Profile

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

### §4.30 Belief Entrenchment Assessment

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

### §4.31 Per-Relationship Cognitive State

**Applies to:** Relationship memories. Extends §4.8 Relationship Assessment with additional cognitive dimensions.

| # | Checklist Item | Output |
|---|---------------|--------|
| PRS1 | **Relationship PAD:** Affective state of the relationship itself (not the interaction event) | `rel-pleasure`, `rel-arousal`, `rel-dominance` |
| PRS2 | **Trust level:** Current trust in this relationship | `rel-trust` [0, 1] |
| PRS3 | **Relationship SEC:** Appraisal of the relationship as a whole | `rel-sec-relevance`, `rel-sec-conduciveness`, `rel-sec-controllability` |
| PRS4 | **Relationship gut feeling:** Instinctive reaction to this person | `rel-gut-valence` (APPROACH/AVOID/CAUTIOUS), `rel-gut-intensity` [0, 1] |
| PRS5 | **Goal relevance:** How relevant is this relationship to the subject's active goals? | `rel-goal-relevance` [0, 1] |

**When to assess:** Assess PRS1-PRS5 at each relationship-significant interaction. These values represent the CUMULATIVE state of the relationship, not the momentary interaction (which is captured by the standard PAD/OCC/SEC in §4.1–4.3).

### §4.32 Expectation-Violation Episodes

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

### §4.33 Motivation Taxonomy Tagging

**Applies to:** Goal nodes. Extends §4.7 with Talevich Y-level (9 domains) and W-level (25 types) classification.

| # | Checklist Item | Output |
|---|---------------|--------|
| MT1 | **Y-level domain:** Which of the 9 Talevich domains? | Use `content-domain` from §4.7 G7 |
| MT2 | **W-level type:** Which of the 25 Talevich types? | Use `content-subdomain` from §4.7 G8 |
| MT3 | **Cross-tier links:** Does this goal contribute to or decompose from goals at other tiers? | `contributes-to` and `decomposes-into` edges |

**Note:** This extends §4.7 G7-G8 with explicit cross-tier linking. The domain/subdomain values are the same as §4.7. The addition is item MT3 — requiring that goals are linked across the thematic/strategic/tactical hierarchy.

### §4.34 (Reserved)

Reserved for future social-inference-related extraction if #591 Theory of Mind requires additional per-passage fields beyond §4.27.

### §4.35 CAPS Training Label Annotation

**Applies to:** All experience memories. Phase 2a.

For each experience memory, annotate which CAPS situation categories the experience exemplifies. This produces labelled training data for the ONNX SituationClassifier (#416).

| # | Checklist Item | Output |
|---|---------------|--------|
| CL1 | **Situation categories:** Which CAPS input node categories does this experience represent? | `caps-category-{n}` attributes |
| CL2 | **Category confidence:** How clearly does this experience exemplify the category? | `caps-category-confidence-{n}` [0, 1] |

**Category reference:** Use the CAPS input node categories from §4.6 (relationship, threat, achievement, social, resource, autonomy, consequence, social_context). Each experience may map to multiple categories.

**Distinction from §4.6 CAPS Input Activation:** §4.6 identifies which specific CAPS INPUT NODES are activated with activation levels. §4.35 identifies which SITUATION CATEGORIES the experience belongs to — a higher-level classification for training the ONNX model that will eventually replace rule-based classification.

---

## Updates to Supporting Sections

### §5 Pipeline Architecture Update

Add Phase 3 to the architecture diagram after Phase 2b:

```
├── Phase 3: Personality and identity extraction (LLM, primary subject only)
│   ├── extract_personality.py: 13 frameworks, archetypes, disposition, situational
│   │   ├── Call 1: 13 personality frameworks (parallel)
│   │   ├── Call 2: 48 archetypes from Hartwell & Chen taxonomy (parallel)
│   │   └── Call 3: 5 situational modes with per-mode AMPD deltas
│   ├── Additional entity-level items (cognitive schemas, identity, attractors,
│   │   beliefs, BDI, ToM) run as Phase 2b extensions
│   └── Forward-looking assessments: moral foundations, defense mechanisms,
│       decision-making profile, affinity profile
```

Add Phase 3 to the Phase 2b decomposition table (§5.1b) with a fourth call:

| Call | System prompt | Output |
|------|--------------|--------|
| Phase 3: Personality | 13 frameworks, archetypes, disposition, reconciliation | `{"frameworks": {...}, "archetypes": [...], ...}` |
| Phase 3: Situational | 5 modes with facet deltas | `{"situational_profiles": [...]}` |
| Phase 3: Forward-looking | Moral foundations, defense mechanisms, decision-making, affinity | `{"moral_foundations": {...}, "defense_mechanisms": {...}, ...}` |

### §6 Quality Gates Update

Add these completeness checks to §6.1:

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

**OCC Update:**
- [ ] Update existing gate "Emotion types must be from the 22 OCC enum" → "23 OCC enum" (add INTEREST)

Add these metrics to §6.4 Coverage Report:

| Metric | Value |
|--------|-------|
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

### §7 Worked Example Update

Add these sections to the Frida betrayal passage (passage frida-biography:037) worked example:

**§7.X SEC Agency (new)**

| Dimension | Value | Justification |
|-----------|-------|---------------|
| `self-agency` | **0.1** | Frida did not cause the betrayal |
| `other-agency` | **0.95** | Diego and Cristina's actions are the direct cause |

**§7.X Belief Entrenchment (new)**

| Field | Value |
|-------|-------|
| Belief reference | "Diego is fundamentally unfaithful" |
| Direction | reinforced |
| Resistance | 0.9 |

**§7.X Expectation-Violation (new)**

| Field | Value |
|-------|-------|
| Expectation violated? | Yes |
| Expected | Cristina as family ally, not romantic competitor |
| Actual | Cristina involved in the affair |
| Prediction error | 0.95 |
| Domain | social |

**§7.X CAPS Training Labels (new)**

| Category | Confidence |
|----------|-----------|
| relationship | 0.95 |
| threat | 0.70 |
| social | 0.60 |

**§7.X Checklist Completion (updated)**

Update the completion table from 16/16 to include new items:

| Dimension | Complete | Notes |
|-----------|----------|-------|
| (existing 16 items) | (unchanged) | |
| SEC Agency | Yes | self-agency=0.1, other-agency=0.95 |
| Belief Entrenchment | Yes | reinforced, resistance=0.9 |
| Expectation-Violation | Yes | error=0.95, domain=social |
| CAPS Training Labels | Yes | 3 categories |

**Note:** Personality profile (§4.17), situational personality (§4.18), cognitive schemas (§4.19), identity (§4.20), behavioural attractors (§4.21), moral foundations (§4.25), defense mechanisms (§4.26), decision-making (§4.28), and affinity profile (§4.29) are Phase 3 items assessed at the entity level, not per-passage. They would not appear in the per-passage worked example. Add a separate "Phase 3 Worked Example" subsection showing sample output for the primary subject.

### Appendix A Prompt Template Updates

**A.3 Phase 2a update:**

Add to the system prompt's OCC list: add `INTEREST` after `DISTRESS` in the parenthetical. Update "22 types" → "23 types".

Add to the system prompt's value ranges:
```
- SEC agency dimensions (optional): [0, 1] — assess self-agency and other-agency only
  for attribution emotion passages
```

Add to the user prompt's checklist type options: `caps-training-labels`, `belief-entrenchment`, `expectation-violation`.

**A.4 Phase 2b update:**

Add to the system prompt's assessment list:
```
- Entity identity (canonical names, pronouns, aliases, alter egos)
- Behavioural attractors (recurring action-tendency patterns with trigger/response)
- Cognitive schemas (5 types: formative, distortion-tendency, appraisal-bias,
  drive-narrative, behavioural-pattern)
- Relationship BDI (beliefs, desires, intentions about the other person)
- Theory of Mind (what does the subject believe the other believes/wants?)
- Per-relationship cognitive state (PAD, trust, SEC, gut feeling of the relationship)
```

**A.5 Phase 3: Personality Profile (new template)**

```
System prompt:
You are a personality psychologist assessing a biographical subject across multiple
validated frameworks. For EACH framework, provide your assessment with specific
biographical evidence citations. Assess independently — do not let one framework's
result bias another.

[Include the full 13-framework specification from §4.17]
[Include 25 PID-5 facets with descriptions]
[Include attachment style reference]

Respond with JSON only:
{
  "frameworks": {
    "ocean": {"openness": 0.0, ...},
    "mbti": {"type": "xxxx", ...},
    "jungian_stack": [{"function": "xx", "weight": 0.0, ...}],
    "enneagram": {"type": "type-N", "wing": "N", ...},
    "disc": {"primary": "xxx", ...},
    "belbin": {"primary": "xxx", ...},
    "thomas_kilmann": {"primary": "xxx", ...},
    "sdi": {"primary": "xxx", ...},
    "ampd": {"callousness": 50, ..., "evidence": "..."},
    "attachment": {"style": "xxx", "anxiety": 0.0, "avoidance": 0.0, ...},
    "locus_of_control": {"general": "internal", "domains": {...}, ...}
  },
  "published_assessments": [...]
}
```

**A.6 Phase 3: Situational Personality (new template)**

```
System prompt:
You are a personality psychologist assessing how a biographical subject's personality
traits shift under different situational contexts. Assess shifts on the AMPD facet
scale (25 PID-5 facets).

[Include 5 mode descriptions from §4.18]

Rules:
- Express shifts as integer deltas in [-50, +50]
- Ground EVERY delta in a specific biographical episode
- Only include modes with clear evidence; omit modes without evidence

Respond with JSON only:
{
  "situational_profiles": [
    {"mode": "stress", "facet_deltas": {"anxiousness": 15, ...}, "evidence": "..."}
  ]
}
```

**A.7 Phase 3: Forward-Looking Assessments (new template)**

```
System prompt:
You are a psychologist assessing a biographical subject on four additional dimensions.

1. MORAL FOUNDATIONS (Haidt 2001): Score each of 6 foundations [0, 1]
   care, fairness, loyalty, authority, sanctity, liberty

2. DEFENSE MECHANISMS (Vaillant 1992): Identify primary + secondary mechanisms
   Level 4 Mature: sublimation, humour, suppression, altruism
   Level 3 Neurotic: intellectualisation, reaction-formation, displacement, repression
   Level 2 Immature: projection, passive-aggression, acting-out, fantasy
   Level 1 Pathological: denial, distortion, splitting, delusional-projection

3. RISK ATTITUDE: Prospect theory indicators
   risk-gains: risk-averse / risk-neutral / risk-seeking
   risk-losses: loss-averse / loss-neutral / loss-tolerant
   loss-aversion: [1.0, 4.0]
   temporal-discount-rate: low / moderate / high / extreme

4. AFFINITY PROFILE: Domain preferences from Talevich 9 domains
   Per-domain strength [0, 1]
   Reward profile: feedback-speed, novelty-demand, mastery-satisfaction [0, 1]

Respond with JSON only:
{
  "moral_foundations": {"care": 0.0, "fairness": 0.0, ...},
  "defense_mechanisms": {"primary": "xxx", "secondary": ["xxx"], "maturity": 4, ...},
  "risk_attitude": {"risk_gains": "xxx", "risk_losses": "xxx", "loss_aversion": 2.5, ...},
  "affinity_profile": {"domains": {"mastery-and-competence": 0.9, ...},
                        "reward": {"feedback_speed": 0.0, ...}}
}
```

---

## Dead Schema Wiring Issues

File the following as separate GitHub issues. Each is a low-complexity handler fix.

| Entry Record | Dead Field | Recommended Action | Scale |
|-------------|-----------|-------------------|-------|
| `ProjectEntry` | `activityRefs` | Wire to `associated-with` edges from project to activity nodes | XS |
| `CurrentStateEntry` | `activeGoals` | Wire to goal activation (set `status=active` on referenced goal nodes) | XS |
| `DispositionProfileEntry` | `dispositionProfile` (List\<WeightedTerm\>) | Assess: either wire to Jungian function stack properties or remove — the same data is available from PersonalityProfileEntry.jungianStack | XS |
| `PersonalityProfileEntry` | `reconciliation`, `inconsistencies` | Wire reconciliation disagreements to `personality-reconciliation-{n}` properties; store inconsistencies as `personality-inconsistency-{n}` | S |
| `PersonalityProfileEntry` | Framework `evidence`, `confidence`, `source` | Wire to `{framework}-evidence`, `{framework}-confidence`, `{framework}-source` properties | S |
| `PersonalityProfileEntry` | `LocusAssessment` | Wire `locus-general` and `locus-{domain}` properties | XS |
| `PersonalityProfileEntry.Disposition` | `score`, `justification` per axis | Wire to `disposition-{axis}-score` and `disposition-{axis}-justification` properties | XS |
| `PersonalityProfileEntry.ArchetypeSelection` | `evidence`, `confidence` | Wire to `archetype-{rank}-evidence`, `archetype-{rank}-confidence` properties | XS |
| `ActivityEntry.Participant` | `role` | Wire to edge property `role` on the `participated` edge | XS |

---

## Implementation Notes

### Ordering

Edit the methodology doc in this order to minimise conflicts:

1. **§4.0b** — Expand the type-discriminated table first (this is the integration point)
2. **§4.0c** — Add Phase 3 description
3. **§4.2, §4.3, §4.7** — Update existing sections (small, surgical edits)
4. **§4.17–§4.35** — Add new sections in order (append after §4.16)
5. **§5** — Update pipeline architecture
6. **§6** — Update quality gates
7. **§7** — Update worked example
8. **Appendix A** — Add new templates, update existing ones

### What to watch for

- **Section numbering:** The worked example (§7) currently uses `3.X` and `4.X` prefixes inconsistently. Standardise to `7.X` for all worked example subsections.
- **Cross-references:** §4.0c references §4.1–4.16 items by number. Update all cross-references to include new items.
- **Prompt template lengths:** The Phase 3 personality prompt is large (13 frameworks). Follow the chunked extraction pattern from §5.1b — two parallel LLM calls for frameworks and archetypes.
- **Field registry (#514):** The 85-field count will increase. The coverage gate thresholds in §6 should reference the updated registry, not hard-code counts.
- **Mirror copy:** The methodology exists in both `biographies/docs/` and `docs/extraction/docs/`. Update both copies or consolidate to one with a symlink.

### Batch structure for implementation plan

| Batch | Work | Estimated size |
|-------|------|---------------|
| 1 | §4.0b, §4.0c, §4.2, §4.3, §4.7 updates | S — surgical edits to existing sections |
| 2 | §4.17–§4.21 (Tier 1 implemented dimensions) | M — 5 new sections with checklist tables |
| 3 | §4.22–§4.24 (Tier 1 structural dimensions) | S — 3 new sections |
| 4 | §4.25–§4.29 (Tier 2 psychological frameworks) | M — 5 new sections with framework details |
| 5 | §4.30–§4.35 (Tier 2 data dimensions) | S — 6 smaller sections |
| 6 | §5, §6, §7, Appendix A updates | M — supporting section updates |
| 7 | Dead schema issues filed | XS — issue creation only |

---

## References

### Code files
- `cognitive-api/.../EmotionType.java` — 23 canonical OCC types + 30 aliases
- `cognitive-api/.../SecDimensions.java` — self-agency, other-agency constants
- `cognitive-index/.../CognitiveDerivationEngine.java` — 15+ derivation pathways consuming PID-5 and Jungian stack
- `cognitive-index/.../CognitiveDefaults.java` — full derived config record
- `memory-seeding/.../PersonalityProfileEntry.java` — 13 frameworks, archetypes, situational profiles
- `memory-seeding/.../PersonalityProfileHandler.java` — handler with dead schema fields
- `memory-seeding/.../CognitiveSchemaEntry.java` — 5 schema types
- `memory-seeding/.../CognitiveSchemaHandler.java` — COGNITIVE_SCHEMA subgraph creation
- `memory-seeding/.../EntityEnrichmentEntry.java` — identity fields, behavioural attractors, CAPS patterns
- `memory-seeding/.../EntityEnrichmentHandler.java` — handler for entity-level enrichment
- `memory-seeding/.../GoalEntry.java` — contentDomain, contentSubdomain, motivationOrigin
- `mindmap-api/.../GoalVocabulary.java` — 9 domains, 23 subdomains, 4 motivation origins
- `cognition/.../situational/PersonalityStateIntegrator.java` — situational personality consumer
- `caps-engine/src/main/resources/caps-topology.yaml` — CAPS input node topology
- `biographies/scripts/extract_personality.py` — existing personality extraction script

### GitHub issues
- #1282 — this issue (methodology audit)
- #1271 — epic: extraction pipeline quality
- #1276 — epic: pre-extraction quality gate
- #1158 — re-extract with situational personality
- #529 — full pipeline re-run
- #514 — field registry (85 fields)
- #499 — template extraction (cognitive schemas)
- #543 — affinity profiles
- #538 — motivation taxonomy
- #594 — moral foundations (Haidt)
- #604 — defense mechanisms (Vaillant)
- #591 — theory of mind (Baker et al.)
- #598 — risk attitude (Kahneman & Tversky)
- #602 — temporal discounting (Ainslie, Mazur)
- #490 — belief entrenchment
- #790 — per-relationship cognitive state
- #600 — expectation-violation / active inference
- #416 — ONNX situation classifier training labels
- #824 — OCC emotion vocabulary (INTEREST addition)
- #1056 — situational personality (AMPD facet deltas)

### Academic references
- Haidt, J. (2001). The emotional dog and its rational tail. Psychological Review.
- Graham, J., Haidt, J., et al. (2013). Moral Foundations Theory. Advances in Experimental Social Psychology.
- Vaillant, G.E. (1992). Ego Mechanisms of Defense. American Psychiatric Press.
- Baker, C.L., Jara-Ettinger, J., Saxe, R., & Tenenbaum, J.B. (2017). Rational quantitative attribution of beliefs, desires and percepts. Nature Human Behaviour.
- Kahneman, D. & Tversky, A. (1979). Prospect Theory. Econometrica.
- Ainslie, G. (1975). Specious reward. Psychological Bulletin.
- Mazur, J.E. (1987). An adjusting procedure for studying delayed reinforcement. In Commons et al. (Eds.), Quantitative Analyses of Behavior.
- Silvia, P.J. (2006). Exploring the Psychology of Interest. Oxford University Press.
- Scherer, K.R. (2001). Appraisal considered as a process of multilevel sequential checking. In Scherer et al. (Eds.), Appraisal Processes in Emotion.
