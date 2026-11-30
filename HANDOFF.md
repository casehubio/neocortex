# HANDOFF — casehub-neocortex

## Last Session

Completed the XS/Low quick batch from #597 follow-ups: three issues across two stacked branches.

### #1264 — Wire HabitConfig into CognitivePipelineBuilder (branch: issue-1264-habit-config-builder)

- Added `habitConfig()` accessor to `CognitionCore`
- Added `habitConfig` field + builder method to `CognitivePipelineBuilder`, wired in `build()`
- Updated `LongRunPipeline.Options` record with nullable `HabitConfig` field (null = defaults)
- Fixed all callers: `S09Replay`, `Options.all()`, backward-compatible 4-arg constructor
- 2 new tests in `CognitivePipelineBuilderTest`

### #1266 — EmergentLint validation of habit prompt framing (no code changes)

- Verified `PromptFramingTest.noStringLiteralInThePromptSourcesInstructs` already covers all three habit framing strings from BehavioralPromptSection
- All pass at FAIL lint level. Closed as verified.

### #1268 — Add habit config to pipeline defaults (branch: issue-1266-emergent-lint-habit, stacked)

- Added 40-line `casehub.cognition.habit.*` section to `cognitive-pipeline-defaults.properties`
- All 6 parameters documented with defaults, ranges, design-choice annotations, literature references

### Pre-existing test failure

`SituationalDetectorTest.powerAsymmetryAmplifiesHierarchicalEvidence` — from #1065 work, not related to this session.

## Queued Follow-up (4 remaining issues from #597)

| Order | Issue | Scale | Complexity | Blocked by |
|---|---|---|---|---|
| 1 | #1265 Full-pipeline integration test | S | Med | — |
| 2 | #1263 Longitudinal tests for habit dynamics | M | Med | #1264 (now done) |
| 3 | #1267 Empirical validation of fingerprint limitations | M | High | #1263 |
| 4 | #1269 Per-agent habit config via cognitive profiles | S | Med | #1263 |

**Critical path:** #1263 → #1267. The habit system should not be enabled without longitudinal validation (#1263).

## References

- `docs/specs/issue-597-habit-deliberation-dual-process/2026-11-30-habit-deliberation-dual-process-design.md` — full design spec
- `docs/research/2026-11-28-cognitive-model-rationale.md` §4.5 — classification cache rationale
