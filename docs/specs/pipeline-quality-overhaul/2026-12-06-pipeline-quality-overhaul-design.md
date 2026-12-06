# Cognitive Extraction Pipeline — Quality Overhaul

**Date:** 2026-12-06
**Tracks:** #1295, #1296, #1294 (and new issues filed from this spec)
**Prerequisite for:** #1294 (re-author all 5 biographies through Author-Adversary-Judge pipeline)

## Problem Statement

The cognitive extraction pipeline produces engrams with structural quality gaps that no amount of re-authoring can fix without pipeline changes. Measurement of all 5 existing engrams reveals:

| Finding | Evidence |
|---------|----------|
| Zero habituation trajectories | All 5 corpora: habituation field populated as per-memory point estimates (novelty/score/echoes), but zero cross-memory response trajectories |
| Three structured dimensions silently dropped | belief_extraction (123/126 extracted), expectation_violation (90/126), belief_entrenchment (101/126) — all lost in assembly whitelist omission |
| Theory of mind nearly absent | 0–3 memories across all 5 corpora |
| Defense mechanisms sparse and unstructured | 2–21 keyword mentions, no extraction field |
| Moral reasoning wildly inconsistent | 1 (Frida) to 187 (Atticus) keyword mentions, no extraction field |
| Cultural context sparse | 6–21 keyword mentions, no extraction field |
| No depth measurement | coverage.py checks field population (habituation shows 70%+), not content depth (habituation trajectories = 0) |
| No cross-memory analysis | Pipeline does per-memory enrichment → assembly with no step to derive trajectories, patterns, or evolution |

## Approach

Bottom-up: measure first, then fix what the data says is broken, then improve authoring for what extraction can't compensate for.

## Phase 1: Dimensional Richness Scorer

**Script:** `biographies/scripts/dimensional_richness.py`

Reads an engram.json and scores each of the 15 §0.2 dimensions as RICH / ADEQUATE / THIN using heuristics on structured fields.

### Scoring Heuristics

| Dimension | RICH | ADEQUATE | THIN |
|-----------|------|----------|------|
| Affect (PAD) | ≥80% memories have PAD, full [-1,1] range on all 3 axes | 50–80% | <50% or compressed range |
| OCC emotions | ≥12 distinct types, intensity variation | 6–12 types | <6 types |
| SEC appraisal | ≥60% experience memories, ≥3 SEC dimensions scored | 30–60% | <30% |
| Action tendencies | ≥5 distinct types, dominant varies across memories | 3–5 types | <3 types |
| Drive impact | All 4 drives have ≥5 non-zero memories | 3 drives represented | <3 drives |
| CAPS inputs | ≥4 input categories, varying activation levels | 2–4 categories | <2 categories |
| Goal system | ≥20 goals with status distribution, ≥3 relationship types | 10–20 goals | <10 goals |
| Relationships | ≥5 named relationships with ≥3 memories each showing trajectory | 3–5 relationships | <3 |
| Cognitive distortions | ≥8 types, strength variation | 4–8 types | <4 types |
| Moral reasoning | ≥5 entries with foundation type diversity | 2–5 entries | <2 entries |
| Defense mechanisms | ≥5 entries with mechanism type diversity | 2–5 entries | <2 entries |
| Theory of mind | ≥5 entries showing perception of others | 2–5 entries | <2 entries |
| Cultural context | ≥5 entries with norm/expectation content | 2–5 entries | <2 entries |
| Sub-thoughts | ≥5 types used, ≥60% experience memories have ≥3 sub-thoughts | 3–5 types, 30–60% | <3 types or <30% |
| Habituation | ≥3 stimulus types with ≥3 memories each showing response trajectory | 1–2 stimulus types | 0 trajectories |

Thresholds for the 4 new fields (moral reasoning, defense mechanisms, ToM, cultural context) are provisional — calibrate against the first extraction run with those fields added.

### Output

1. **Per-engram scorecard** — 15 dimensions with RICH/ADEQUATE/THIN rating and supporting counts
2. **Cross-corpus coverage matrix** — matches the §0.7 format in biography-authoring.md, suitable for the Judge's input

## Phase 2: Fix Assembly Whitelist Bug

**File:** `biographies/scripts/assemble_corpus.py`

Add `belief_extraction`, `expectation_violation`, `belief_entrenchment`, `caps_training_labels` to:
- The extra-key carry-forward list at line 1471–1477
- The cognitive field extraction at line 1491–1494

Re-run assembly only (not full pipeline) on all 5 corpora to recover these fields.

## Phase 3: Add Missing Extraction Fields

**File:** `biographies/scripts/enrich_cognitive.py`

Add 4 new structured sections to the enrichment prompt:

### Section 19: Defense Mechanisms

```
Format: [{"type": "sublimation", "strength": 0.80, "trigger": "what triggered the defense", "protected_from": "what the subject is defending against"}]
Types: sublimation, intellectualization, denial, projection, displacement, repression, rationalization,
       reaction_formation, compartmentalization, regression, dissociation, humor, identification, undoing, isolation
If none present, omit this field.
```

### Section 20: Moral Reasoning

```
Format: [{"foundation": "care", "direction": "uphold|violate", "strength": 0.80, "reasoning": "one sentence describing the moral judgment"}]
Foundations: care, fairness, loyalty, authority, sanctity, liberty (Haidt moral foundations)
If none present, omit this field.
```

