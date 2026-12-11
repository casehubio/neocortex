# HANDOFF — casehub-neocortex

## Last Session (2026-12-11)

### What Was Done

**Three parallel tracks — Franklin commissioning, Darwin gestation, import quality gate.**

| Track | Issue | Branch | Status |
|-------|-------|--------|--------|
| Franklin commissioning | #1350 | `wip/1350-franklin-commissioning` (worktree) | Engram produced (263 nodes, 555 edges, 424 memories). Ready for quality gate + gestation. |
| Darwin gestation test | #1351 | worktree `agent-a58cf2c29279321b5` | 23/23 tests green, lossless roundtrip confirmed, connectome-0.json format defined. |
| Import quality gate | #1352 | `1` (active branch) | Layers B + A implemented. Layer G (gestation findings) not wired. |

#### Import Quality Gate (#1352) — Active Work

Built three-layer quality validation for engram import:

**Layer B (inline):** NodeImportPhase JW duplicate detection (auto-merge ≥0.95, flag ≥0.85), EdgeImportPhase dangling edge reporting (CRITICAL when >10%), MemoryImportPhase text dedup by normalised hash.

**Layer A (post-import):** ImportQualityGate — merge candidates (JW+Jaccard+thin-evidence guard), connectivity gaps, evidence gaps, schema completeness. Wired into EngramImporter after all 11 import phases.

**Darwin calibration:** 130 findings (35 entity ambiguity, 75 evidence gaps, 16 schema gaps, 3 dangling edges, 1 connectivity gap). Gate: WARN. No false CRITICALs. 257/257 tests green.

**Code review fixes:** C1 wrong subject in memory queries (was hardcoded "unknown", now passes resolved subject). C2 false MERGED action on merge candidates (changed to REPORTED since gate doesn't perform merges).

### What Remains on #1352

1. **Layer G wiring** — consolidation phases writing findings to ImportQualityReport
2. **Edge auto-resolve** — dangling edges with unique JW ≥0.9 name match
3. **Goal near-miss re-eval** — engram's goal_dedup.near_misses checked against graph
4. **Dimensional richness check** — richness scorer against imported stores
5. **Extract JaroWinkler** to shared module (I1 from review — currently duplicated)
6. **Re-import Darwin** with complete gate, then gestate on quality-checked state

### Key Decisions

- Conception determines *what the synthetic knows*; gestation determines *what it understands about what it knows*. Gestation refines but cannot generate.
- Import is the first whole-graph cross-reference — the natural place for quality gating.
- Auto-fix above thresholds, report below. Block on CRITICAL, proceed on WARNING.
- Darwin is the calibration subject — 15/15 RICH, most mature engram.

### Key Files

| File | What it is |
|------|-----------|
| `memory-seeding/src/main/java/.../engram/ImportQualityReport.java` | Finding accumulator with PASS/WARN/BLOCK gating |
| `memory-seeding/src/main/java/.../engram/ImportQualityGate.java` | Post-import whole-graph analysis |
| `memory-seeding/src/main/java/.../engram/GapReportGenerator.java` | Findings → gap-report/v1 JSON |
| `memory-seeding/src/main/java/.../engram/FindingCategory.java` | 9-category enum |
| `memory-seeding/src/main/java/.../engram/JaroWinkler.java` | Name similarity (to be extracted to shared module) |
| `docs/specs/2026-12-11-import-quality-gate-design.md` | Full design spec |
| `docs/blog/2026-12-11-mdp03-the-first-whole-graph-view.md` | Diary entry |

### Worktrees

Two worktrees with uncommitted-to-main work:

| Worktree | Branch | Contains |
|----------|--------|----------|
| `.claude/worktrees/agent-a42308191806da63b` | `wip/1350-franklin-commissioning` | Franklin cognitive profile YAML + biography + engram |
| `.claude/worktrees/agent-a58cf2c29279321b5` | Darwin gestation branch | EngramImporter (already on main), DarwinGestationTest, ConnectomeSerializer |
