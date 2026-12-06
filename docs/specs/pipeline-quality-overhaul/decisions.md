# Pipeline Quality Overhaul — Decisions

## D1: Approach — bottom-up (measure first)

**Choice:** Build richness scorer → baseline all 5 engrams → use evidence to target extraction fixes → improve authoring methodology → close feedback loop
**Alternatives:**
- Top-down (methodology first) — reason about what should be right, then verify. Risk: fixing the wrong things without evidence.
- Parallel (measure + methodology simultaneously) — faster but needs careful coordination to avoid rework.
**Rationale:** You can't fix what you can't measure. Zero habituation trajectories across all 5 corpora was discovered through data, not design review. Measurement evidence targets fixes where they matter most.
**Trade-offs:** Sequential phases mean authoring improvements come last — the scorer and extraction fixes must be done before we can measure whether authoring changes help.
**Sources:** Engram analysis showing 0 habituation trajectories, 0 beliefs, 0 expectation violations across all 5 corpora
**Exploration:** quick
**Status:** captured

## D2: Scope — comprehensive overhaul

**Choice:** Full quality sweep across authoring methodology, extraction pipeline, and measurement — all three layers treated as one system
**Alternatives:**
- Fix and measure only — essential improvements, ~3-4 issues
- Fix, measure, and validate end-to-end — same plus dry-run, ~5-6 issues
**Rationale:** Zero habituation trajectories, zero beliefs/expectations in engrams (despite extraction), 0-3 ToM memories, 2-21 defense mechanism mentions — the gaps span all three layers. Partial fixes leave systematic blind spots.
**Trade-offs:** Larger scope (8+ issues) delays #1294 (re-authoring all 5 biographies). But #1294 without this overhaul produces engrams with the same quality gaps.
**Sources:** Cross-corpus measurement of all 15 dimensions
**Exploration:** quick
**Status:** captured

## D3: Cross-memory synthesis — new script

**Choice:** Dedicated `synthesize_trajectories.py` between enrichment and assembly
**Alternatives:**
- Extend assemble_corpus.py — keeps script count down but assembly already does goal dedup + normalization + entity synthesis
- Extend llm_gap_sweep.py — more flexible but slower and less deterministic
**Rationale:** Clean architectural separation: enrichment = per-memory, synthesis = cross-memory, assembly = corpus construction. Each step has one job.
**Trade-offs:** One more script in the pipeline chain; run_pipeline.sh must be updated.
**Sources:** Pipeline architecture analysis showing no cross-memory analysis step exists
**Exploration:** quick
**Status:** captured

## D4: Missing dimensions — all 4 as structured extraction fields

**Choice:** Add defense mechanisms, moral reasoning, theory of mind, and cultural context as structured extraction fields in `enrich_cognitive.py`
**Alternatives:**
- Add 2-3 priority ones only (defense mechanisms + ToM) — moral reasoning and cultural context partially covered by existing fields
**Rationale:** Every §0.2 dimension becomes a structured extraction target. Richness scorer works uniformly across all 15. Marginal cost in an existing 18-field prompt. The LLM already reads every memory — 4 more fields in the same pass.
**Trade-offs:** Enrichment prompt grows from 18 to 22 sections. Risk of attention dilution — more fields per prompt may reduce quality on each. Mitigated by "omit if none present" instructions.
**Sources:** Cross-corpus analysis: ToM 0-3 memories, defense mechanisms 2-21, moral reasoning 1-187 (wildly inconsistent), cultural context 6-21
**Exploration:** quick
**Status:** captured

## D5: No keyword matching for richness scorer

**Choice:** All 15 dimensions measured via structured extraction fields. No keyword/NLP detection. NLP verification parked as #1297.
**Alternatives:**
- Keyword matching for text-embedded dimensions — fast but unreliable per prior experience
- Hybrid (keywords for THIN, LLM for ADEQUATE/RICH) — accurate but adds complexity
**Rationale:** Keywords cause more harm than help (user experience across platform). Biographical prose has too much variation for keyword matching to be reliable. The LLM enrichment pass is already the detection mechanism — making all dimensions structured fields is the right fix. NLI verification (checking LLM output against source text) is a separate concern, parked as #1297 for later.
**Trade-offs:** Richness scorer can only measure dimensions that have structured extraction — but after D4, all 15 do.
**Sources:** platform#1052 (NLP normalisation engine), user feedback on keyword matching
**Exploration:** deep-analysis
**Status:** captured

## D6: Assembly whitelist bug — fix and re-run

**Choice:** Fix the whitelist omission in `assemble_corpus.py:1471-1477` to carry through belief_extraction, expectation_violation, belief_entrenchment, caps_training_labels. Re-run assembly on all 5 corpora.
**Alternatives:** None — this is a bug, not a design choice.
**Rationale:** 123/126 memories have beliefs extracted, 90/126 have expectation violations, 101/126 have belief entrenchment — all silently dropped by assembly. Three structured dimensions lost.
**Trade-offs:** None — pure recovery of existing data.
**Sources:** Enriched intermediate analysis vs engram analysis showing zero values for these fields
**Exploration:** quick
**Status:** captured
