# Decisions — #597 Habit vs. Deliberation: Dual-Process Action Selection

## D1: Arbiter architecture — situation-fingerprinted habit reliability with continuous prompt modulation

**Choice:** Reframe the problem as prompt modulation, not settling bypass. Compute a continuous habit reliability signal [0, 1] from the BEHAVIORAL subgraph at tick time (pre-settling). Use it to modulate BehavioralPromptSection rendering: automatic framing (>0.7), pull-toward framing (0.3–0.7), deliberative framing (<0.3). The LLM is the deliberation system; prompt framing modulates how automatic the response feels.

**Alternatives:**
- Pre-settling attractor lookup (A) — binary skip-or-settle, dominant-input too coarse as situation key, doesn't distinguish context-matched habits from merely common responses
- Reliability-weighted blending (B) — no computational savings (settling always runs), blending ill-defined, circularity (model-based reliability requires settling)
- Progressive compilation (C) — heaviest implementation, duplicates BEHAVIORAL subgraph data, three-phase staging adds complexity without clear benefit

**Rationale:** The key insight is that regulation settling at tick time must always run (it serves regulation strategy selection and situational personality). Behavioral output comes from the BEHAVIORAL subgraph via BehavioralPromptSection, not from tick-time settling. The arbiter is a prompt-level concern: how automatic should crystallised responses feel to the character? A continuous reliability signal modulating prompt framing captures Daw's reliability weighting, Wood's context stability, and MDL-C's compression, without circularity or new storage mechanisms. The LLM as deliberation system means no separate model-based controller is needed.

**Trade-offs:** No explicit "deliberation" computation — the deliberation happens in the LLM's response generation, which is less mechanically controlled than a formal model-based planner. The three-band rendering (automatic/pull/deliberative) involves threshold choices that need calibration. Situation fingerprint cosine similarity assumes the activation vector is a good context key — situations with similar input patterns but different appropriate responses could confuse the matcher.

**Sources:**
- Daw, Niv & Dayan (2005) — reliability-weighted arbiter with Bayesian σ²
- Lee, Shimojo & O'Doherty (2014) — Pearce-Hall associability = CAPS precision
- Wood & Neal (2007) — multimodal cue ensemble, arousal override
- Wood & Rünger (2016) — habit strength = frequency × context stability
- Moskovitz et al. (2024) — MDL-C: habit as compression, KL divergence as effort
- BehavioralSynthesisPhase — existing attractor crystallisation in BEHAVIORAL subgraph
- BehavioralPromptSection — existing prompt rendering for crystallised tendencies
- EmotionRegulationTickParticipant — regulation settling is independent of behavioral output
- docs/research/2026-11-28-cognitive-model-rationale.md §4.5 — existing classification cache is engineering, not psychological

**Exploration:** deep-analysis
**Status:** captured

## D2: Situation fingerprint — EMA-updated vector property on existing BEHAVIORAL nodes

**Choice:** Persist the full classification activation vector as a `situation-fingerprint` property on existing BEHAVIORAL nodes (sorted pipe-delimited `nodeId:value` pairs above 0.1). Component-wise EMA update with the same retention as strength (0.5). No keying change — the existing three-property key (caps-node-id + agent-id + dominant-input) already provides primary situation discrimination. The fingerprint adds secondary discrimination within the same dominant-input bucket.

**Alternatives:**
- Change keying to include fingerprint bucket — creates separate BEHAVIORAL nodes per situation context per attractor. Finer discrimination but multiplies node count, splits EMA strength across nodes, and changes the create-or-update logic significantly
- CBR records for habit entries — reuses similarity infrastructure but habits aren't "cases" with problem/solution structure; adds a cross-store dependency for a prompt-rendering concern
- Separate MindMap nodes with HabitEntry trait — clean but adds a new concept when the existing BEHAVIORAL nodes already represent the right data

