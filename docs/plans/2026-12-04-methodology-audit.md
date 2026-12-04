# Methodology Audit Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> executing-plans to implement this plan task-by-task. This is a
> documentation editing task — no code, no tests, no IDE operations.
> Each task edits `biographies/docs/cognitive-extraction-methodology.md`
> per the design spec.

**Focal issue:** #1282 — Audit and update cognitive-extraction-methodology.md before final re-run
**Issue group:** #1282, #1158, #529

**Goal:** Update the extraction methodology to prescribe all 23 new cognitive dimensions so the final re-run captures everything the cognitive engine can consume.

**Architecture:** Section-by-section additions to the existing Phase 2 checklist (§4.17–§4.35), updates to 5 existing §4 sections, and updates to supporting sections (§5, §6, §7, Appendix A). One target file: `biographies/docs/cognitive-extraction-methodology.md`.

**Tech Stack:** Markdown editing, `gh` CLI for issue creation

## Global Constraints

- Target file: `biographies/docs/cognitive-extraction-methodology.md` (also mirrored at `docs/extraction/docs/cognitive-extraction-methodology.md` — update both or sync after)
- Design spec: `docs/specs/issue-1282-audit-methodology-doc/2026-12-04-methodology-audit-design.md`
- Every new §4.N section follows the established pattern: checklist table with #/item/output columns, decision guide where appropriate
- Preserve existing section numbering — do not renumber §4.1–4.16
- All content comes from the design spec — no invention needed

---

## Batch 1: Updates to existing §4 sections

### Task 1: Update §4.0b, §4.0c, §4.2, §4.3, §4.7

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §§ "Changes to Existing Sections" (lines 37–163)
- Produces: Updated methodology sections that reference §4.17–§4.35 (required before new sections make sense)

- [ ] **Step 1: Update §4.0b Type-Discriminated Checklist**

In the methodology doc at the table starting at line 478, add three new entity/memory type rows:
- `Cultural Context node` — Confidence (4.9), Norms (4.22)
- `Belief node` — Confidence (4.9), Belief system (4.24)
- `Cognitive Schema node` — Confidence (4.9), Schema classification (4.19)

Add new applicable items to existing rows per the spec's §4.0b table. The Person node row changes from "All 16" to "All 16 + 4.17–4.21, 4.25, 4.26, 4.28, 4.29, 4.35". Experience memory adds "4.30, 4.32, 4.35". Relationship memory adds "4.23, 4.27, 4.31". Goal node adds "updated 4.7, 4.33".

- [ ] **Step 2: Update §4.0c Two-Pass Enrichment**

After the existing Phase 2b description (around line 516), add the Phase 3 paragraph from the spec (lines 59–65). Update the Phase 2b applicable items list to include new entity-level items: Cognitive schemas (4.19), Entity identity (4.20), Behavioural attractors (4.21), Relationship BDI (4.23), Belief extraction (4.24), Theory of Mind (4.27).

- [ ] **Step 3: Update §4.2 OCC Emotion Assessment**

Four changes per spec lines 69–99:
1. Change "22 OCC types" → "23 OCC types" throughout the section
2. Add INTEREST row to the emotion table (between DISTRESS and HAPPY_FOR): `Epistemic | INTEREST | Does the subject find this intellectually engaging, curious, or absorbing? (Silvia 2006)`
3. Add normalisation alias table (32 aliases → 13 canonical types) after the main table
4. Note: Appendix A prompt template update is in Batch 6

- [ ] **Step 4: Update §4.3 SEC Appraisal**

Add items S9 (self-agency) and S10 (other-agency) after S8 per spec lines 101–112. Include the "When to assess agency" guidance paragraph. These are optional dimensions stored as `sec-self-agency` and `sec-other-agency`.

- [ ] **Step 5: Update §4.7 Goal System Assessment**

Add items G7–G11 after the existing G6 per spec lines 114–162. Include the three reference tables: 9 content domains, 23 content subdomains, 4 motivation origins.

- [ ] **Step 6: Verify consistency**

Read through §4.0b–§4.7 to ensure cross-references are consistent. The type-discriminated table (§4.0b) should reference sections that now exist or will be added in later batches.

