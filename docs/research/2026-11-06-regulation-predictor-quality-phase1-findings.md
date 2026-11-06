# Regulation Predictor Quality — Phase 1 Findings

**Issue:** #830 — fix: regulation predictor quality
**Date:** 2026-11-06
**Phase:** 1 of 2 (LLM guidance improvement)

## What Changed

Two conditional sections added to `EmotionRegulationGenerationPhase.buildUserMessage()` when the predictor falls through (returns `Optional.empty()`):

1. **Disposition axes injection** — the LLM receives the character's personality context (conflict-mode, social-orient, risk-appetite, autonomy, rule-following) so it can make personality-congruent strategy choices even without a mechanically pinned strategy.

2. **Self-conscious emotion guidance** — when the dominant emotion is SHAME or REMORSE, the LLM receives literature-grounded guidance about temporal containment: contain expression now, reprocess self-evaluation when cognitive resources are available.

## Literature Grounding

- Webb, T. L., Miles, E., & Sheeran, P. (2012). Cognitive change (d+=0.36) is more effective than response modulation (d+=0.16) overall, but suppression of expression specifically (d+=0.32) narrows the gap. For self-evaluative emotions, pure suppression leaves the self-evaluation unaddressed.
- Nathanson, D. L. (1992). Compass of shame: avoidance/distraction is explicitly described as a temporary strategy that "eventually allows the individual to reappraise the situation" — a documented two-stage temporal sequence.
- Yang et al. (2025). Neural evidence (ERP) that avoidant individuals process suppression effectively in early phases (300-500ms) but it decays in later phases (500-800ms), while reappraisal has more sustained effects.

## Predictor Judge Eval Results

### Baseline (#818, 2026-11-05)
- Scored: 5, Skipped: 3, Mean: 4.6
- suppressor-anger → RM: **4** ("CC also viable at moderate intensity")
- reappraiser-anger → CC: **5**
- reappraiser-reproach → CC: **4** ("strict rule-following resists reframing genuine violations")
- anyone-fear → AD: **5**
- reappraiser-shame → CC: **5**

### Phase 1 (2026-11-06)
- Scored: 5, Skipped: 3, Mean: **5.0**
- suppressor-anger → RM: **5** (was 4)
- reappraiser-anger → CC: **5** (held)
- reappraiser-reproach → CC: **5** (was 4)
- anyone-fear → AD: **5** (held)
- reappraiser-shame → CC: **5** (held)

### Improvement
- Two previously stable-4 cases both moved to 5
- No regressions
- suppressor-shame still falls through (predictor logic unchanged)

## Eval Gap: Predictor vs. End-to-End

The current eval (`RegulationPredictorBackTest`) judges the **predictor's** strategy selection, not the **LLM's** response when the predictor falls through. Phase 1's primary improvement (personality-aware LLM guidance for shame) is invisible to this eval because:

1. The predictor still falls through for suppressor-shame → eval skips it
2. The disposition axes and self-conscious guidance are in the LLM user message → only visible in the LLM's response, which the predictor eval doesn't measure

**The 4→5 improvement on suppressor-anger and reappraiser-reproach is likely LLM variance** (judge non-determinism across runs), not caused by the Phase 1 changes. The predictor logic is identical for these cases — the changes only affect fall-through paths.

### What's Needed for Phase 2

An **end-to-end regulation eval** that:
1. Runs the full regulation pipeline (predictor → LLM) for each personality × emotion combination
2. Judges the LLM's chosen strategy (not the predictor's) against the personality profile
3. Includes fall-through cases where the LLM now receives personality context

This would directly measure whether the disposition axes and self-conscious guidance improve the LLM's strategy selection for suppressor+shame.

## Observations for Phase 2 Design

1. **The predictor's binary classification works well for clear cases** — all 5 scored cases are now at 5 (across both runs). The architecture issue is specifically about the fall-through path, not the prediction path.

2. **Continuous weights (CDE approach) should target the fall-through path** — the question is whether continuous weights can turn some current fall-throughs into confident predictions, not whether they improve already-confident predictions.

3. **The LLM needs personality context regardless** — even with continuous weights, some personality × emotion combinations will remain unpredictable. The disposition axes injection should stay as the fallback path.

4. **End-to-end eval is prerequisite for Phase 2** — without measuring the LLM's response quality on fall-through cases, we can't know whether Phase 1's guidance is sufficient or whether mechanical prediction (Phase 2) is needed.