**Rationale:** BehavioralSynthesisPhase already computes the full activation vector at line 237-261 but discards everything except the max (dominant-input). Persisting it is a one-line property write. Two situations with the same dominant-input and same attractor (e.g., physical_threat+powerlessness→freeze and physical_threat+social_isolation→freeze) ARE similar enough to share a node — the EMA-averaged fingerprint retains physical_threat as the dominant component with both secondary terms. At tick time, cosine similarity to either specific situation would be moderate, correctly reflecting partial context match. If finer discrimination is needed later, the keying change is a backward-compatible refinement.

**Trade-offs:** Averaging fingerprints across different secondary contexts loses some specificity. A habit node for "physical_threat→freeze" with EMA-averaged fingerprint won't perfectly match either physical_threat+powerlessness or physical_threat+social_isolation — it matches both moderately. This is acceptable for a first implementation; the dominant-input already provides the primary context key.

**Sources:**
- BehavioralSynthesisPhase lines 237-267 (activation vector computation and dominant-input extraction)
- BehavioralSynthesisPhase lines 389-394 (three-property key lookup)
- Wood & Neal (2007) — multimodal cue ensemble as context key

**Exploration:** deep-analysis
**Status:** captured

## D3: Habit reliability formula — four-factor multiplicative with baseline-relative arousal gate

**Choice:** Four factors, multiplicative composition:
```
context_match    = cosineSimilarity(current_vector, stored_fingerprint)
experience_depth = min(1.0, source_count / habit_threshold)        # habit_threshold default 10
response_strength = strength                                        # EMA from BehavioralSynthesisPhase
arousal_gate     = 1 - smoothstep((arousal_delta - 0.3) / 0.3)     # arousal_delta = current - baseline

habit_reliability = context_match × experience_depth × response_strength × arousal_gate
```

Arousal gate is baseline-relative: `arousal_delta = current_arousal - MoodBaseline.arousal()`. Smoothstep for continuous transition.

**Alternatives:**
- Additive composition with weights — allows partial habits when one factor is zero (e.g., low strength but perfect context match). But a zero-strength attractor IS no habit; a zero-context-match attractor IS not this situation. Multiplicative correctly enforces that all factors must be present.
- Absolute arousal threshold — simpler but anxious characters (high baseline arousal) would never form habits. This contradicts Wood & Rünger (2016): anxious people form habits readily because habits reduce decision-making anxiety.

**Rationale:** Each factor maps to a literature construct: context_match = Wood's context stability; experience_depth = MDL-C's compression/repetition; response_strength = Daw's model-free Q-value reliability; arousal_gate = Wood's arousal override. Multiplicative composition means all four must be present for a habit to fire — a correct constraint because a "habit" with no context match, no experience, or no strength is not a habit. The baseline-relative arousal gate reflects that *elevated* arousal breaks habits, not absolute arousal level.

**Trade-offs:** All thresholds (habit_threshold=10, arousal onset=0.3, arousal width=0.3, band boundaries 0.3/0.7) are design choices requiring calibration in longitudinal tests. The formula produces lower reliability for attractors whose fingerprints have been averaged across diverse contexts (cosine similarity is moderate rather than high) — by design, but means context-generic habits have a natural reliability ceiling.

**Sources:**
- Daw, Niv & Dayan (2005) — reliability-weighted arbiter
- Wood & Neal (2007) — arousal disrupts habits
- Wood & Rünger (2016) — anxious people form habits
- MoodBaseline — existing per-agent arousal baseline
- Smoothstep — existing pattern in CAPS (EmotionMapper threshold ramps)

**Exploration:** deep-analysis
**Status:** captured

## D4: Situation-aware rendering — two query paths in BehavioralPromptSection