- [ ] **Step 7: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): update §4.0b, §4.0c, §4.2, §4.3, §4.7 — new dimensions Refs #1282"
```

---

## Batch 2: Tier 1 implemented dimensions (§4.17–§4.21)

### Task 2: Add §4.17 Personality Profile Assessment

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.17 (lines 167–231)
- Produces: §4.17 section with 13-framework checklist, PID-5 facet table, attachment style reference

- [ ] **Step 1: Insert §4.17 after §4.16**

After the §4.16 Gut Feeling section (around line 876), insert the full §4.17 Personality Profile Assessment section from the spec. This includes:
- PP1–PP13 checklist table (13 frameworks)
- PID-5 facets table (25 facets with descriptions)
- "Why PID-5 matters" and "Why Jungian stack matters" explanatory paragraphs
- Attachment style reference table (4 styles)

- [ ] **Step 2: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.17 Personality Profile Assessment Refs #1282"
```

### Task 3: Add §4.18–§4.21

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.18–§4.21 (lines 232–335)
- Produces: 4 new sections covering situational personality, cognitive schemas, entity identity, behavioural attractors

- [ ] **Step 1: Insert §4.18 Situational Personality Assessment**

After §4.17, insert the §4.18 section from spec lines 232–263. Includes:
- SP1–SP3 checklist table
- 5 situational modes table (stress, flow, social_collaborative, social_competitive, social_hierarchical)
- Decision guide for delta assessment

- [ ] **Step 2: Insert §4.19 Cognitive Schema Extraction**

After §4.18, insert the §4.19 section from spec lines 264–289. Includes:
- CS1–CS4 checklist table
- 5 schema types table (formative, distortion-tendency, appraisal-bias, drive-narrative, behavioural-pattern)

- [ ] **Step 3: Insert §4.20 Entity Identity Extraction**

After §4.19, insert §4.20 from spec lines 290–310. Includes:
- ID1–ID6 checklist table (canonical names, pronouns, preferred forms, aliases, alter egos)

- [ ] **Step 4: Insert §4.21 Behavioural Attractor Extraction**

After §4.20, insert §4.21 from spec lines 311–335. Includes:
- BA1–BA5 checklist table (name, description, trigger, response, strength)
- Decision guide for identifying attractors from biographical patterns

- [ ] **Step 5: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.18–§4.21 situational/schemas/identity/attractors Refs #1282"
```

---

## Batch 3: Tier 1 structural dimensions (§4.22–§4.24)

### Task 4: Add §4.22–§4.24

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.22–§4.24 (lines 336–396)
- Produces: 3 new sections covering cultural context, relationship BDI, belief extraction

- [ ] **Step 1: Insert §4.22 Cultural Context Extraction**

After §4.21, insert §4.22 from spec lines 336–356. Includes:
- CC1–CC3 checklist table (description, norms, associations)
- Norm structure (name, strength 0–1, description)

- [ ] **Step 2: Insert §4.23 Relationship BDI Assessment**

After §4.22, insert §4.23 from spec lines 357–374. Includes:
- BDI1–BDI3 checklist table (beliefs about the other, desires regarding the relationship, intentions toward the other)

- [ ] **Step 3: Insert §4.24 Belief Extraction**

After §4.23, insert §4.24 from spec lines 375–396. Includes:
- BL1–BL4 checklist table (description, cognitiveKind, confidence, entity references)
- Cognitive kind reference table

- [ ] **Step 4: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.22–§4.24 cultural/BDI/beliefs Refs #1282"
```

---

## Batch 4: Tier 2 psychological frameworks (§4.25–§4.29)

### Task 5: Add §4.25–§4.26 (Moral Foundations, Defense Mechanisms)

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.25–§4.26 (lines 397–454)
- Produces: 2 new sections with Haidt 6 dimensions and Vaillant 4-level hierarchy

- [ ] **Step 1: Insert §4.25 Moral Foundations Assessment**

After §4.24, insert §4.25 from spec lines 397–427. Includes:
- MF1–MF6 checklist table (care, fairness, loyalty, authority, sanctity, liberty, all [0,1])
- Interpretation guide
- Biographical evidence guide table

