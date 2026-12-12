# HANDOFF — casehub-neocortex

## Last Session

Fixed #1366 (DarwinGestationTest contradiction gate failure) and designed #1363 (Java generation pipeline).

### #1366 — Contradiction gate fix (done, on branch)

Two root causes:
1. `ContradictionResolutionPhase` skipped confidence-based fallback when no LLM was available — singleton contradictions that subsumption couldn't resolve were left unresolved
2. Quality gate counted ALL multi-target edge types as contradictions — multi-valued relationships (influenced-by, associated-with) combining on merged nodes is expected behaviour, not a quality problem

Fix: added `else` branch for confidence fallback in the phase, narrowed gate to singleton-cardinality types only. Test references `ContradictionResolutionPhase.SINGLETON_CARDINALITY_TYPES` directly (made public). Result: singleton contradictions 1→1 (stable), total 123→547 (expected from more merges).

Branch: `issue-1366-contradiction-gate-fix` — 4 commits, all tests pass (298 across both affected modules).

### #1363 — Java generation pipeline (spec + plan done, implementation pending)

Designed the two-pass Java pipeline replacing the removed Python extraction:
- **Pass 1 (generation):** per-passage incremental trie scanning → `PassageEntityAnnotator` (trie + JW candidates + co-occurrence) → `MindMapExtractor.parse(AnnotatedPassage)` LLM disambiguation → direct store writes → trie rebuild
- **Pass 2 (gestation):** `RetokenisationPhase` + all consolidation phases via `InceptionConsolidationFactory`

Key decisions: direct-to-store (no engram JSON), new `generation-pipeline` module, plain Java constructor injection, structured passage list input, enrichment inline in Pass 1, `AnnotatedPassage` types in mindmap-api to avoid circular dep.

Spec: `docs/specs/issue-1363-java-generation-pipeline/2026-12-12-java-generation-pipeline-design.md`
Plan: `wsp-casehub-neocortex/plans/2026-12-12-java-generation-pipeline.md` (5 tasks, 4 batches)

## Immediate Next Step

Implement #1363 Batch 1: module scaffold + value types + `PassageEntityAnnotator`. The plan has full code for each step.

## Queue State

Active: #1363 (Java generation pipeline — implementation). Done waiting to land: #1366 (contradiction gate fix).

## References

- `ContradictionResolutionPhase.java:126-133` — confidence fallback change
- `DarwinGestationTest.java:488-492` — singleton-only gate assertion
- `docs/specs/issue-1363-java-generation-pipeline/` — generation pipeline spec
- `wsp-casehub-neocortex/plans/2026-12-12-java-generation-pipeline.md` — implementation plan
- `wsp-casehub-neocortex/specs/issue-1363-java-generation-pipeline/decisions.md` — 6 design decisions
