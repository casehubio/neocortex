# HANDOFF — casehub-neocortex

## Last Session (2026-12-07)

### What Was Done

**#1294 — Re-author all 5 biographies through Author-Adversary-Judge pipeline: COMPLETE**

Full two-pass AAJ cycle on all 5 existing biographies, plus authored and extracted a 6th biography (Hermione Granger). All 6 engrams at 15/15 RICH on the dimensional richness scorer.

| Subject | Words before→after | INCLUDE items | Quality gate | Engram |
|---------|-------------------|---------------|-------------|--------|
| Frida Kahlo | 9,238→11,865 | 8 | PASS (0.55) | 5.2MB, 392 mem, 215 nodes, 535 edges |
| Charles Darwin | 9,511→11,797 | 10 (+Malthus) | PASS (0.49) | 5.6MB, 438 mem, 234 nodes, 618 edges |
| Napoleon Bonaparte | 8,916→10,249 | 9 (+slavery) | PASS (0.50) | 5.3MB, 425 mem, 269 nodes, 563 edges |
| Marcus Aurelius | 8,865→9,713 | 6 | PASS (0.50) | 7.7MB, 806 mem, 253 nodes, 639 edges |
| Atticus Finch | 8,168→8,537 | 2 | PASS (0.50) | 9.4MB, 985 mem, 328 nodes, 824 edges |
| Hermione Granger | — (new) → 9,018 | 4 | PASS (0.50) | 4.0MB, 337 mem, 188 nodes, 457 edges |

### AAJ Pipeline Execution Pattern

Each biography went through:
1. **Author** — read biography, write `omissions.yaml` (intentional exclusions)
2. **Adversary** (fork agent) — Phase A blind scan of biography only, Phase B manifest challenge against omissions
3. **Judge** — score each finding against 9 inclusion dimensions + corpus coverage boost; ≥0.55 → INCLUDE
4. **Author incorporation** — edit biography to incorporate INCLUDE items
5. **Second Adversary** (fork agent) — repeat on revised biography
6. **Second Judge** — score findings; quality gate: no finding ≥0.55 → biography ready
7. **Extraction pipeline** — run_pipeline.sh through Vertex AI

Parallelism: Adversary passes were forked. Multiple extraction pipelines ran concurrently. Author omissions for Marcus+Atticus written simultaneously. Judge passes for Marcus+Atticus forked in parallel.

### Pipeline Bugs Found and Fixed

Three None-handling bugs — all the same root cause: LLM returns explicit `null` for list fields, and `dict.get(key, [])` returns `None` (not `[]`) when the key exists with value None.

| File | Fix | Commit |
|------|-----|--------|
| `enrich_cognitive.py` | `or []` coalescing + None guard on entry | `aa6cf2ed6` |
| `synthesize_trajectories.py` | `or []` for theory_of_mind, defense_mechanisms | `e512f7312` |
| `dimensional_richness.py` | `or []` for all 4 new enrichment fields | `e512f7312` |

**Convention established:** Use `data.get(key) or []` not `data.get(key, [])` for any LLM-returned field. The latter does NOT protect against explicit None.

### Quality Audit Findings

Four parallel audit agents examined the extraction quality:

**1. Defense mechanisms (~30% over-tagged)**
- LLM over-tags intellectualization (any cognitive activity) and sublimation (any productive activity after stress)
- These two types account for 35-52% of all instances
- LLM invents non-standard types (`procrastination_via_perfectionism`, `investigation`, `manic_activity`)
- Core mechanisms (intellectualization, sublimation, rationalization, denial, projection) are accurately tagged
- **Fix at import:** type normalization table mapping to canonical taxonomy + confidence threshold

**2. Theory of mind (~40% inflated)**
- LLM treats beliefs-about-groups ("the mob", "European monarchs") and self-reflection as ToM
- Napoleon: 533 ToM entries, 322 unique targets — many are abstractions, not people
- Person-to-person ToM entries are solid (Napoleon modeling Joséphine, Darwin modeling FitzRoy)
- **Fix at import:** filter to named-individual-models-named-individual
- **Fix for future runs:** tighten enrichment prompt ToM definition (5-minute prompt change)

**3. Marcus memory inflation (806 total, only 91 experience)**
- 324 reflection + 255 mood memories from philosophical content triggering over-generation
- 125 memories with hallucinated junk domains (`stoicism, philosophy, governance`)
- Experience memory count (91) is actually the LOWEST in the corpus
- Zero near-duplicates — inflation is quantity of synthesis, not duplication
- **Fix at import:** reject non-canonical domains; non-experience memories filtered naturally

**4. Pre/post comparison (Frida baseline)**
- Pre-AAJ: **zero** defense mechanisms, **zero** ToM, **zero** BDI entries — fields didn't exist
- Post-AAJ: 119 DM, 108 ToM, 45 BDI
- 115/119 defense mechanisms and 107/108 ToM entries came from NEW memories (AAJ-added passages)
- **Conclusion:** AAJ pipeline improved the source material, not just extraction aggressiveness