- [ ] **Step 2: Insert §4.26 Defense Mechanism Assessment**

After §4.25, insert §4.26 from spec lines 428–454. Includes:
- DM1–DM4 checklist table
- Vaillant hierarchy table (4 levels, 16 mechanisms)
- Decision guide

- [ ] **Step 3: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.25–§4.26 moral foundations/defense mechanisms Refs #1282"
```

### Task 6: Add §4.27–§4.29 (ToM, Decision-Making, Affinity)

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.27–§4.29 (lines 455–522)
- Produces: 3 new sections covering theory of mind, decision-making profile, affinity profiles

- [ ] **Step 1: Insert §4.27 Theory of Mind Assessment**

After §4.26, insert §4.27 from spec lines 455–469.

- [ ] **Step 2: Insert §4.28 Decision-Making Profile**

After §4.27, insert §4.28 from spec lines 470–500. Includes risk attitude (Kahneman & Tversky) and temporal discounting (Ainslie/Mazur) sub-items.

- [ ] **Step 3: Insert §4.29 Affinity Profile**

After §4.28, insert §4.29 from spec lines 501–522. Includes domain preferences and reward profile.

- [ ] **Step 4: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.27–§4.29 ToM/decision-making/affinity Refs #1282"
```

---

## Batch 5: Tier 2 data dimensions (§4.30–§4.35)

### Task 7: Add §4.30–§4.35

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec §4.30–§4.35 (lines 523–604)
- Produces: 6 new sections (5 substantive + 1 reserved)

- [ ] **Step 1: Insert §4.30–§4.35**

After §4.29, insert all remaining sections from spec lines 523–604:
- §4.30 Belief Entrenchment Assessment
- §4.31 Per-Relationship Cognitive State
- §4.32 Expectation-Violation Episodes
- §4.33 Motivation Taxonomy Tagging
- §4.34 (Reserved)
- §4.35 CAPS Training Label Annotation

- [ ] **Step 2: Verify full §4 reads coherently**

Read from §4.17 through §4.35 to verify consistent formatting, no duplicate section numbers, cross-references are valid.

- [ ] **Step 3: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): add §4.30–§4.35 entrenchment/relationship/expectation/taxonomy/CAPS Refs #1282"
```

---

## Batch 6: Supporting section updates

### Task 8: Update §5 Pipeline Architecture

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec "§5 Pipeline Architecture Update" (lines 607–630)
- Produces: Updated architecture diagram with Phase 3, updated decomposition tables

- [ ] **Step 1: Update §5.1 Architecture diagram**

Add Phase 3 to the pipeline architecture ASCII diagram (around line 883). Insert after the Phase 2b block:

```
  ├── Phase 3: Personality and identity extraction (LLM, one-time)
  │   ├── Primary subject only — requires full corpus context
  │   ├── Items: 13 personality frameworks, archetypes, situational modes,
  │   │   moral foundations, defense mechanisms, decision-making, affinity
  │   └── Disposition profile extraction (existing, moved from Phase 2b)
```

- [ ] **Step 2: Add Phase 3 decomposition to §5.1b**

After the Phase 2b decomposition table, add the Phase 3 decomposition per the spec.

- [ ] **Step 3: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): update §5 pipeline architecture with Phase 3 Refs #1282"
```

### Task 9: Update §6 Quality Gates

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec "§6 Quality Gates Update" (lines 631–686)
- Produces: Updated completeness checks and coverage report metrics

- [ ] **Step 1: Add personality completeness checks to §6.1**

After the existing completeness checks (around line 1202), add the personality, cognitive schema, identity, behavioural attractor, belief, cultural context, and forward-looking checks from the spec.

- [ ] **Step 2: Update §6.4 Coverage Report**

Add the new metrics table rows (PID-5 facets, Jungian functions, situational profiles, schema nodes, identity coverage, forward-looking dimensions) to the coverage report section.

- [ ] **Step 3: Update OCC validation**

Change "Emotion types must be from the 22 OCC enum" → "23 OCC enum" in §5.3 output validation (line 1171).

