# Decisions — CBR Outcome Feedback to Habit System

## D1: Pathway selection

**Choice:** Both pathways — formation speed modulation + arousal threshold modulation

**Alternatives:**
- Formation speed only — leaves established habits unaffected in deteriorating contexts
- Arousal threshold only — doesn't slow formation in unstable environments

**Rationale:** Spike test (`OutcomeFeedbackSpikeTest`) validated that each pathway alone has a gap the other fills. Formation speed operates at consolidation time (Daw, Niv & Dayan 2005 — striatal learning rate modulation in volatile environments). Arousal threshold operates at render time (Botvinick, Braver, Barch & Carter 2001 — anterior cingulate conflict monitoring shifts control allocation). Together they produce a smooth gradient from automatic (stable context) to pull-toward/tendency (volatile context). The compound effect is proportional, not cliff-like.

Spike also eliminated EMA retention modulation (0.38% difference after 25 passes — converges to same asymptote regardless). Boosted-strength scaling is the validated formation speed mechanism.

**Trade-offs:** Two integration points instead of one. Compound effect in bad-outcome contexts, but spike data shows smooth curve. Both read the same `context-outcome-ema` property, so the marginal cost is low.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — 7 tests validating all curves
- `BehavioralSynthesisPhase.java:412-508` — createOrStrengthenAttractor (formation integration point)
- `BehavioralPromptSection.java:96-172` — renderHabitPath (arousal integration point)
- `HabitReliabilityComputer.java:42-53` — compute() (arousal gate formula)
- Daw, Niv & Dayan (2005) — model-based/model-free arbitration
- Botvinick, Braver, Barch & Carter (2001) — ACC conflict monitoring

**Exploration:** deep-analysis (spike test)
**Status:** captured

## D2: Modulation curve

**Choice:** Linear scaling for both pathways

**Alternatives:**
- Asymmetric (bad outcomes stronger than good) — the asymmetry already emerges from the two-pathway compound effect; encoding it in the formula would double-count
- Threshold (sharp cutoff) — unnatural for a gradual stability-detection phenomenon

**Rationale:** Linear scaling is what the spike validated. `cautionFloor` directly controls the worst-case ratio (formation: `modulatedStrength = boostedStrength × (cautionFloor + outcomeEma × (1 - cautionFloor))`; arousal: `effectiveOnset = arousalOnset - (1 - outcomeEma) × maxOnsetReduction`). The combined effect already produces effective asymmetry: bad outcomes compound both pathways while good outcomes leave both unchanged. Simple, transparent, no hidden non-linearities.

**Trade-offs:** A pure linear curve means mid-range outcome quality (ema ~0.5) produces mid-range effects. No bias toward caution or optimism at the midpoint. This is a defensible neutral default.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — cautionFloorSweep and combinedEffect tests
- Spike combined table: smooth gradient 0.9→0.45 strength, 0.9→0.45 reliability

**Exploration:** quick
**Status:** captured

## D3: Scope

**Choice:** Per-dominant-input per-agent

**Alternatives:**
- Per-attractor — loses the context-level signal; a good attractor in a bad context would crystallize at full speed
- Per-agent (global) — too coarse; blends unrelated contexts

**Rationale:** The CBR outcome is per-settling-result, which is per-partition (per-dominant-input per consolidation pass). The successRate measures how well CAPS settles in this context, not how good a specific attractor is. "Outcomes in physical_threat contexts are poor" is a context-level judgment. The `context-outcome-ema` property is stored on each BEHAVIORAL node and naturally scoped by the node's existing `dominant-input` + `agent-id` property keys. All attractors sharing the same dominant input and agent receive the same outcome update per pass.

**Trade-offs:** Two attractors from different dominant inputs in the same batch get independent outcome signals, even though they share a settling result. This is correct — each partition settles independently in the classification-aware batching (#1277).

**Sources:**
- `BehavioralSynthesisPhase.java:276-281` — byDominant partitioning
- `BehavioralSynthesisPhase.java:306` — settle per partition
- Issue #1277 — classification-aware batching

**Exploration:** quick
**Depends on:** D1 (both pathways use same scope)
**Status:** captured

## D4: Config parameters and defaults

**Choice:** Four parameters, all design choices:

| Parameter | Default | Rationale |
|-----------|---------|-----------|
| `outcomeEmaRetention` | 0.8 | Converges at same timescale as habit formation (habitThreshold=10); all-bad reaches ~0.12 by pass 20 |
| `cautionFloor` | 0.5 | Bad outcomes cap strength at 50% of good; sweep showed 0.3 too aggressive, 0.7 too subtle |
| `maxOnsetReduction` | 0.15 | Halves the arousal delta needed for deliberation; onset drops from 0.3 to 0.15 at worst |
| `outcome-feedback.enabled` | false | Opt-in, consistent with other cognitive features |

**Alternatives:**
- Higher outcomeEmaRetention (0.9) — slower convergence, takes ~30 passes to stabilise; too slow for the feedback to matter during formation
- Lower cautionFloor (0.3) — 70% strength reduction at worst; risks suppressing formation so much that habits never crystallise in moderately unstable contexts
- Larger maxOnsetReduction (0.25) — onset drops to 0.05 at worst, making almost any arousal suppress habits; too aggressive

**Rationale:** All values calibrated from spike test data (`OutcomeFeedbackSpikeTest`). The toggle gates both pathways — when disabled, no `context-outcome-ema` properties are written and both modulations are no-ops. The formation-speed toggle is on `BehavioralSynthesisConfig`; the arousal-threshold pathway is gated by `HabitConfig.enabled` (already exists) AND the presence of `context-outcome-ema` on the node (no property = no modulation = backward compatible).

**Trade-offs:** Four parameters is more surface area than two. But each parameter controls one clear dimension and all have defensible defaults. The toggle is coarse (both pathways or neither) — per-pathway toggles could be added later if needed.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — cautionFloorSweep, outcomeEmaConvergence
- `BehavioralSynthesisConfig.java` — existing config pattern
- `HabitConfig.java` — existing toggle pattern

**Exploration:** quick
**Depends on:** D1, D2
**Status:** captured
