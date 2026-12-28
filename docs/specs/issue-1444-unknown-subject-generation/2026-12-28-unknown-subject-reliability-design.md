# OQ3: Generation Reliability for Unknown Subjects

**Issue:** #1444 | **Date:** 2026-12-28 | **Origin:** #1414 audit, open question OQ3

## Question

Does the biographical pipeline produce comparable psychological richness for
subjects where LLM parametric recall is thin?

## Background

When #1444 was filed, only Darwin and Franklin had been run through the pipeline.
The concern was that the pipeline might produce structurally thinner engrams for
lesser-known subjects — fewer cognitive entries, more generic content, or missing
dimensions.

Since then, 15 subjects have been run, spanning a wide range of LLM familiarity.
Ban Zhao (a Han Dynasty scholar most people haven't heard of) scores 15/15 RICH —
better than Darwin (12R/2A/1T). This suggests the pipeline is robust, but the
RICH/ADEQUATE/THIN grading is coarse. Two subjects can both score RICH on a
dimension while having very different depth and specificity underneath.

This investigation validates whether the existing data holds up under scrutiny and
traces where the pipeline compensates for thin parametric recall.

## Familiarity Tiers

Subjects grouped by estimated LLM parametric depth:

| Tier | Subjects |
|------|----------|
| **High** | Darwin, Napoleon, Marie Curie, Margaret Thatcher, Frida Kahlo |
| **Medium** | Confucius, Frederick Douglass, Marcus Aurelius, Genghis Khan |
| **Low** | Ban Zhao, Wu Zetian |
| **Fictional** | Atticus Finch, Hermione Granger, Jean-Luc Picard |

Fictional subjects are a separate category: LLMs know them deeply (massive
training data) but from fiction, which is structurally different from historical
biographical knowledge. The pipeline processes them identically, but their
"ground truth" is authored narrative, not historical record.

## Design

### Phase 1: Quantitative Funnel Comparison

A reusable script extracts stage-by-stage metrics from each subject's pipeline
intermediates and final engram:

| Stage | Metrics |
|-------|---------|
| Authoring | Biography word count, passage count |
| Extraction | Entity count, edge count, raw memory count (from corpus/) |
| Enrichment | Memories with PAD, OCC type diversity, CAPS input count, drive axes, goal count, relationship count |
| Assembly | Final node count, edge count, memory count |
| Richness | Per-dimension evidence counts and coverage percentages (not just grade) |

Output: a comparison matrix — one row per subject, columns per metric, subjects
grouped by tier. The matrix reveals whether lower-tier subjects show systematic
drop-offs at any stage.

**What to look for:**

- **Funnel narrowing:** Does the Low tier start with fewer entities at extraction
  and compound the gap through enrichment?
- **Suspicious uniformity:** If all tiers show identical counts on a dimension,
  the pipeline may be producing formulaic output rather than subject-specific
  content.
- **Compensation signals:** A tier that starts thin at extraction but catches up
  at enrichment suggests the LLM enrichment steps compensate for thin source
  material.

### Phase 2: Qualitative Subject-Swap Test

Targeted by Phase 1 findings. For dimensions where the quantitative pass shows
either the smallest gap or suspicious uniformity across tiers:

1. Sample 10 memories per tier from those dimensions
2. For each memory, apply the swap test: "Could this memory belong to a different
   subject without changing the text?"
3. Count the **generic ratio** per tier: memories that pass the swap test (could
   belong to anyone) divided by total sampled

A higher generic ratio in Low-tier subjects indicates the pipeline produces
*structurally correct* but *content-generic* output when parametric recall is
thin. This is the bottleneck signal.

**Sampling strategy:**

- Sample from the dimensions Phase 1 identifies as suspicious
- 10 memories per tier total (not per subject) — spread across subjects within
  the tier to avoid subject-specific bias
- Include at least one High-tier and one Low-tier subject per sampled dimension
- If Phase 1 shows no suspicious dimensions, sample broadly (2 memories per
  dimension, 3 dimensions) to confirm

### Deliverables

1. **Cross-subject comparison script** — reusable Python, reads corpus/ and
   engram.json per subject, outputs the comparison matrix as JSON
2. **Comparison matrix** — the quantitative output, committed as
   `biographies/cross-subject-comparison.json`
3. **Subject-swap analysis** — qualitative findings document with per-tier
   generic ratios
4. **Bottleneck report** — which pipeline stage, if any, degrades with thin
   parametric recall, and how the pipeline compensates
5. **Updated richness-matrix.json** — extended to include all 15 subjects (the
   current matrix only covers 5)

### Non-Goals

- No new pipeline runs. All 15 subjects have existing engrams.
- No new subjects. The existing corpus covers the familiarity spectrum.
- No pipeline changes. This is measurement, not remediation. If bottlenecks are
  found, fixes are separate issues.

## Acceptance Criteria Mapping

| Original AC | How addressed |
|-------------|---------------|
| Subject less well-known than Darwin selected | Ban Zhao and Wu Zetian already exist |
| Pipeline run on the subject | Already run; this issue analyses existing output |
| Output evaluated for top-level cognitive entries | Phase 1 quantitative + Phase 2 qualitative |
| Comparison against Darwin for richness metrics | Phase 1 comparison matrix |
| If thin: document bottleneck stage | Phase 2 + bottleneck report |

## References

- biographies/richness-matrix.json — current richness matrix (5 subjects)
- biographies/ban-zhao/richness-report.json — Low-tier subject scoring 15/15 RICH
- biographies/scripts/dimensional_richness.py — existing richness scorer
- biographies/docs/quickstart.md — pipeline stage documentation
- docs/specs/issue-1443-extraction-bet-comparison/comparison-framework.md — OQ2 comparison methodology
- #1414 — pipeline design audit (origin)
- #1432 — parent epic
