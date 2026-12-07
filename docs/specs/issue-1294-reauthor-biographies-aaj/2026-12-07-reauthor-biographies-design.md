# Re-author All 5 Biographies Through Author-Adversary-Judge Pipeline

**Issue:** casehubio/neocortex#1294
**Date:** 2026-12-07
**Branch:** issue-1294-reauthor-biographies-aaj

---

## 1. Problem

All 5 biography corpora (Frida Kahlo, Charles Darwin, Napoleon Bonaparte, Marcus Aurelius, Atticus Finch) were written by a single author without the three-agent quality pipeline prescribed in `biography-authoring.md` §0.7. The methodology has since been substantially improved:

- §0.2a dimension exemplars showing RICH vs THIN source material
- Writing guidance for the 4 weakest dimensions (theory of mind, defense mechanisms, habituation, relationships)
- Richness scorer feedback loop wired into the Judge
- Corpus coverage boost for dimensions THIN/ADEQUATE across the corpus
- Validated thresholds (≥0.55 INCLUDE, 0.35-0.55 DISCRETION, <0.35 OMIT) from #1302 Frida validation

The existing biographies predate all of this work. Even Frida's #1302 run was a pipeline format validation, not a production run with the final methodology.

**Current richness matrix weaknesses:**

| Dimension | Weak subjects | Rating |
|-----------|--------------|--------|
| Theory of mind | Darwin, Napoleon | THIN |
| Defense mechanisms | Frida (THIN), Darwin, Marcus (ADEQUATE) | Mixed |
| Habituation | Atticus, Napoleon | ADEQUATE |
| Relationships | Darwin, Napoleon | ADEQUATE |

## 2. Solution

Fresh re-authoring of all 5 subjects through the full Author-Adversary-Judge pipeline, one subject per session, with extraction after each subject to feed the updated richness matrix into subsequent Judge decisions.

## 3. Execution Model

### 3.1 One Subject Per Session

Each session executes the complete pipeline for one subject:

1. **Preserve existing** — rename `biography.md` → `biography-v0.md` (keep all prior versions)
2. **Author writes** — fresh biography following full methodology, using existing biography as factual reference
3. **Author records** — `omissions.yaml` manifest of deliberate exclusions
4. **Adversary Phase A** — blind scan of new biography (no access to omissions)
5. **Adversary Phase B** — manifest challenge (now reads omissions.yaml)
6. **Adversary outputs** — `gaps.yaml` with findings
7. **Judge scores** — 9 inclusion dimensions + corpus coverage boost → `inclusions.yaml`
8. **Author incorporates** — all INCLUDE items + chosen DISCRETION items
9. **Second-pass Adversary** — fresh blind scan + manifest challenge on updated biography
10. **Second-pass Judge** — quality gate: no finding ≥0.55 composite → biography ready. If findings remain above threshold, the Author incorporates them and the biography proceeds to extraction — the methodology prescribes two full passes maximum (§0.7 Step 5)
11. **Extract** — full pipeline: `extract_structure.py` → `enrich_cognitive.py` → `enrich_entity.py` → `extract_personality.py` → `extract_subject_profile.py` → `assemble_corpus.py`
12. **Score** — `dimensional_richness.py` → update `richness-matrix.json`
13. **Compare** — `compare_corpus.py` against previous engram for regression detection

### 3.2 Subject Order

Frida → Darwin → Napoleon → Marcus → Atticus

**Rationale:** Frida first as the best-understood subject (most reference material, single THIN dimension). Darwin and Napoleon next (3 weak dimensions each — most to gain). Marcus and Atticus last (1 weak dimension each). Each subject's richness scores update the corpus matrix for subsequent Judges.

### 3.3 Author Input Context

For each subject, the Author agent receives:

1. **Subject identity** — who they are, historical period, key life facts
2. **Existing biography** (`biography-v0.md`) — as factual reference, not a template to revise
3. **Full methodology** — `biography-authoring.md` (§0.1-§0.7 complete, including §0.2a dimension exemplars and writing guidance for weak dimensions)
4. **Richness matrix** — `richness-matrix.json` showing per-subject and corpus-level dimension ratings, updated after each prior subject
5. **Source material guidance** — for historical subjects: key scholarly sources and what they cover; for fictional subjects (Atticus): the canonical works and what can be stated vs inferred

### 3.4 Version Preservation

All existing versions preserved for comparison:

```
biographies/<subject>/
  biography-v0.md          ← original (pre-improvement) authoring
  biography-v1.md          ← exists for Frida, Darwin, Napoleon (intermediate versions)
  biography.md             ← new AAJ-pipeline output (this work)
  omissions.yaml           ← Author's deliberate exclusions
  gaps.yaml                ← Adversary findings
  inclusions.yaml          ← Judge decisions
  engram.json              ← new extraction output
  engram-v0.json           ← previous engram (renamed from engram.json)
```

## 4. Success Criteria

### 4.1 Per-Biography Gates

- All 15 cognitive richness dimensions rated **RICH** (target)
- No dimension below **ADEQUATE** (hard gate)
- Goal count within 40-80 range after deduplication
- Second-pass quality gate: no Adversary finding scores ≥0.55 composite

### 4.2 Corpus-Level Gates

- Zero THIN columns in the corpus coverage matrix
- Zero ADEQUATE columns in the corpus coverage matrix (target)
- Weak dimensions (theory of mind, defense mechanisms, habituation, relationships) rated **RICH** in at least 4/5 subjects

### 4.3 Pipeline Verification

- All extraction scripts run without error
- Coverage gate (`coverage.py`) passes with no missing required fields
- Richness scorer shows no regression vs previous engram on any dimension

## 5. What This Does NOT Cover

- **Runtime affinity profiles** (#543) — extraction side already captures affinities; runtime CognitiveDefaults wiring is separate work
- **Belief entrenchment runtime** (#490) — purely runtime BeliefRevisionPhase logic, not extraction
- **NLP/NLI verification gate** (#1297) — punted; can be retroactively applied to existing engrams
- **Corpus import into cognitive engine** (#578, #577) — separate queue items that follow extraction
- **Personality coherence testing** — interesting post-extraction validation (from HEXACO research), but not in scope for this work

## 6. Risks

| Risk | Mitigation |
|------|-----------|
| Author unconsciously replicates old biography structure | §0.2a exemplars drive new writing patterns; Adversary catches flat prose |
| Context exhaustion mid-pipeline for a subject | One subject per session; each step produces durable artifacts |
| Richness scorer thresholds too aggressive | ADEQUATE is the hard gate, RICH is the target; second pass catches remaining gaps |
| Extraction scripts have undiscovered bugs | Frida goes first (most reference material for comparison) |

## References

- `biographies/docs/biography-authoring.md` — the full authoring methodology (§0.1-§0.7)
- `biographies/docs/cognitive-extraction-methodology.md` — extraction pipeline specification
- `biographies/richness-matrix.json` — current corpus richness ratings
- `biographies/scripts/dimensional_richness.py` — richness scorer
- `biographies/frida-kahlo/inclusions.yaml` — #1302 validation output (reference for Judge format)
- #1302 — three-agent pipeline validation (Frida dry run)
- #1291 — LLM goal deduplication
- #1295 — dimensional richness scorer
- #1296 — end-to-end methodology audit
- #1301 — dimension exemplars and writing guidance
- #1303 — richness scorer feedback loop
- Park et al. 2024 — Stanford generative agent simulations (biographical length correlates with agent fidelity)
- Mercer et al. 2025 — HEXACO personality replication (pilot-testing biographies on personality inventories)
