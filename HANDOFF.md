# HANDOFF — casehub-neocortex

## Completed: #1291 — LLM goal dedup + methodology + pipeline hardening

**Status:** All code complete. Branch `issue-577-napoleon-corpus-import`. 327 tests passing.

### What was delivered

| Area | Deliverable |
|------|-------------|
| **Goal dedup** | Cluster-based LLM dedup + semantic sweep in `assemble_corpus.py`. Frida 104→67, Napoleon 120→96, Darwin 126→85 goals. |
| **Methodology split** | `biography-authoring.md` (new) — three-agent pipeline: Author → Adversary → Judge with 9 scored inclusion dimensions. `cognitive-extraction-methodology.md` — added §3.3 goal dedup, §8.1-8.4 assembly/post-assembly docs, calibrated quality gates. |
| **Pipeline hardening** | `llm_utils.py` (new) — shared retry with exponential backoff, robust JSON parsing, ExtractionReport. Applied to all 10 LLM-calling scripts. |
| **New corpora** | Atticus Finch (192 nodes, 82 goals, 376 memories) and Marcus Aurelius (167 nodes, 89 goals, 284 memories). Both ran first-time through pipeline. |
| **Biography rewrites** | All 3 existing biographies expanded to §0 standards. v1 baselines preserved as `biography-v1.md` + `engram-v1.json`. |
| **Adversarial reviews** | Biography gap review (5 bios, 3-7 SHOULD ADD items each). Methodology audit (25 findings, all addressed). Pipeline code audit (10 findings, all addressed). |
| **Docs** | `quickstart.md` — end-to-end guide. `field-registry.yaml` — updated with entity_identity N29. |
| **Blog** | `2026-12-06-mdp01-the-author-doesnt-know-what-they-left-out.md` |

### Done items waiting to land

These items are marked done on their branches, awaiting `work end`:

- #1282 — Methodology audit
- #1158 — Re-extract biographical profiles
- #1289 — Epic: extraction scripts
- #529 — Full pipeline re-run
- #1291 — LLM goal dedup (this session)

### What the next session needs to do

**Option A — Full end-to-end audit then re-author (recommended):**

1. Run `work end` to land all done items first
2. Do a full end-to-end audit of the authoring and extraction methodology in a clean context — read both docs cover to cover, verify consistency, check that every pipeline step is documented
3. Then start #1294 — re-author all 5 biographies through the proper Author → Adversary → Judge pipeline

**Option B — Re-author immediately:**

1. Start #1294 directly — the methodology is documented and the pipeline is hardened
2. For each of the 5 subjects: Author writes + omissions.yaml, Adversary reviews (blind scan → manifest challenge), Judge scores, Author incorporates, second pass
3. Re-run extraction pipeline on each improved biography

### What the next session needs to know

1. **The three-agent authoring pipeline has never been executed.** All 5 biographies were written by single authors. The pipeline exists in `biography-authoring.md` §0.7 but has not been tested end-to-end. The first execution is the test.

2. **Habituation is thin across all 5 biographies.** The adversarial review found this as a cross-corpus blind spot. The corpus coverage matrix in the Judge's input should boost habituation-related content.

3. **The pipeline hardening works.** Both new corpora (Atticus, Marcus) ran through the extraction pipeline first-time with no manual iteration. Retry logic + robust JSON parsing + failure reporting are in all 10 scripts.

4. **Goal dedup has three stages now:** mechanical (JW+Jaccard), cluster-based LLM (connected components → per-cluster judgment), semantic sweep (all goals → LLM for conceptual duplicates). All three run automatically via `--llm-dedup`.

5. **Sub-thought type and edge type normalization** was added to `assemble_corpus.py` — underscores→hyphens for sub-thoughts, non-standard edge types mapped to canonical types.

6. **The assembly script had a None lifecycle date crash** on fictional characters (events without dates). Fixed — `event.get('date') or ''`.

7. **No automated dimensional richness assessment exists.** The coverage gate checks field population (is PAD present?) but not dimensional depth (is the PAD value meaningful and well-grounded?). The blog entry asks "does the engram have thick material across all 15 dimensions?" but nothing in the pipeline answers that question automatically. The adversarial review did it manually. A post-extraction richness scorer — scoring each §0.2 dimension as RICH/ADEQUATE/THIN per engram — should be built as part of the end-to-end audit or the #1294 re-authoring work.

### Queue state

```
- [x] #1291 — LLM goal dedup (S/Med) ← just completed
- [ ] #1292 — arousal compression fix (S/Low) ← next
- [ ] #1293 — trait assignment (S/Low)
- [ ] #578 — Reimport Frida corpus (S/Low)
- [ ] #577 — Convert and import Napoleon corpus (M/Med)
- [ ] #1294 — Re-author all 5 biographies through Author-Adversary-Judge pipeline (L/Med) — NEW
```
