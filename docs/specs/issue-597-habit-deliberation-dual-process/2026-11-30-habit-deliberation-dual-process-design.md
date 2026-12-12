# Habit vs. Deliberation: Dual-Process Action Selection

**Issue:** casehubio/neocortex#597
**Date:** 2026-11-30
**Literature:** Daw, Niv & Dayan (2005); Wood & Neal (2007); Wood & Rünger (2016)

## 1. Overview

All character behavior is currently deliberated — every action goes through the full cognitive pipeline regardless of familiarity. Real characters have habitual responses that fire automatically in familiar situations, with deliberation only for novel or high-stakes contexts. This design adds a dual-process action selection mechanism that makes characters feel more natural by distinguishing automatic from deliberated behavioral responses.

### 1.1 Key Insight

The habit/deliberation arbiter is not about skipping CAPS settling. Regulation settling at tick time serves regulation strategy selection and situational personality evidence — it must always run when there's an appraisal. Behavioral output comes from the BEHAVIORAL subgraph via BehavioralPromptSection, not from tick-time settling.

The arbiter is a **prompt-level concern**: how automatic should crystallised responses feel to the character? The LLM is the deliberation system. Prompt framing modulates how automatic the response feels, and the LLM's response generation naturally shifts between automatic and deliberative behavior.

### 1.2 Scope

**In scope:**
- Situation fingerprint storage on BEHAVIORAL nodes during consolidation
- Habit reliability computation at prompt rendering time
- Situation-aware rendering in BehavioralPromptSection (three-band framing)
- HabitConfig feature toggle and configuration
- Longitudinal test coverage

