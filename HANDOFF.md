# HANDOFF — casehub-neocortex

## Epic: #1276 — Pre-extraction quality gate

**Status:** 4 of 5 original children complete. 3 items remain in queue before the final re-run (#529).

### Completed this session

| Issue | Title | Outcome |
|---|---|---|
| #572 | Interruption action tendency — taxonomy clarification | Prompt clarified with trigger-based decision guide. 0/3 → 2-3/3 correct classification. Gap coverage adjusted (INTERRUPTION + INDIFFERENCE marked rare). Landed c6879cc. |
| #824 | OCC emotion vocabulary enrichment — evaluate finer-grained types | Five-test evaluation across 605 memories. Only disgust (14, 2.3%) passes all tests but marginal impact. No vocabulary changes. Research doc §8 updated. |
| #543 | Affinity profile YAML | Removed from epic — independent of re-run. Needs own epic for the full affinity system (YAML + types + derivation + extraction). |
| #514 | Corpus import coverage gate | Already substantially complete: 90-field registry, Python gate integrated into assemble_corpus.py, justification file exists. Only Java importer gate missing (post-extraction, doesn't block re-run). |

### Remaining queue (next session)

| # | Issue | Title | Scale | Notes |
|---|---|---|---|---|
| 1 | #1278 | Fix interest→hope normalisation | XS/Low | Python normalises `interest → hope` but Java has INTEREST as canonical with its own PAD + CAPS. 168 occurrences losing distinction. One-line fix in assemble_corpus.py + enrich_cognitive.py. |
| 2 | #499 | Behavioural template extraction | L/Med | New extraction tier: formative schemas, relational templates, appraisal biases, drive narratives, distortion tendencies. Schema-level patterns from raw memories. Must exist before re-run or requires another re-run. |
| 3 | #1158 | Re-extract with situational personality | S/Low | Run task — `extract_personality.py` already supports 3rd parallel LLM call for per-mode AMPD facet deltas. Just needs re-running against existing subjects. |

### After queue drains

- #529 — Full pipeline re-run with 85-field coverage verification (the single re-run)
- #577 — Convert and import Napoleon corpus
- #578 — Reimport Frida corpus

### Key findings

**Interruption taxonomy (#572):** Frijda's INTERRUPTION means "boredom-driven disengagement from one's own activity" — NOT "interrupting others." The 0% count in biographical material is expected (biographies narrate significant events, not moments of monotony). The extraction prompt now has a trigger-based decision guide that enables correct classification when it does occur.

**OCC vocabulary (#824):** Evaluated 7 candidates against 5 tests (placement, behavioural, PAD, frequency, pipeline cost). Interest (168) is a drive not an emotion. Surprise (11) is attentional not appraisal. Disgust (14) is the closest real candidate but 2.3% frequency doesn't justify the pipeline cost yet. Revisit after 3+ corpora.

**Interest mapping discrepancy:** Java enum has INTEREST as the 23rd type (Silvia 2006 extension) with PAD (0.3, 0.4, -0.1) and CAPS mapping BAS+REINFORCEMENT. Python `OCC_NORMALISATION` maps `interest → hope`, collapsing the most frequent non-canonical type (168 occurrences). Filed as #1278.

**Phase 2b status:** Already run on both corpora. Frida has 23 entity enrichments (drives, CAPS, goals, attractors, relationships). Not a gap.

### Artifacts

- Blog: `docs/blog/2026-12-02-mdp02-what-the-extraction-pipeline-cant-see.md`
- Research: `docs/research/2026-09-28-occ-emotion-appraisal-architecture.md` §8 (vocabulary evaluation)
- Tests: `biographies/tests/test_interruption_taxonomy.py` (11 tests: 8 deterministic + 3 LLM)
- Prompt: `biographies/scripts/enrich_cognitive.py` §4 action tendency disambiguation
- Coverage: `biographies/scripts/assemble_corpus.py` RARE_ACTION_TENDENCIES set
