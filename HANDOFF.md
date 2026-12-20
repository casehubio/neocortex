# HANDOFF — casehub-neocortex

## Last Session

Completed #1402 (BioML duplicate detection), #1403 (SeedRestructurePhase), and #1380 (pipeline fitness audit). All landed. Three follow-up issues filed (#1406, #1407, #1408) and queued.

### #1402 — BioML duplicate detection (landed)

LlmMergeReviewer SPI (merge/keep decisions), BiomlMerger (mechanical merge for all four block types with D11 supersession anchors), document-level applyMerges (walks nested period tree), dedup orchestration (deduplicate + deduplicateDocument), targeted fix pre-filter for D16 (checkEventDuplicate). 57 tests total.

### #1403 — SeedRestructurePhase (landed)

Pipeline phase between per-scope generation and Cycle 1. Schema-validates fragments, parses them, assembles into single document (same-ID entities/periods/cognitives/themes merged mechanically), then runs BiomlDuplicateDetector for semantic dedup. 17 tests.

### #1380 — Pipeline fitness audit (landed)

Fixed @Priority(50) cross-module collision (QualityInspectionPhase → 51), @Priority(12) collision (RetokenisationPhase → 11), and partial staleness in ConcernApplicationPhase (allMatch → filter to live entities + warning log). Removed dead `blockTypePrefix` method from BiomlMerger.

### Filed follow-up issues

- #1408 — Renumber consolidation @Priority values (S/Low) — 4 remaining collisions in packed ranges
- #1406 — Add progress reporting to 12 silent phases (M/Med) — ExperienceConsolidation, BehavioralSynthesis, GoalRecognition, MergeDetection are heaviest
- #1407 — Add missing phases to DarwinGestationTest (M/Med) — 11 mindmap-intelligence phases lack factory methods and test coverage; depends on #1406

## Published

- neocortex canonical: 32 commits published to origin (rebased onto origin/main, resolved pom.xml and INDEX.md conflicts)
- work canonical: 1 commit published

## Immediate Next Step

#1381 — Rename CognitiveWorld to Psyche. In progress — code and docs renamed, build and tests pass.

## References

- `docs/specs/issue-1391-bioml/2026-12-15-bioml-design.md` — BioML format spec
- `generation-pipeline/src/main/java/io/casehub/neocortex/generation/bioml/` — all BioML source
- `docs/blog/2026-12-17-mdp04-same-event-different-scope.md` — diary entry for #1402
