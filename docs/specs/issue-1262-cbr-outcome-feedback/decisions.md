# Decisions — CBR Outcome Feedback to Habit System

## D1: Pathway selection

**Choice:** Both pathways — formation speed modulation + arousal threshold modulation

**Alternatives:**
- Formation speed only — leaves established habits unaffected in deteriorating contexts
- Arousal threshold only — doesn't slow formation in unstable environments

**Rationale:** Spike test (`OutcomeFeedbackSpikeTest`) validated that each pathway alone has a gap the other fills. Formation speed operates at consolidation time — modulating the reinforcement signal for ALL attractors sharing the dominant-input context, both new and existing. This is intentional: the reinforcement signal should reflect outcome quality regardless of attractor maturity. An established attractor in a consistently bad-outcome context receives weaker incoming reinforcement through the modulated `boostedStrength`, but its stored strength is preserved through EMA retention. This modulates the RATE of reinforcement, not the stored reliability — `HabitReliabilityComputer` does not directly use `context-outcome-ema` (Pearce & Hall 1980 — associability as learning rate modulation by prediction error). Arousal threshold operates at render time (Botvinick, Braver, Barch & Carter 2001 — anterior cingulate conflict monitoring shifts control allocation). Together they produce a smooth gradient from automatic (stable context) to pull-toward/tendency (volatile context). The compound effect is proportional, not cliff-like. The dual-pathway architecture reflects the model-based/model-free arbitration framework (Daw, Niv & Dayan 2005).

Spike also eliminated EMA retention modulation (0.38% difference after 25 passes — converges to same asymptote regardless). Boosted-strength scaling is the validated formation speed mechanism.

**Trade-offs:** Two integration points instead of one. Compound effect in bad-outcome contexts, but spike data shows smooth curve. Both read the same `context-outcome-ema` property, so the marginal cost is low.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — 7 tests validating all curves
- `BehavioralSynthesisPhase.java:412-508` — createOrStrengthenAttractor (formation integration point)
- `BehavioralPromptSection.java:96-172` — renderHabitPath (arousal integration point)
- `HabitReliabilityComputer.java:42-53` — compute() (arousal gate formula)
- Daw, Niv & Dayan (2005) — model-based/model-free arbitration (dual-pathway architecture)
- Botvinick, Braver, Barch & Carter (2001) — ACC conflict monitoring
- Pearce & Hall (1980) — associability as learning rate modulation by prediction error (formation speed pathway)

**Exploration:** deep-analysis (spike test)
**Status:** captured

## D2: Modulation curve

**Choice:** Linear scaling for both pathways

**Alternatives:**
- Concave (e.g., `sqrt(outcomeEma)`) — recovers faster from moderate bad outcomes, consistent with habit inertia (Wood & Rünger 2016). However, during FORMATION (not maintenance), proportional response to outcome quality is appropriate — the system is still learning whether this context produces good outcomes. Making the curve optimistic at the midpoint delays the system's response to genuinely deteriorating contexts. Habit inertia is relevant for established habits; during formation, the system should be outcome-sensitive, not outcome-resistant. The EMA retention (0.8) already provides temporal inertia against single-pass noise.
- Threshold (sharp cutoff) — unnatural for a gradual stability-detection phenomenon
- Separate curves per pathway — formation linear (Rescorla-Wagner), arousal steeper-than-linear. Unnecessary: the arousal pathway already operates through the nonlinear `smoothstep` gate in `HabitReliabilityComputer.compute()`. The onset modulation shifts WHERE the nonlinear transition occurs; the transition itself is already nonlinear. Adding a second nonlinearity in the scaling curve would compound with the smoothstep and make the arousal response harder to reason about.

**Rationale:** Linear scaling is what the spike validated. `cautionFloor` directly controls the worst-case ratio (formation: `modulatedStrength = boostedStrength × (cautionFloor + outcomeEma × (1 - cautionFloor))`; arousal: `effectiveOnset = arousalOnset - (1 - outcomeEma) × maxOnsetReduction`). Proportional response during formation is appropriate: the system is learning whether this context produces good outcomes, and outcome quality should map directly to formation speed without optimistic or pessimistic bias. The EMA retention (0.8) provides temporal inertia against noise — single bad passes barely move the EMA. The cautionFloor (0.5) ensures even worst-case contexts retain 50% reinforcement, preventing total formation suppression.