- [ ] **Step 4: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): update §6 quality gates for new dimensions Refs #1282"
```

### Task 10: Update §7 Worked Example and Appendix A

**Files:**
- Modify: `biographies/docs/cognitive-extraction-methodology.md`

**Interfaces:**
- Consumes: Design spec "§7 Worked Example Update" (lines 687–737) and "Appendix A" (lines 738–856)
- Produces: Extended worked example, new/updated prompt templates

- [ ] **Step 1: Add new dimensions to §7 Worked Example**

After the existing §7.3 Checklist Completion table (around line 1507), add sections per the spec for:
- §7.2 additions: Belief entrenchment, expectation-violation markers, CAPS training labels on the betrayal passage
- Update the checklist completion table to include all new dimensions

- [ ] **Step 2: Update Appendix A §A.3 Phase 2a template**

Update the system prompt (around line 1630) to list 23 emotion types (add INTEREST), and add self-agency/other-agency to SEC dimensions.

- [ ] **Step 3: Update Appendix A §A.4 Phase 2b template**

Update the system prompt (around line 1680) to include behavioural attractors, entity identity, BDI, beliefs, and expanded goal fields.

- [ ] **Step 4: Add Appendix A §A.5 Phase 3 Personality Profile template**

Add a new prompt template for personality extraction per the spec. This is the template equivalent of `extract_personality.py`'s prompt.

- [ ] **Step 5: Add Appendix A §A.6 Phase 3 Cognitive Schema template**

Add the cognitive schema extraction prompt template.

- [ ] **Step 6: Commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): update §7 worked example and Appendix A templates Refs #1282"
```

---

## Batch 7: Dead schema wiring issues + sync

### Task 11: File dead schema wiring issues and sync mirror

**Files:**
- None modified (GitHub issue creation only)
- Sync: `docs/extraction/docs/cognitive-extraction-methodology.md` from `biographies/docs/`

**Interfaces:**
- Consumes: Design spec "Dead Schema Wiring Issues" (lines 857–874)
- Produces: GitHub issues for each handler wiring gap; synced mirror copy

- [ ] **Step 1: File issues for dead schema fields**

Create one issue per wiring gap using `gh issue create`. Per the spec, these are:
1. `ProjectEntry.activityRefs` not consumed → wire to "associated-with" edges
2. `CurrentStateEntry.activeGoals` not consumed → wire to goal activation state
3. `DispositionProfileEntry.dispositionProfile` (List<WeightedTerm>) not consumed → wire or remove
4. `PersonalityProfileEntry.reconciliation/inconsistencies` not consumed → wire to properties
5. `PersonalityProfileEntry.Disposition.score/justification` not consumed → wire to properties
6. `ActivityEntry.Participant.role` not consumed → wire to edge properties

```bash
gh issue create --repo casehubio/neocortex --title "Wire ProjectEntry.activityRefs in ProjectHandler" --body "..." --label "scale: XS,complexity: Low"
```

(Repeat for each issue. All are XS/Low.)

- [ ] **Step 2: Sync mirror copy**

```bash
cp biographies/docs/cognitive-extraction-methodology.md docs/extraction/docs/cognitive-extraction-methodology.md
```

- [ ] **Step 3: Final commit**

```bash
git add biographies/docs/cognitive-extraction-methodology.md docs/extraction/docs/cognitive-extraction-methodology.md
git commit -m "docs(methodology): sync mirror copy, complete audit Closes #1282"
```

---

## References

- [docs/specs/issue-1282-audit-methodology-doc/2026-12-04-methodology-audit-design.md] — design spec this plan implements
- [biographies/docs/cognitive-extraction-methodology.md] — target document
- [memory-seeding/.../PersonalityProfileEntry.java] — 13 frameworks + dead schema fields
- [memory-seeding/.../CognitiveSchemaEntry.java] — 5 schema types
- [memory-seeding/.../EntityEnrichmentEntry.java] — identity, attractors, CAPS patterns
- [cognitive-index/.../CognitiveDerivationEngine.java] — 15+ derivation pathways
- [cognitive-api/.../EmotionType.java] — 23 OCC types + aliases
- [GitHub #1282] — focal issue
- [GitHub #1271] — parent epic
- [GitHub #514] — field registry