### Key Non-Obvious Findings

**1. The AAJ pipeline's value is in source material, not extraction tuning.** The pre/post comparison proved this empirically. The same extraction pipeline on richer biography text produces richer engrams. The pipeline doesn't need to be more aggressive — it needs better input.

**2. Over-extraction is the right default.** Noisy but classified data (defense mechanisms with types, strengths, and links to memories) is cheaper to filter at import than to re-extract from raw text. Under-extraction requires regeneration; over-extraction requires a threshold.

**3. The richness scorer thresholds may be too generous.** 15/15 RICH everywhere is suspiciously clean. The scorer checks field population (count/percentage) not field quality. A defense mechanism tagged as "intellectualization" with strength 0.8 on a memory about Darwin "arriving at Cambridge and being happy" passes the scorer but isn't genuine. Quality validation needs a separate mechanism — either sampling audits (like we ran) or import-time quality gates.

**4. Philosophical/thematic biography produces different extraction patterns than episodic biography.** Marcus (philosophical) produced the fewest experience memories (91) but the most total memories (806) due to reflection/mood over-generation. Atticus (episodic, rich interpersonal scenes) produced the most experience memories and the largest engram. The chunker and entity synthesis steps behave differently on these passage types. Future pipeline work should handle this — possibly with passage-type classification before extraction.

**5. The corpus coverage boost in the Judge is the mechanism that made the AAJ pipeline work.** Weak dimensions get +0.05 per dimension served (up to +0.15). This pushed 15-20% of findings from DISCRETION to INCLUDE that would otherwise have been skipped. Without the boost, defense mechanisms and ToM gaps would have remained below threshold in several biographies.

**6. Exit codes masked by tee piping.** `cmd 2>&1 | tee log` can report exit code 0 from tee even when the pipeline command fails. Multiple pipeline crashes were reported as "success" by the background task system. The observability spec (#1314) addresses this.

**7. Stale corpus files from prior runs cause merge conflicts.** The pipeline's structural extraction step assumes its own output format. When old corpus files from a different biography version remain, field mismatches cause KeyErrors. The safe pattern: delete manifest.json (and ideally all corpus files) before re-running on a revised biography.

### Specs and Issues Filed

| Artifact | Location |
|----------|----------|
| Observability + recovery spec | `docs/specs/pipeline-quality-overhaul/2026-12-07-pipeline-observability-and-recovery.md` |
| Observability issue | #1314 |
| Interactive Engram Interviews epic | #1316 |
| Integration gap issues | #1317-#1320 |
| New subject issues | #1321-#1326 (Confucius, Wu Zetian, Ban Zhao, Genghis Khan, Marie Curie, Margaret Thatcher) |
| Comparison matrix | `biographies/docs/engram-comparison-matrix.md` (canonical, `issue-1312` branch — not yet on main) |

### Strategic Context

**Python pipeline is a prototype.** Target is 100% Java migration once the pipeline is hardened. The observability spec (#1314) is designed to be language-agnostic — JSON-line events, manifest-as-state-machine, retry/skip/checkpoint patterns all map to Quarkus CDI beans. Memory: `project_pipeline_java_migration.md`.

**Engrams as standalone product.** The user observed that the engram format — structured, queryable, graph-navigable psychological portraits — is novel. No existing tool combines depth (15 cognitive dimensions), structure (graph-queryable), longitudinal trajectories, cross-subject comparability, and evidence linking. The "brain view" graph visualization makes this explorable without the full cognitive engine. This may be a product concept independent of neocortex.

## Immediate Next Steps

1. **Pipeline hardening** (#1314): implement structured progress events and fault recovery BEFORE next extraction batch — user wants this done first
2. **Merge `issue-1312` branch** in canonical to get comparison matrix on main, then rebase slot
3. **New subject authoring** (#1321-#1326): start new session for Confucius, Wu Zetian, Ban Zhao, Genghis Khan, Marie Curie, Margaret Thatcher
4. **Import + test** (#578, #577): import re-extracted engrams into neocortex runtime and run longitudinal tests
5. **Integration gaps** (#1317-#1320): wire biographical drives, trust defaults, conversation-as-observation, contradiction pairs

## References

- `docs/specs/pipeline-quality-overhaul/2026-12-07-pipeline-observability-and-recovery.md` — observability spec
- `docs/specs/pipeline-quality-overhaul/2026-12-06-pipeline-quality-overhaul-design.md` — original overhaul design
- `biographies/docs/biography-authoring.md` — AAJ pipeline specification (§0.7)
- `biographies/docs/engram-comparison-matrix.md` — full corpus comparison matrix (canonical repo, `issue-1312` branch)
- #1294 — this session's issue (re-author biographies)
- #1314 — pipeline observability and fault recovery
- #1316 — epic: Interactive Engram Interviews