**Choice:** BehavioralPromptSection runs two query paths at tick time:
1. Existing path: prompt-eligible BEHAVIORAL nodes → personality tendency framing (current rendering unchanged)
2. Habit path (new, only when classification available): query BEHAVIORAL nodes matching current dominant input(s) for this agent regardless of prompt-eligible → compute habit reliability → render by band (automatic >0.7, pull-toward 0.3-0.7, below 0.3 not rendered as habit)

Deduplication: if a node appears in both paths, habit framing takes precedence (more situationally specific). Habit entries render before personality tendencies (higher behavioral salience).

**Alternatives:**
- Replace tendency rendering entirely — loses personality context for non-habit attractors
- Separate prompt section (HabitPromptSection) — cleaner separation but duplicates the BEHAVIORAL node query and rendering logic; two sections reading the same data creates ordering and deduplication problems in the prompt

**Rationale:** Querying beyond prompt-eligible for the habit path is essential: a situation-specific habit (10 experiences of physical_threat→freeze) might not be in the top-5 globally strongest attractors, but it IS the right habit for this moment. selectForPrompt() picks general personality; the habit query picks contextual automaticity. Both render in the same section to avoid prompt duplication.

Habit breaking and extinction are implicit:
- Novel situation: no matching fingerprint → reliability 0 → pure deliberation
- Changed context: lower cosine similarity → reduced reliability → more deliberative
- High arousal: gate suppresses habits
- Outcome change: EMA strength decays toward new attractor during consolidation — habits persist after goal changes until re-experienced (psychologically correct per Wood & Rünger 2016: insensitive to outcome devaluation)

**Trade-offs:** The habit query runs regardless of whether matching nodes exist — a graph query per tick when classification is available. Mitigated by filtering on dominant-input + agent-id (narrow index scan). The two-path rendering adds complexity to BehavioralPromptSection; justified by the qualitative difference between personality tendencies and situational habits.

**Sources:**
- BehavioralPromptSection — existing rendering pipeline
- selectForPrompt() — existing global selection (top-K by strength)
- Wood & Neal (2007) — context disruption breaks habits
- Wood & Rünger (2016) — habits insensitive to outcome devaluation

**Exploration:** deep-analysis
**Status:** captured

## D5: Module placement — no new modules

**Choice:** Changes span two existing modules:
- `mindmap-intelligence` (BehavioralSynthesisPhase): persist situation-fingerprint property, component-wise EMA update
- `cognition` (BehavioralPromptSection): HabitReliabilityComputer (pure utility class), situation-aware rendering
- `cognition-api`: HabitConfig record (thresholds, band boundaries, feature toggle)
- `cognition` (CognitionCore): optional habitReliability() accessor on AgentView for observability

**Alternatives:**
- New `caps-habit` module — clean separation but the habit system is a prompt-rendering concern, not a CAPS engine concern. The reliability computation is a lightweight utility, not module-worthy infrastructure.

**Rationale:** The fingerprint write is a property set in BehavioralSynthesisPhase (mindmap-intelligence). The reliability computation and rendering are in BehavioralPromptSection (cognition). These are the natural homes — no dependency changes.

**Exploration:** quick
**Status:** captured

## D6: Feature toggle — HabitConfig with enabled flag

**Choice:** `HabitConfig` record in cognition-api with `enabled` flag (default false), `habitThreshold` (default 10), `arousalOnset` (default 0.3), `arousalWidth` (default 0.3), `automaticBand` (default 0.7), `pullBand` (default 0.3). When disabled, BehavioralPromptSection renders exactly as today. The situation-fingerprint property is always written during consolidation (harmless when unused) so the data accumulates before the feature is enabled.

**Alternatives:**
- No feature toggle — simpler but prevents comparative longitudinal testing (with/without habits). The existing pipeline has well-calibrated behavior; changing it without a toggle risks regressions.

**Rationale:** Consistent with existing feature toggles (CognitionConfig.appraisalEnabled, etc.). Allows longitudinal tests to measure behavioral impact of habits vs tendency-only rendering.

**Exploration:** quick
**Status:** captured