**Trade-offs:** A pure linear curve means mid-range outcome quality (ema ~0.5) produces mid-range effects. No bias toward caution or optimism at the midpoint. This is a defensible neutral default — the system responds proportionally to evidence without encoding a prior about whether contexts are likely good or bad.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — cautionFloorSweep and combinedEffect tests
- Spike combined table: smooth gradient 0.9→0.45 strength, 0.9→0.45 reliability
- `HabitReliabilityComputer.java:42-53` — smoothstep gate providing built-in nonlinearity for the arousal pathway

**Exploration:** quick
**Status:** captured

## D3: Scope

**Choice:** Per-dominant-input per-agent

**Alternatives:**
- Per-attractor — loses the context-level signal; a good attractor in a bad context would crystallize at full speed
- Per-agent (global) — too coarse; blends unrelated contexts

**Rationale:** The CBR outcome is per-settling-result, which is per-partition (per-dominant-input per consolidation pass). The successRate measures how well CAPS settles in this context, not how good a specific attractor is. "Outcomes in physical_threat contexts are poor" is a context-level judgment. The `context-outcome-ema` property is stored on each BEHAVIORAL node and naturally scoped by the node's existing `dominant-input` + `agent-id` property keys. All attractors sharing the same dominant input and agent receive the same outcome update per pass.

When CAPS oscillates between competing attractors (e.g., fight vs. freeze under `physical_threat`), the oscillation reflects CONTEXTUAL instability — the network cannot cleanly resolve the competing responses. The winning attractor receives the same context-level outcome signal as the losing one. This is correct: oscillation indicates the context is volatile, and slowing formation in volatile contexts is the design intent regardless of which attractor is currently dominant. The winning attractor's existing strength is preserved through EMA retention; only incoming reinforcement is discounted.

