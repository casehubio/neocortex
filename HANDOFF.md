# HANDOFF — casehub-neocortex

## Last Session

Completed #597 (Habit vs. deliberation: dual-process action selection). Landed on main from branch `issue-597-habit-deliberation-dual-process` (31 commits squashed).

### What was built

A situation-fingerprinted habit reliability system that modulates BehavioralPromptSection rendering between automatic, pull-toward, and deliberative framing. The LLM is the deliberation system — prompt framing modulates how automatic a response feels, and the LLM naturally shifts between habitual and deliberative behavior.

**Key architectural decision:** The arbiter is a prompt-level concern, not a settling-bypass. Regulation CAPS settling always runs (it serves regulation strategy selection and situational personality). Behavioral output comes from the BEHAVIORAL subgraph, not from tick-time settling.

### Changes across two modules

**mindmap-intelligence (BehavioralSynthesisPhase):**
- Persists `situation-fingerprint` property on BEHAVIORAL nodes — the CAPS input activation vector characterising situations that produce each attractor
- EMA-updated with 0.85 retention, per-experience sourcing (each node's fingerprint reflects only the situations matching its dominant-input)
- Added `serializeFingerprint()`, `emaUpdateFingerprint()`, `computeFingerprintVector()` utility methods

**cognition:**
- `HabitConfig` record — enabled (default false), habitThreshold, arousalOnset, arousalWidth, automaticBand, pullBand
- `ArousalContext` record — currentArousal + baselineArousal with delta()
- `HabitReliabilityComputer` — pure static utility: cosine similarity × experience depth × strength × baseline-relative arousal gate
- `AppraisalTickParticipant.freshInputActivations()` — unfaded classification accessor gated on fresh appraisal
- `BehavioralPromptSection` — two-path rendering (habit + tendency), multi-dominant-input query, competition group capping, intra/inter-path deduplication
- `CognitionCore` + `CognitionCoreFactory` — wired HabitConfig, classification/arousal/competition-group accessors

### Test coverage

46 new tests: 19 unit (HabitReliabilityComputer), 3 consolidation (BehavioralSynthesisPhase fingerprint), 5 rendering (BehavioralPromptSection habit path), 22 existing unchanged. Zero regressions.

### Literature basis

Daw, Niv & Dayan (2005) — reliability-weighted arbiter. Wood & Neal (2007) — context-dependent triggering, arousal override. Wood & Rünger (2016) — habit formation = frequency × context stability, outcome insensitivity. Moskovitz et al. (2024) — MDL-C compression.

### Pre-existing test failure

`SituationalDetectorTest.powerAsymmetryAmplifiesHierarchicalEvidence` — from #1065 work, not related to this session.

### .notes/.queue naming issue

The `.notes` worktree had its queue file renamed from `.queue` to `.plan` (commit `6d94ef4cf` "revert incomplete rename"). `queue_io.py` looks for `.plan` first (correct), but `plan_manager.py mark_done` looks for `.queue` directly (broken). Fixed with a `.queue → .plan` symlink in `.notes/`. This is a workaround, not a proper fix.

## Queued Follow-up (7 issues)

The habit system is feature-gated (HabitConfig.enabled = false). These issues bring it to production readiness:

| Order | Issue | Scale | Complexity | Blocked by |
|---|---|---|---|---|
| 1 | #1264 Wire HabitConfig into CognitivePipelineBuilder | XS | Low | — |
| 2 | #1266 EmergentLint validation of habit prompt framing | XS | Low | — |
| 3 | #1268 Add habit config to pipeline defaults | XS | Low | — |
| 4 | #1265 Full-pipeline integration test | S | Med | — |
| 5 | #1263 Longitudinal tests for habit dynamics | M | Med | #1264 |
| 6 | #1267 Empirical validation of fingerprint limitations | M | High | #1263 |
| 7 | #1269 Per-agent habit config via cognitive profiles | S | Med | #1263 |

**Critical path:** #1264 → #1263 → #1267. The system should not be enabled without longitudinal validation (#1263).

**Quick batch:** #1264 + #1266 + #1268 are all XS/Low — a single session could do all three.

## References

- `docs/specs/issue-597-habit-deliberation-dual-process/2026-11-30-habit-deliberation-dual-process-design.md` — full design spec
- `specs/issue-597-habit-deliberation-dual-process/decisions.md` — D1-D8 design decisions with exploration
- `docs/plans/2026-11-30-habit-deliberation-dual-process.md` — implementation plan
- `docs/blog/2026-11-30-the-query-knows-what-it-wants.md` — diary entry
- `docs/research/2026-11-28-cognitive-model-rationale.md` §4.5 — existing classification cache as engineering, not psychological