**Out of scope:**
- Implementation intentions (goal-directed habit overrides) — future extension (#1260)
- Habit replacement training (explicit counter-habit formation) — future extension (#1261)
- Cross-system feedback from CBR outcome learning — intentionally excluded: habits are outcome-insensitive (#1262)

## 2. Architecture

### 2.1 Data Flow

```
Consolidation time (BehavioralSynthesisPhase):
  Graduated experiences → SituationClassifier.classify() per experience
                        → retain individual ClassificationResults
                        → merge via Math::max → experienceActivations (existing, for CAPS settling)
                        → CAPS settle → SettlingResult (existing)
                        → Create/update BEHAVIORAL node:
                            - caps-node-id, agent-id, dominant-input (existing key)
                            - strength (EMA, existing)
                            - source-count (existing)
                            - situation-fingerprint (NEW):
                                group individual ClassificationResults by
                                per-experience dominant-input;
                                for each BEHAVIORAL node, EMA-update fingerprint
                                using only the individual classifications whose
                                dominant-input matches the node's dominant-input

Prompt rendering time (BehavioralPromptSection):
  AppraisalTickParticipant.freshInputActivations()
    → current activation vector (reuses tick-time classification)
    → [gate: empty if no fresh appraisal on this tick → skip habit path]
  MoodParticipant.currentArousal() / MoodBaseline
    → arousal delta for arousal gate
  Query BEHAVIORAL nodes by dominant-input + agent-id (existing MindMap query)
    → HabitReliabilityComputer:
        cosineSimilarity(current, stored_fingerprint)
        × min(1, source_count / habit_threshold)
        × strength
        × arousal_gate
    → Render by reliability band:
        > 0.7: automatic framing
        0.3–0.7: pull-toward framing
        < 0.3: tendency framing (existing)
```

**Execution contexts.** Two distinct execution contexts contribute to the habit path:
- **Tick time** (`CognitionCore.tick()`): AppraisalTickParticipant classifies the observation and stores raw activations. MoodOrchestrator computes current arousal and baseline. These are pre-computed state available to any consumer.
- **Prompt rendering time** (`BehavioralPromptSection.render()`): Reads pre-computed classification and mood state via accessors injected at construction time. Queries MindMap for BEHAVIORAL nodes (existing pattern — BehavioralPromptSection already does MindMap queries at render time). Computes habit reliability from the formula — a trivial O(n) computation combining pre-existing data, not a new expensive operation.

### 2.2 Relationship to Existing Systems

| System | Relationship |
|---|---|
| BehavioralSynthesisPhase | Extended: persists situation-fingerprint alongside existing properties; retains per-experience ClassificationResults for fingerprint sourcing |
| BehavioralPromptSection | Extended: two-path rendering (habit + tendency); gains classification and mood accessors |
| AppraisalTickParticipant | Data source: provides fresh input activations at tick time, reused for habit matching at render time |
| CapsEngine/CapsSettler | Unchanged: regulation settling runs as before |
| EmotionRegulationTickParticipant | Unchanged: independent of behavioral output |
| CbrCachingSituationDecorator | Unchanged: engineering cache for classification (§4.5 of rationale) |
| SituationClassifier | Consumer at consolidation time only; tick-time classification reused via AppraisalTickParticipant |
| selectForPrompt() | Unchanged: continues to mark global tendency top-K; habit path intentionally bypasses this for situation-specific matching (§5.3) |

## 3. Situation Fingerprint

### 3.1 Representation

The situation fingerprint is the CAPS input activation vector produced by `SituationClassifier.classify()` — specifically `experienceActivations` (the classification output before drive and dissonance merging). Drive intensities and cognitive dissonance modulate the CAPS settling response but are not part of the situation identity — they vary with the agent's current state independently of the external situation.

Stored as a sorted pipe-delimited string property on BEHAVIORAL nodes:
```
situation-fingerprint: physical_threat:0.80|powerlessness:0.55|rejection:0.20
```

Only activations above 0.1 are included. Sorted by node ID for deterministic fingerprints.

### 3.2 EMA Update

Component-wise exponential moving average with retention 0.85 (higher than strength's 0.5 to preserve a stable context signal):

```
For each component in the incoming vector:
  new_value = stored_value × 0.85 + incoming_value × 0.15

Components in the stored fingerprint but not in the incoming vector:
  new_value = stored_value × 0.85  (decay toward zero)

Components in the incoming vector but not stored:
  new_value = incoming_value × 0.15  (appear gradually)
```

**Per-experience sourcing.** `BehavioralSynthesisPhase` classifies each graduated experience individually (concurrent via virtual threads) before merging into the shared `experienceActivations` for CAPS settling. The individual `ClassificationResult` objects are retained alongside the merged vector. When updating a BEHAVIORAL node's fingerprint, only individual classifications whose per-experience dominant-input matches the node's dominant-input are used. If multiple matching classifications exist in one pass, their activation vectors are averaged into a single update vector, which is then applied as one EMA step. This ensures the fingerprint reflects the situations that actually produced this specific behavioral response, not a max-pooled composite of everything that graduated in the same batch. One EMA step per pass per BEHAVIORAL node, regardless of how many matching experiences contribute — consistent with how the existing strength EMA applies one update per pass.

Over many experiences, the fingerprint converges on the typical activation pattern for this attractor from this dominant input. By the time source-count reaches the habit threshold (10), the fingerprint reflects the weighted history of situations, not a single noisy classification.

### 3.3 Relationship to buildSituationalProperties

BEHAVIORAL nodes already carry five situational properties from `buildSituationalProperties()`: situational-mode, situational-intensity, situational-social-mode, displaced-facets, archetype-family. These capture the **consequence** of a situation — how personality shifted in response. The fingerprint captures the **identity** of a situation — what CAPS inputs were active. Both are retained; habit matching uses the fingerprint, while situational properties provide richer personality-displacement context for rendering.

## 4. Habit Reliability Computation

### 4.1 Formula

```java
double contextMatch = cosineSimilarity(currentVector, storedFingerprint);
double experienceDepth = Math.min(1.0, sourceCount / (double) config.habitThreshold());
double responseStrength = strength;
double arousalDelta = currentArousal - moodBaseline.arousal();
double arousalGate = 1.0 - smoothstep((arousalDelta - config.arousalOnset()) / config.arousalWidth());

double habitReliability = contextMatch * experienceDepth * responseStrength * arousalGate;
```

### 4.2 Factor Mapping

| Factor | Literature construct | Source in codebase |
|---|---|---|
| context_match | Wood & Neal: context stability | cosine similarity of CAPS activation vectors |
| experience_depth | MDL-C: compression/repetition | source-count on BEHAVIORAL node |
| response_strength | Daw: model-free Q-value reliability (low σ²) | EMA strength on BEHAVIORAL node |
| arousal_gate | Wood & Neal: arousal disrupts habits | MoodState arousal − MoodBaseline arousal |

### 4.3 Arousal Gate

Baseline-relative: an anxious character (high baseline arousal) needs elevated arousal *above their baseline* to suppress habits. Anxious people form habits readily (Wood & Rünger 2016) — habits reduce decision-making anxiety.

`smoothstep(x) = 3x² − 2x³` for x ∈ [0, 1], clamped outside. Existing pattern in CAPS: `CapsSettler.smoothstep` (line 321, `private static`) and `EmotionMapper.above()` (line 62, an inline smoothstep-shaped ramp). `HabitReliabilityComputer` defines its own copy — the function is a trivial three-line utility and should not create a cross-module dependency on `caps-engine`.

Default parameters: onset = 0.3, width = 0.3. At baseline arousal, gate = 1.0 (no suppression). At baseline + 0.3, gate starts declining. At baseline + 0.6, gate = 0.0 (full suppression).

### 4.4 Cosine Similarity

For sparse non-negative vectors (all activations are positive), cosine similarity ∈ [0, 1]. Dominated by shared high-activation components, which is the right discriminative behavior: two situations that both strongly activate "physical_threat" ARE similar at the psychological level relevant to habit matching.

```java
static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
    double dot = 0, normA = 0, normB = 0;
    for (var e : a.entrySet()) {
        normA += e.getValue() * e.getValue();
        Double bv = b.get(e.getKey());
        if (bv != null) dot += e.getValue() * bv;
    }
    for (double v : b.values()) normB += v * v;
    return (normA == 0 || normB == 0) ? 0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
}
```

**Cardinality.** The number of BEHAVIORAL nodes per dominant-input per agent is bounded by the number of CAPS output nodes (~10–15) × distinct attractors per output, in practice 1–3 nodes per dominant-input. Parsing the pipe-delimited fingerprint string into a `Map<String, Double>` for 5–40 entries is nanosecond-cost per node. No caching is warranted at this scale.

## 5. Prompt Rendering

### 5.1 Two-Path Rendering

BehavioralPromptSection runs two query paths:

**Path 1 — Tendency (existing):** Query prompt-eligible BEHAVIORAL nodes. Render with existing framing ("deeply ingrained" / "noticeable" / "emerging"). Unchanged.

**Path 2 — Habit (new, gated):** Requires all of: (1) `HabitConfig.enabled`, (2) `situationClassifier` is non-null (same guard as `AppraisalTickParticipant`), (3) a fresh appraisal ran on this tick (`AppraisalTickParticipant.freshResult` is non-null) — faded activations from prior ticks do not trigger the habit path. The habit path is structurally unavailable for BRIEFED characters (§1.2 of the rationale): they do not run the full appraisal pipeline that produces the classification data.

When gated on: query BEHAVIORAL nodes matching the current classification's dominant input (the single highest-activation input node) for this agent, regardless of prompt-eligible. If the classification produces multiple inputs above 0.5, query each dominant input separately and merge results (OR semantics). Compute habit reliability per node. Render by band.

### 5.2 Rendering Bands

| Reliability | Band | Framing | Psychological state |
|---|---|---|---|
| > 0.7 | Automatic | "Without thinking, you [response] — this is automatic, a pattern from many similar moments" | Daw: model-free dominance |
| 0.3–0.7 | Pull-toward | "You feel a familiar pull toward [response] — you've been here before" | Transitional zone |
| < 0.3 | (not rendered as habit) | Falls through to tendency path if prompt-eligible | Daw: model-based dominance |

### 5.3 Competition Group Interaction

Two independent competition-group checks operate at different times and serve different purposes:

1. **Consolidation time (`selectForPrompt`, existing, unchanged):** Ranks BEHAVIORAL nodes globally by strength and excludes weaker competitors from prompt-eligible status. This determines the global tendency top-K — which behavioral patterns are strong enough to be mentioned as general tendencies regardless of situation.

2. **Render time (habit path, new):** Checks whether a habit-matched node shares a competition group (from `CapsEngine.topology()`) with a prompt-eligible tendency node of higher strength. This prevents the habit path from claiming "automatic" framing for a behavior that's weaker than the character's current dominant tendency in the same domain.

The habit path intentionally bypasses `selectForPrompt`'s exclusion because habit matching is situation-specific: a node excluded from the global top-K (not a character-wide tendency) may still be a reliable habit in a specific familiar situation. The render-time competition check prevents this resurrection from creating a contradiction — a habit node competition-capped to the pull-toward band, never automatic. Rendered as: "You feel a pull toward [response], though your stronger tendency is toward [winner]."

This reflects psychological reality: habitual responses in specific situations can persist even when a generally stronger behavioral tendency exists in the same domain, creating experienced tension between automatic impulse and current dominant pattern.

### 5.4 Deduplication

**Intra-path (within Path 2).** When multiple dominant-input queries (from multi-dominant-input classification, §5.1) return BEHAVIORAL nodes with the same `caps-node-id`, keep the one with the highest computed reliability. This prevents the same behavioral response from rendering twice with different framings (e.g., "withdraw" learned in both physical_threat and rejection contexts, both matching the current observation). Consistent with how `selectForPrompt()` already handles duplicate caps-node-ids (keeping the strongest per output node).

**Inter-path (between Path 1 and Path 2).** If a node appears in both paths, habit framing takes precedence (more situationally specific). Habit entries render before personality tendencies in the prompt (higher behavioral salience).

## 6. Habit Dynamics

### 6.1 Formation

Habits form through the existing consolidation pipeline:
1. Experience recorded (tick time)
2. Experience corroborated (ExperienceConsolidationPhase, minCorroboration ≥ 2)
3. Graduated to COGNITIVE node
4. BehavioralSynthesisPhase: classify → settle → create/update BEHAVIORAL node with fingerprint

A single experience cannot form a habit. Corroboration is required for graduation, and the experience_depth factor requires multiple graduated experiences (default threshold 10) for high reliability. At one experience per tick with consolidation every 12 hours, full habit formation requires ~10+ consolidation cycles with consistent outcomes.

### 6.2 Breaking

Habit breaking is implicit — no explicit break mechanism:
- **Context disruption:** Novel situation has no matching fingerprint → reliability 0 → pure deliberation
- **Changed context:** Different secondary activations → lower cosine similarity → reduced reliability → more deliberative
- **High arousal:** Gate suppresses habits (Wood & Neal 2007)
- **Goal override:** The LLM as deliberation system can override habitual framing based on active goals — the tension between habit pull and goal-directed override is a feature

### 6.3 Extinction

Habits weaken through natural EMA decay when new experiences in similar contexts produce different outcomes. The EMA strength of the old attractor decays as new experiences strengthen a different attractor for the same dominant input.

Critically, habits are **outcome-insensitive** (Wood & Rünger 2016). They persist after goal changes, value changes, or outcome devaluation. The character must actually re-experience the situation and produce a different response for the habit to weaken. This is psychologically correct — the defining characteristic of habitual vs. goal-directed behavior.

### 6.4 Future Extensions

- **Implementation intentions:** "If situation X, then do Y instead of Z" — goal-directed behavioral overrides that explicitly suppress a specific habit. Architecturally compatible: would be modelled as goal-directed constraints in the prompt, not habit system modifications.
- **Habit replacement:** New attractor forming in the same situation context, gradually outcompeting the old habit through EMA strength. Already supported by the existing EMA mechanism — no additional design needed.

## 7. Configuration

### 7.1 HabitConfig

```java
public record HabitConfig(
    boolean enabled,              // default false
    int habitThreshold,           // default 10 — source-count for full experience_depth
    double arousalOnset,          // default 0.3 — arousal delta where gate starts
    double arousalWidth,          // default 0.3 — smoothstep transition width
    double automaticBand,         // default 0.7 — reliability threshold for automatic framing
    double pullBand,              // default 0.3 — reliability threshold for pull-toward framing
    double fingerprintRetention   // default 0.85 — EMA retention for fingerprint update
) {
    public static HabitConfig defaults() {
        return new HabitConfig(false, 10, 0.3, 0.3, 0.7, 0.3, 0.85);
    }
}
```

### 7.2 Toggle Interaction

`CognitionConfig.behavioralEnabled()` gates whether BehavioralPromptSection is included in the pipeline at all. `HabitConfig.enabled` controls whether the habit rendering path activates *within* the behavioral section. This follows the existing pattern: CognitionConfig gates subsystem inclusion; per-section config records parameterise behavior.

The situation-fingerprint property is always written during consolidation (low-cost — ~500 bytes per BEHAVIORAL node) so the data accumulates before the feature is enabled.

**Absent fingerprints.** Existing BEHAVIORAL nodes created before fingerprint code ships will have no `situation-fingerprint` property. Absent fingerprint → cosine similarity returns 0 → reliability 0 → never rendered as habit. This is correct: nodes without situational evidence should not receive habit framing. No backfill is needed — the next consolidation pass that processes an experience matching a BEHAVIORAL node's dominant-input will begin building its fingerprint naturally through the EMA. Absence of the property is distinguishable from a genuinely zero fingerprint (a property with an empty value would be a bug, not a valid state).

## 8. Module Changes

| Change | Module | Rationale |
|---|---|---|
| Persist situation-fingerprint property | `mindmap-intelligence` (BehavioralSynthesisPhase) | Vector already computed; persist instead of discarding |
| Retain individual ClassificationResults per experience | `mindmap-intelligence` (BehavioralSynthesisPhase) | Per-experience fingerprint sourcing (§3.2) |
| Component-wise EMA update of fingerprint | `mindmap-intelligence` (BehavioralSynthesisPhase) | Same update path as strength EMA |
| `HabitReliabilityComputer` (pure static utility) | `cognition` | Consumer is BehavioralPromptSection |
| Situation-aware two-path rendering | `cognition` (BehavioralPromptSection) | Extension of existing rendering |
| `HabitConfig` record | `cognition` | Follows `PromptRenderingConfig` pattern — consumed only by cognition module |
| `freshInputActivations()` method | `cognition` (AppraisalTickParticipant) | New public accessor: unfaded activations gated on fresh appraisal (§8.1) |
| `ArousalContext` record | `cognition` | Carries `currentArousal` and `baselineArousal` for the mood accessor (§8.1) |
| PipelineTrace emission | `cognition` (CognitionCore) | Existing observability infrastructure |

### 8.1 Accessor Interfaces

BehavioralPromptSection gains three constructor dependencies following the established pattern where sections receive participant references at construction time and call accessor methods during `render()`. This is how `AppraisalPromptSection` receives `AppraisalTickParticipant`, `ShadowArchetypePromptSection` receives `situationalPersonalityParticipant::currentSnapshot`, and `GutFeelingPromptSection` receives `GutFeelingParticipant`.

**Classification accessor.** A `BiFunction<String, String, Optional<Map<String, Double>>>` that takes `(agentId, tenantId)` and returns the raw (unfaded) input activations from the current tick if a fresh appraisal ran, or `empty()` otherwise. Backed by `AppraisalTickParticipant` — requires a new accessor method `freshInputActivations(agentId, tenantId)` that returns activations only when `freshResult` is non-null (the existing `currentInputActivations` applies fading, which is wrong for habit matching — the habit path needs the classification as it was at appraisal time, not decayed).

**Mood accessor.** A `BiFunction<String, String, Optional<ArousalContext>>` that takes `(agentId, tenantId)` and returns a record containing `currentArousal` and `baselineArousal`. Backed by the existing mood participant infrastructure. This follows the accessor pattern established by `SituationalPersonalityParticipant.MoodAccessor`.

**Competition-group accessor.** A `Supplier<Map<String, Set<String>>>` returning per-output-node competition-group membership: for each CAPS output node ID, the set of output node IDs it competes with. Backed by `CapsEngine.topology().competitionGroups()`. The topology is static (loaded from YAML, unchanged at runtime), so a `Supplier` that captures the engine reference is sufficient. Required by §5.3's render-time competition check. The `cognition` module already depends on `caps-api` (via `CapsEngine` in `EmotionRegulationTickParticipant`, `CognitionCore`, `CognitivePipelineBuilder`), so no new module dependency is introduced.

**Wiring.** `CognitionCore.promptSectionsInternal()` (currently line ~1198: `new BehavioralPromptSection(mindMapStore, gutFeelingParticipant)`) adds the three accessors as constructor arguments. The classification accessor binds to `appraisalTickParticipant::freshInputActivations`. The mood accessor binds to a function composing `moodOrchestrator.currentMoodState()` and `moodBaseline`. The competition-group accessor binds to a supplier derived from `capsEngine.topology()`.

## 9. Testing

### 9.1 Unit Tests

- `HabitReliabilityComputerTest`: cosine similarity, formula composition, arousal gate, edge cases (empty fingerprint, zero strength, max arousal)
- `SituationFingerprintTest`: serialization round-trip, EMA update, threshold filtering

### 9.2 Integration Tests

- BehavioralSynthesisPhase: verify fingerprint property written alongside existing properties; verify per-experience fingerprint sourcing — when a consolidation batch contains experiences with different dominant-inputs, each BEHAVIORAL node's fingerprint uses only classifications whose dominant-input matches the node's key, not the batch composite
- BehavioralPromptSection: verify two-path rendering, deduplication, competition group capping

### 9.3 Longitudinal Tests

- **Habit formation trajectory:** Repeated similar situations → rising reliability → automatic framing threshold crossed
- **Context discrimination:** Similar but different situations → moderate cosine similarity → pull-toward framing, not automatic
- **Arousal override:** High-arousal situation with established habit → reliability suppressed → deliberative framing
- **Extinction:** Changed outcomes in familiar context → EMA decay → reliability falls → back to deliberative
- **Personality contrast:** Different personality profiles → different arousal baselines → different habit formation/breaking patterns

### 9.4 Empirical Validation

Four limitations identified during review require empirical validation:
1. **Sparsity sensitivity:** Most situations activate 3-5 of ~40 input nodes. Cosine similarity may be insensitive to secondary activation shape. Validate against longitudinal test distributions.
2. **Classifier consistency:** LLM-based classification may produce varying activation vectors for similar situations. Validate that fingerprint EMA averaging smooths this noise.
3. **Granularity:** Contextually different situations (confrontation with stranger vs. close friend) may produce identical activation vectors. Validate whether dominant-input + fingerprint provides sufficient discrimination.
4. **Residual batch effects on CAPS settling:** When multiple graduated experiences from different situational contexts are processed in one consolidation pass, the max-pooled `experienceActivations` vector used for CAPS settling represents a composite, not any single situation. The fingerprint update uses per-experience classifications (§3.2), but the CAPS settling that produces the attractors uses the merged vector. Validate that attractor quality is not degraded by batching — specifically, that the same BEHAVIORAL outcomes emerge regardless of whether experiences are processed in separate passes or batched together.

## References

- Daw, N.D., Niv, Y. & Dayan, P. (2005). Uncertainty-based competition between prefrontal and dorsolateral striatal systems for behavioral control. *Nature Neuroscience*, 8(12), 1704-1711.
- Lee, S.W., Shimojo, S. & O'Doherty, J.P. (2014). Neural computations underlying arbitration between model-based and model-free learning. *Neuron*, 81(3), 687-699.
- Moskovitz, T., Miller, K., Sahani, M. & Botvinick, M. M. (2022). A unified theory of dual-process control. *arXiv:2211.07036*. (Title, authors and year corrected against the arXiv record, 2026-12-12; the earlier title "The minimum description length principle for online continual learning" is not this paper's. The abstract describes minimising the description length of the agent's own behaviour; the model is called MDL-C in the full text.)
- Wood, W. & Neal, D.T. (2007). A new look at habits and the habit-goal interface. *Psychological Review*, 114(4), 843-863.
- Wood, W. & Rünger, D. (2016). Psychology of habit. *Annual Review of Psychology*, 67, 289-314.
- Adriaanse, M.A. et al. (2011). Breaking habits with implementation intentions. *Journal of Experimental Social Psychology*, 47(2), 502-507.
- BehavioralSynthesisPhase — `mindmap-intelligence/src/.../consolidation/BehavioralSynthesisPhase.java`
- BehavioralPromptSection — `cognition/src/.../BehavioralPromptSection.java`
- CapsSettler — `caps-engine/src/.../CapsSettler.java`
- docs/research/2026-11-28-cognitive-model-rationale.md §4.5 — situation classification cache
- docs/specs/issue-406-emergent-behavioral-synthesis/decisions.md — D1-D24 behavioral synthesis decisions