**Trade-offs:** Two attractors from different dominant inputs in the same batch get independent outcome signals, even though they share a settling result. This is correct — each partition settles independently in the classification-aware batching (#1277). Cross-context transfer (stimulus generalization — bad experiences in one context affecting related contexts) is intentionally excluded. This is architecturally consistent with the per-partition settling model and is a known simplification; cross-context generalization could be added as a future extension if empirically needed.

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

**Rationale:** All values calibrated from spike test data (`OutcomeFeedbackSpikeTest`). The toggle gates both pathways — when disabled, no `context-outcome-ema` properties are written and both modulations are no-ops. Parameter placement: `outcomeEmaRetention` and `cautionFloor` live on `BehavioralSynthesisConfig` (consolidation-time formation parameters). `maxOnsetReduction` lives on `HabitConfig` (render-time arousal parameter). The toggle `outcome-feedback.enabled` lives on `BehavioralSynthesisConfig` as the feature starts at consolidation time — when disabled, no EMA properties are written, and the arousal pathway naturally no-ops due to property absence.

**Trade-offs:** Four parameters is more surface area than two. But each parameter controls one clear dimension and all have defensible defaults. The toggle is coarse (both pathways or neither) — per-pathway toggles could be added later but add complexity for a feature that is already opt-in.

**Sources:**
- `OutcomeFeedbackSpikeTest.java` — cautionFloorSweep, outcomeEmaConvergence
- `BehavioralSynthesisConfig.java` — existing config pattern
- `HabitConfig.java` — existing toggle pattern

**Exploration:** quick
**Depends on:** D1, D2
**Status:** captured

## D5: Outcome signal formula

**Choice:** Product formula — `successRate = convergenceFactor × attractorFactor`

**Alternatives:**
- Convergence-only — ignores attractor strength. A context that always converges but produces very weak attractors (strength ~0.2) would receive successRate=1.0, treating "stable but weak" as a perfect context for habit formation. Weak attractors may represent noise or ambiguous responses that shouldn't crystallize as habits at full speed.
- Attractor-only — ignores convergence quality. A context with strong but oscillating attractors would receive a high successRate, masking the network's inability to resolve competing responses.
- Weighted combination — e.g., `0.7 × convergenceFactor + 0.3 × attractorFactor`. Adds a parameter with no clear calibration basis.

**Rationale:** The product formula was designed for CBR case outcome recording in `ClassificationOutcomeEvaluator.evaluate()` and captures both dimensions of "how well did CAPS perform in this context": (1) convergence quality — did the network reach a stable state? and (2) attractor strength — did the settled state produce a clear behavioral signal? Both are relevant for habit formation: habits should form quickly in contexts where the network converges cleanly AND produces strong, clear responses. A context that reliably converges to weak attractors is producing ambiguous behavioral signals that shouldn't crystallize at full speed. Reusing the same formula for both CBR and habit modulation maintains a single definition of "outcome quality" across the system.

**Sources:**
- `ClassificationOutcomeEvaluator.java` — evaluate() method
- `ConvergenceType.java` — CONVERGED (1.0), OSCILLATION (0.7), MAX_ITERATIONS (0.1)

**Exploration:** implicit (surfaced by review)
**Depends on:** D1, D3
**Status:** captured

## D6: Initial EMA value

**Choice:** Optimistic prior — EMA starts at 1.0 on first write

**Alternatives:**
- Neutral prior (0.5) — immediately slows formation in new contexts. With retention=0.8 and even moderately bad outcomes (successRate=0.3), the EMA after 1 pass would be `0.5 × 0.8 + 0.3 × 0.2 = 0.46`, already near cautionFloor territory. This penalizes new contexts before evidence accumulates.
- First observed successRate — data-driven but noisy. A single bad first observation (e.g., MAX_ITERATIONS on first pass due to insufficient CAPS state) would permanently bias the context. The EMA would need many subsequent good passes to recover.
- Pessimistic prior (0.0) — maximum caution everywhere. All new contexts start with maximum formation suppression. Defeats the purpose of an adaptive system.

**Rationale:** The optimistic prior is consistent with the backward-compatibility design: absence of `context-outcome-ema` means no modulation (full reinforcement). When the property is first written, 1.0 is the logical initial value because it represents "this context is assumed good until evidence accumulates otherwise." New contexts should not be penalized — the EMA needs time to converge before the modulation becomes meaningful. With retention=0.8, the EMA converges to the true signal within ~10 passes (the same timescale as habit formation via habitThreshold=10). The spike test validated this convergence profile.

**Sources:**
- `OutcomeFeedbackSpikeTest.java:outcomeEmaUpdate_convergenceProfile` — EMA initialized at 1.0, convergence validated

**Exploration:** implicit (surfaced by review)
**Depends on:** D4
**Status:** captured

## D7: EMA write integration point

**Choice:** One-pass delay — compute successRate in the existing CBR recording section of `BehavioralSynthesisPhase`, update `context-outcome-ema` on BEHAVIORAL nodes sharing the partition's dominant-input + agent-id. Formation speed modulation reads the STORED EMA from the previous pass.

**Alternatives:**
- Same-pass update — compute successRate before the attractor creation loop, pass it into `createOrStrengthenAttractor()`. The current pass's outcome would immediately affect the current pass's formation. This creates a temporal inconsistency: the formation modulation would use an outcome that includes the attractors it is currently updating.
- Deferred write (event-driven) — emit an event and process the EMA update asynchronously. Adds infrastructure complexity for no benefit — the write is a simple property update on an already-loaded node.

**Rationale:** One-pass delay is consistent with EMA semantics: observe an outcome, then update the signal for the next observation. The current pass's formation uses the EMA accumulated from all PREVIOUS passes. After attractor creation/strengthening, the new settling result is evaluated, and the EMA is updated for the next pass. This avoids circular dependency (outcome affecting its own formation) and mirrors how learning works: you act, observe the result, and adjust future behavior accordingly. The write happens within the existing per-partition loop, immediately after CBR outcome recording, using the same `CbrOutcome.successRate()`.

**Sources:**
- `BehavioralSynthesisPhase.java:356-371` — existing CBR outcome recording section (write point)
- `BehavioralSynthesisPhase.java:316-323` — createOrStrengthenAttractor loop (read point)
- `ClassificationOutcomeEvaluator.java` — successRate computation

**Exploration:** implicit (surfaced by review)
**Depends on:** D1, D3, D5
**Status:** captured