### Section 21: Theory of Mind

```
Format: [{"target": "person name", "attribution": "what subject believes target thinks/feels", "accuracy": "accurate|inaccurate|unknown", "confidence": 0.0-1.0}]
If none present, omit this field.
```

### Section 22: Cultural Context

```
Format: [{"norm_type": "expectation|prohibition|value|custom", "description": "the cultural norm or context", "subject_stance": "conforming|resisting|unaware|conflicted"}]
If none present, omit this field.
```

Assembly whitelist must also be updated to carry these 4 new fields through to the engram.

## Phase 4: Cross-Memory Synthesis

**Script:** `biographies/scripts/synthesize_trajectories.py`

New pipeline step between enrichment and assembly. Reads enriched memories, produces cross-memory synthesis.

### Synthesis Operations

1. **Habituation trajectories** — group memories by stimulus type (from habituation.echoes + entity overlap), order by temporal_period, derive response trajectory (how habituation_score, PAD, action tendencies changed across exposures to the same stimulus type)

2. **Defense mechanism patterns** — group defense mechanisms by type across memories, identify recurring patterns and evolution over time

3. **Belief evolution** — connect belief_extraction → belief_entrenchment instances across memories, track how beliefs were reinforced/challenged/revised across the life

4. **Relationship trajectories** — group relationship assessments by other_agent, derive trust/quality trajectory across memories (extends existing per-memory snapshots)

5. **Theory of mind development** — track accuracy of subject's attributions about specific people over time

### Output

`trajectories.json` in the corpus directory. Assembly incorporates it into the engram as a new top-level `trajectories` section alongside nodes/edges/memories.

### Pipeline Integration

Insert into `run_pipeline.sh` after enrichment, before assembly:

```
Step 4.5: Cross-memory trajectory synthesis
  $VENV $SCRIPT_DIR/synthesize_trajectories.py "$CORPUS/enriched.json" --output "$CORPUS/trajectories.json"
```

## Phase 5: Improve Authoring Methodology

**File:** `biographies/docs/biography-authoring.md`

Based on measurement evidence from Phase 1 (which dimensions are THIN across all corpora):

1. **Dimension exemplars** — for each §0.2 dimension, add "what RICH source material looks like" vs "what THIN source material looks like"

2. **Habituation writing guidance** — show the same stimulus type recurring across multiple passages, with the subject's response changing each time. Example: "Diego's infidelity" appears in passages 5, 12, 18 with escalating then plateauing emotional response.

3. **Defense mechanism writing guidance** — describe how the subject copes with threatening material, naming the specific behavior without clinical labels. Example: "She channeled her grief into the most productive painting period of her career" (sublimation, never named).

4. **Theory of mind writing guidance** — show the subject reading or misreading other people's intentions — what they believed someone else was thinking, and whether they were right.

5. **Cognitive distortion honesty** — address the "too sympathetic" problem: every person has systematic thinking biases — name them without moralizing. Marcus's catastrophizing disguised as philosophy. Darwin's generous public persona masking fierce priority competition.

## Phase 6: Validate Three-Agent Pipeline

Dry-run the Author → Adversary → Judge pipeline on one biography (Frida, as the strongest corpus). Validate:
- omissions.yaml format works in practice
- gaps.yaml format works in practice
- Judge scoring produces sensible composites (calibrate 0.55/0.35 thresholds)
- The richness scorer produces the coverage matrix the Judge needs

## Phase 7: Close the Feedback Loop

1. Wire richness scorer output into the Judge's corpus coverage matrix input
2. Add quality regression detection: compare before/after extraction, flag any dimension score that decreased
3. End-to-end validation: re-run extraction on one biography, measure improvement against baseline

## Issue Breakdown

| # | Title | Scale | Phase | Depends on |
|---|-------|-------|-------|------------|
| #1295 | Build automated dimensional richness scorer | S/Med | 1 | — |
| NEW | Fix assembly whitelist — recover belief/expectation/entrenchment fields | XS/Low | 2 | — |
| NEW | Add defense mechanisms, moral reasoning, ToM, cultural context extraction fields | S/Med | 3 | — |
| NEW | Build cross-memory trajectory synthesis script | M/Med | 4 | Phase 3 |
| NEW | Add dimension exemplars and writing guidance to authoring methodology | S/Low | 5 | Phase 1 (measurement evidence) |
| #1296 | Full end-to-end methodology audit | S/Low | 5 | — |
| NEW | Validate three-agent pipeline on one biography | S/Med | 6 | Phases 1–5 |
| NEW | Wire richness scorer to Judge + quality regression detection | XS/Low | 7 | Phases 1, 6 |

## References

- biographies/docs/biography-authoring.md — authoring pipeline specification (§0.1–0.7)
- biographies/docs/cognitive-extraction-methodology.md — extraction pipeline methodology (§1–§8)
- biographies/scripts/enrich_cognitive.py — enrichment prompt (18 sections, to become 22)
- biographies/scripts/assemble_corpus.py:1471–1477 — assembly whitelist (bug location)
- platform#1052 — NLP normalisation engine (informs D5: no keyword matching)
- #1297 — NLP/NLI verification gate (parked, doesn't require bio regeneration)
