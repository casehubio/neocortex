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

**Choice:** Persist the classification `experienceActivations` vector (pre-drive/dissonance merge) as a `situation-fingerprint` property on existing BEHAVIORAL nodes (sorted pipe-delimited `nodeId:value` pairs above 0.1). Component-wise EMA update with retention 0.85 (higher than strength's 0.5 to preserve stable context signal). No keying change — the existing three-property key (caps-node-id + agent-id + dominant-input) already provides primary situation discrimination. The fingerprint adds secondary discrimination within the same dominant-input bucket.

**Relationship to buildSituationalProperties:** BEHAVIORAL nodes already carry five situational properties written by `buildSituationalProperties()` (situational-mode, situational-intensity, situational-social-mode, displaced-facets, archetype-family). These capture the CONSEQUENCE of a situation — how personality shifted in response. The fingerprint captures the IDENTITY of a situation — what CAPS inputs were active. Both are retained; habit matching uses the fingerprint (cosine similarity on input vectors), while the situational properties provide richer personality-displacement context for rendering and future extensions.

**Alternatives:**
- Change keying to include fingerprint bucket — creates separate BEHAVIORAL nodes per situation context per attractor. Finer discrimination but multiplies node count, splits EMA strength across nodes, and changes the create-or-update logic significantly
- CBR records for habit entries — reuses CBR similarity infrastructure (multi-feature scoring, outcome learning, retrieval traceability). However: (a) habits are explicitly outcome-insensitive (Wood & Rünger 2016) so CBR outcome decay works against the psychological model; (b) habit data already lives on BEHAVIORAL nodes in the MindMap — using CBR introduces a cross-store dependency where BehavioralPromptSection must query both MindMap and CbrRecordStore; (c) the existing BehavioralSynthesisPhase dependency on CbrRecordStore is write-only (outcome recording on classification cases at lines 348-361), not read-path; (d) full CBR retrieval (embedding + BM25 + outcome weighting) is overweight for secondary discrimination within a dominant-input bucket
- Separate MindMap nodes with HabitEntry trait — clean but adds a new concept when the existing BEHAVIORAL nodes already represent the right data

**Rationale:** BehavioralSynthesisPhase already computes the experience activation vector at lines 238-262 (classification of graduated nodes, merged via `Math::max`) but discards everything except the max (dominant-input). Persisting it is a one-line property write. Two situations with the same dominant-input and same attractor (e.g., physical_threat+powerlessness→freeze and physical_threat+social_isolation→freeze) ARE similar enough to share a node — the EMA-averaged fingerprint retains physical_threat as the dominant component with both secondary terms. At tick time, cosine similarity to either specific situation would be moderate, correctly reflecting partial context match. If finer discrimination is needed later, the keying change is a backward-compatible refinement.

The fingerprint uses `experienceActivations` (the situation-classification vector before drive and dissonance merging), not `combinedActivations`. Drive intensities and cognitive dissonance modulate the CAPS settling response but are not part of the situation identity — they vary with the agent's current state independently of the external situation.

**Trade-offs:** Averaging fingerprints across different secondary contexts loses some specificity. A habit node for "physical_threat→freeze" with EMA-averaged fingerprint won't perfectly match either physical_threat+powerlessness or physical_threat+social_isolation — it matches both moderately. This is acceptable for a first implementation; the dominant-input already provides the primary context key.

When multiple graduated nodes are classified in a single consolidation pass, all attractors from that pass receive the same `experienceActivations` fingerprint (the max-merged classification across all nodes). Over time, EMA averaging with retention 0.85 means the fingerprint converges toward the characteristic situation pattern that triggers this attractor. By the time source-count reaches the habit threshold (10), the fingerprint reflects the weighted history of situations, not a single noisy tick.

**Sources:**
- BehavioralSynthesisPhase lines 238-262 (experience activation vector computation)
- BehavioralSynthesisPhase lines 265-268 (dominant-input extraction)
- BehavioralSynthesisPhase lines 389-394 (three-property key lookup)
- BehavioralSynthesisPhase lines 578-605 (buildSituationalProperties — complementary, not replaced)
- Wood & Neal (2007) — multimodal cue ensemble as context key

**Exploration:** deep-analysis
**Status:** revised — acknowledged buildSituationalProperties relationship, switched to experienceActivations (pre-merge), increased fingerprint EMA retention to 0.85, expanded CBR rejection rationale (from R1-02, R1-03, R1-04, R1-08)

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

Competition group interaction: if a habit node was excluded from the tendency path due to competition group rivalry (e.g., freeze lost to flight), the habit path caps its rendering at the pull-toward band — never automatic. A competition-excluded habit renders as "You feel a pull toward freezing, though your stronger tendency is toward flight" rather than contradicting the competition winner. This reflects the psychological reality: deeply ingrained habits create tension with more recently dominant responses, but shouldn't override the competition mechanism that represents current behavioral assessment.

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
**Status:** revised — added competition group interaction rule (from R1-06)

## D5: Module placement — no new modules

**Choice:** Changes span two existing modules:
- `mindmap-intelligence` (BehavioralSynthesisPhase): persist situation-fingerprint property, component-wise EMA update
- `cognition` (BehavioralPromptSection): HabitReliabilityComputer (pure utility class), situation-aware rendering
- `cognition-api`: HabitConfig record (thresholds, band boundaries, feature toggle)
- `cognition` (CognitionCore): emit habit reliability via PipelineTrace for observability

**Dependency changes:** BehavioralPromptSection gains constructor dependencies on BehavioralSynthesisPhase (or a lightweight interface providing `lastInputActivations(tenantId, agentId)`) for the current activation vector, and on a mood state accessor for arousal. This follows the existing pattern — BehavioralPromptSection already takes MindMapStore and GutFeelingParticipant via constructor injection (CognitionCore line 1180). CognitionCore's `promptSectionsInternal()` method wires the additional dependencies. No SPI-level change to CognitionRenderContext is needed — the render context carries identity (agentId, tenantId), while data access goes through injected services.

**Alternatives:**
- New `caps-habit` module — clean separation but the habit system is a prompt-rendering concern, not a CAPS engine concern. The reliability computation is a lightweight utility, not module-worthy infrastructure.
- Extending CognitionRenderContext with classification data — SPI-level change affecting all CognitionPromptRenderer implementations. Unnecessarily broad; only BehavioralPromptSection needs this data.

**Rationale:** The fingerprint write is a property set in BehavioralSynthesisPhase (mindmap-intelligence). The reliability computation and rendering are in BehavioralPromptSection (cognition). These are the natural homes. The dependency additions are constructor-level within CognitionCore — the same pattern used by AppraisalPromptSection (which takes AppraisalTickParticipant), DissonancePromptSection (which takes DissonancePhase), and InteractionDynamicsPromptSection (which takes InteractionDynamics).

**Observability:** Habit reliability scores are emitted via PipelineTrace (cognition-api) rather than an AgentView accessor. AgentView is a private inner record of CognitionCore; PipelineTrace is the existing observability infrastructure designed for per-tick diagnostic data.

**Exploration:** quick
**Status:** revised — acknowledged dependency changes, specified PipelineTrace for observability (from R1-05, R1-14)

## D6: Feature toggle — HabitConfig with enabled flag

**Choice:** `HabitConfig` record in cognition-api with `enabled` flag (default false), `habitThreshold` (default 10), `arousalOnset` (default 0.3), `arousalWidth` (default 0.3), `automaticBand` (default 0.7), `pullBand` (default 0.3), `fingerprintRetention` (default 0.85). When disabled, BehavioralPromptSection renders exactly as today. The situation-fingerprint property is always written during consolidation (low-cost — ~500 bytes per BEHAVIORAL node, negligible relative to the graph store's existing property volume) so the data accumulates before the feature is enabled.

**Toggle interaction with CognitionConfig:** `CognitionConfig.behavioralEnabled()` gates whether BehavioralPromptSection is included in the pipeline at all (CognitionCore line 1180: `if (config.behavioralEnabled() && mindMapStore != null)`). When BEHAVIORAL is disabled, BehavioralPromptSection is never constructed and HabitConfig is irrelevant. HabitConfig.enabled controls whether the habit rendering path activates WITHIN the behavioral section — it's a parameterisation of the section's behavior, not a parallel toggle system. This follows the same pattern as PromptRenderingConfig (which parameterises rendering thresholds within sections gated by CognitionConfig subsystems).

**Alternatives:**
- No feature toggle — simpler but prevents comparative longitudinal testing (with/without habits). The existing pipeline has well-calibrated behavior; changing it without a toggle risks regressions.
- Add HABIT to CognitionConfig.Subsystem enum — habits aren't a separate subsystem; they're a rendering mode within the BEHAVIORAL subsystem. Adding a subsystem entry would imply a separate pipeline section, which contradicts D4's integrated two-path design.

**Rationale:** HabitConfig is a parameterised record (thresholds + toggle), not a subsystem gate. CognitionConfig.Subsystem controls pipeline inclusion; HabitConfig controls rendering behavior within the included section. The existing pattern: CognitionConfig gates subsystem inclusion, while per-section config records (PromptRenderingConfig, ShadowFrameConfig, etc.) parameterise behavior.

**Exploration:** quick
**Status:** revised — clarified toggle interaction with CognitionConfig, added fingerprintRetention parameter, acknowledged storage cost (from R1-09, R1-10)

## D7: Situation representation — CAPS input activation vector

**Choice:** Use the CAPS input activation vector (output of `SituationClassifier.classify()`) as the situation representation for habit matching. The activation vector is a sparse list of CAPS node activations (e.g., "physical_threat: 0.8, powerlessness: 0.4, social_evaluation: 0.2"). Cosine similarity on this vector determines context match.

**Alternatives:**
- buildSituationalProperties output (affective mode, facet displacements) — richer personality-displacement signal but captures the CONSEQUENCE of a situation, not its IDENTITY. No natural similarity metric (how do you compare "displaced-facets: agreeableness:-0.3, neuroticism:0.4" across situations?). The activation vector captures what triggered the response; the personality displacement captures how the agent changed in response.
- Semantic text embedding of the situation description — highest fidelity to the situation's identity, but adds an embedding dependency to the prompt-rendering path, requires storing embeddings (~1536 floats per BEHAVIORAL node), and the classifier's text description varies with phrasing (the reason CbrCachingSituationDecorator exists). The activation vector is the classifier's normalized output, which is more stable across rephrasing.
- Multi-feature composite (activation vector + situational properties + text embedding) — most discriminative but heaviest computation at tick time and most complex similarity metric. Appropriate for a future refinement; overkill for the first implementation.

**Rationale:** The activation vector is the natural representation for three reasons: (1) it's already computed during consolidation and stored as a compact pipe-delimited string; (2) it represents the situation as the CAPS system sees it — the same level of abstraction at which behavioral attractors operate; (3) cosine similarity on sparse vectors is dominated by shared high-activation components, which is the right discriminative behavior — two situations that both strongly activate "physical_threat" ARE similar at the psychological level relevant to habit matching, regardless of secondary activations.

**Limitations to validate empirically:** (1) Sparsity — most situations activate 3-5 of ~40 input nodes; cosine similarity may be insensitive to the shape of secondary activations. (2) Classifier consistency — LLM-based classification may produce varying activation vectors for the same situation described differently. (3) Granularity — contextually different situations (confrontation with stranger vs. close friend) may produce identical activation vectors. These should be validated against longitudinal test suite distributions before the system is enabled in production.

**Sources:**
- SituationClassifier — produces the activation vector
- CbrCachingSituationDecorator — exists precisely because classifier consistency is a known concern
- BehavioralSynthesisPhase lines 238-262 — experience activation computation
- buildSituationalProperties (lines 578-605) — complementary personality-displacement data, not an alternative

**Exploration:** implicit (surfaced by review)
**Status:** captured

## D8: Outcome insensitivity — habits persist after outcome devaluation

**Choice:** The habit system has no mechanism for outcome-based disruption. Habit extinction occurs only through natural EMA decay when the habitual response is re-experienced in changed contexts. There is no rapid-disruption mechanism, no deliberate habit-breaking mechanism, and no cross-system feedback from CBR outcome learning.

**Alternatives:**
- Outcome-sensitive decay — CBR outcome learning feeds back to habit strength, causing habits with poor outcomes to decay faster. Psychologically incorrect: Wood & Rünger (2016) demonstrate that habits are insensitive to outcome devaluation. A rat trained to press a lever for food continues pressing after the food is devalued (satiation or aversion). This IS the defining characteristic of habitual behavior — if it responded to outcomes, it would be goal-directed, not habitual.
- Implementation intention override — "if situation X, then do Y instead of Z" explicitly breaks a specific habit. Psychologically correct (Adriaanse et al., 2011) but architecturally a separate mechanism: implementation intentions are goal-directed replacements, not habit system modifications. They would be modelled as explicit goal-directed behavioral constraints, not as habit decay. Future extension point.
- Catastrophic disruption — high-impact negative outcomes immediately break the habit. The existing arousal gate already handles momentary suppression (high arousal → reduced reliability → more deliberative framing). Permanent extinction from a single catastrophic event is better modelled as a new competing attractor forming (the traumatic response), not as habit erasure.

**Rationale:** The design is intentionally outcome-insensitive because that IS what makes habits habits. The LLM as deliberation system handles the case where a character "knows" they should stop a habit but can't — the habit path renders the automatic pull, while the deliberation system (LLM response generation) can override it based on narrative context, goals, and reasoning. This tension between habitual and deliberative responses is a feature, not a limitation.

**Future extension points:** Implementation intentions (goal-directed behavioral overrides) and habit replacement (new attractor forming in the same situation context, gradually outcompeting the old habit through EMA strength) are both architecturally compatible with the current design and would be additive changes.

**Sources:**
- Wood & Rünger (2016) — habits insensitive to outcome devaluation (§3.2)
- Adriaanse et al. (2011) — implementation intentions as habit-breaking mechanism
- D3 arousal gate — existing mechanism for momentary habit suppression

**Exploration:** implicit (surfaced by review)
**Status:** captured
