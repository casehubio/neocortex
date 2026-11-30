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
- Habit reliability computation at tick time (pre-settling)
- Situation-aware rendering in BehavioralPromptSection (three-band framing)
- HabitConfig feature toggle and configuration
- Longitudinal test coverage

**Out of scope:**
- Implementation intentions (goal-directed habit overrides) — future extension
- Habit replacement training (explicit counter-habit formation) — future extension
- Cross-system feedback from CBR outcome learning — intentionally excluded (habits are outcome-insensitive)

## 2. Architecture

### 2.1 Data Flow

```
Consolidation time (BehavioralSynthesisPhase):
  Graduated experience → SituationClassifier.classify()
                        → experienceActivations vector
                        → CAPS settle → SettlingResult
                        → Create/update BEHAVIORAL node:
                            - caps-node-id, agent-id, dominant-input (existing key)
                            - strength (EMA, existing)
                            - source-count (existing)
                            - situation-fingerprint (NEW — EMA of experienceActivations)

Tick time (BehavioralPromptSection):
  Current observation → SituationClassifier.classify()
                       → current activation vector
                       → Query BEHAVIORAL nodes by dominant-input + agent-id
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

### 2.2 Relationship to Existing Systems

| System | Relationship |
|---|---|
| BehavioralSynthesisPhase | Extended: persists situation-fingerprint alongside existing properties |
| BehavioralPromptSection | Extended: two-path rendering (habit + tendency) |
| CapsEngine/CapsSettler | Unchanged: regulation settling runs as before |
| EmotionRegulationTickParticipant | Unchanged: independent of behavioral output |
| CbrCachingSituationDecorator | Unchanged: engineering cache for classification (§4.5 of rationale) |
| SituationClassifier | Consumer only: provides activation vector, not modified |
| selectForPrompt() | Unchanged: continues to mark global tendency top-K |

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

`smoothstep(x) = 3x² − 2x³` for x ∈ [0, 1], clamped outside. Existing pattern in CAPS (EmotionMapper threshold ramps).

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

## 5. Prompt Rendering

### 5.1 Two-Path Rendering

BehavioralPromptSection runs two query paths:

**Path 1 — Tendency (existing):** Query prompt-eligible BEHAVIORAL nodes. Render with existing framing ("deeply ingrained" / "noticeable" / "emerging"). Unchanged.

**Path 2 — Habit (new, only when classification available):** Query BEHAVIORAL nodes matching the current classification's dominant input (the single highest-activation input node) for this agent, regardless of prompt-eligible. If the classification produces multiple inputs above 0.5, query each dominant input separately and merge results (OR semantics). Compute habit reliability per node. Render by band.

### 5.2 Rendering Bands

| Reliability | Band | Framing | Psychological state |
|---|---|---|---|
| > 0.7 | Automatic | "Without thinking, you [response] — this is automatic, a pattern from many similar moments" | Daw: model-free dominance |
| 0.3–0.7 | Pull-toward | "You feel a familiar pull toward [response] — you've been here before" | Transitional zone |
| < 0.3 | (not rendered as habit) | Falls through to tendency path if prompt-eligible | Daw: model-based dominance |

### 5.3 Competition Group Interaction

If a habit node shares a competition group (from `CapsEngine.topology()`) with a prompt-eligible tendency node that has higher strength, the habit is competition-capped: its rendering stays at the pull-toward band — never automatic. Detection: for each habit node, look up its `caps-node-id` in the topology's competition groups, then check whether any prompt-eligible node from Path 1 has a `caps-node-id` in the same group with higher strength. Rendered as: "You feel a pull toward [response], though your stronger tendency is toward [winner]."

This reflects psychological reality: deeply ingrained habits create tension with more recently dominant responses, but shouldn't override the competition mechanism that represents current behavioral assessment.

### 5.4 Deduplication

If a node appears in both paths, habit framing takes precedence (more situationally specific). Habit entries render before personality tendencies in the prompt (higher behavioral salience).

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

## 8. Module Changes

| Change | Module | Rationale |
|---|---|---|
| Persist situation-fingerprint property | `mindmap-intelligence` (BehavioralSynthesisPhase) | Vector already computed; persist instead of discarding |
| Component-wise EMA update of fingerprint | `mindmap-intelligence` (BehavioralSynthesisPhase) | Same update path as strength EMA |
| `HabitReliabilityComputer` (pure static utility) | `cognition` | Consumer is BehavioralPromptSection |
| Situation-aware two-path rendering | `cognition` (BehavioralPromptSection) | Extension of existing rendering |
| `HabitConfig` record | `cognition-api` | Config records live in API module |
| PipelineTrace emission | `cognition` (CognitionCore) | Existing observability infrastructure |

**Dependency changes:** BehavioralPromptSection gains constructor dependencies on a classification data accessor (for the current activation vector) and a mood state accessor (for arousal). Follows existing injection pattern — BehavioralPromptSection already takes MindMapStore and GutFeelingParticipant. CognitionCore's `promptSectionsInternal()` wires the additional dependencies.

## 9. Testing

### 9.1 Unit Tests

- `HabitReliabilityComputerTest`: cosine similarity, formula composition, arousal gate, edge cases (empty fingerprint, zero strength, max arousal)
- `SituationFingerprintTest`: serialization round-trip, EMA update, threshold filtering

### 9.2 Integration Tests

- BehavioralSynthesisPhase: verify fingerprint property written alongside existing properties
- BehavioralPromptSection: verify two-path rendering, deduplication, competition group capping

### 9.3 Longitudinal Tests

- **Habit formation trajectory:** Repeated similar situations → rising reliability → automatic framing threshold crossed
- **Context discrimination:** Similar but different situations → moderate cosine similarity → pull-toward framing, not automatic
- **Arousal override:** High-arousal situation with established habit → reliability suppressed → deliberative framing
- **Extinction:** Changed outcomes in familiar context → EMA decay → reliability falls → back to deliberative
- **Personality contrast:** Different personality profiles → different arousal baselines → different habit formation/breaking patterns

### 9.4 Empirical Validation

Three limitations identified during review (D7) require empirical validation:
1. **Sparsity sensitivity:** Most situations activate 3-5 of ~40 input nodes. Cosine similarity may be insensitive to secondary activation shape. Validate against longitudinal test distributions.
2. **Classifier consistency:** LLM-based classification may produce varying activation vectors for similar situations. Validate that fingerprint EMA averaging smooths this noise.
3. **Granularity:** Contextually different situations (confrontation with stranger vs. close friend) may produce identical activation vectors. Validate whether dominant-input + fingerprint provides sufficient discrimination.

## References

- Daw, N.D., Niv, Y. & Dayan, P. (2005). Uncertainty-based competition between prefrontal and dorsolateral striatal systems for behavioral control. *Nature Neuroscience*, 8(12), 1704-1711.
- Lee, S.W., Shimojo, S. & O'Doherty, J.P. (2014). Neural computations underlying arbitration between model-based and model-free learning. *Neuron*, 81(3), 687-699.
- Moskovitz, T. et al. (2024). The minimum description length principle for online continual learning (MDL-C). *arXiv:2211.07036*.
- Wood, W. & Neal, D.T. (2007). A new look at habits and the habit-goal interface. *Psychological Review*, 114(4), 843-863.
- Wood, W. & Rünger, D. (2016). Psychology of habit. *Annual Review of Psychology*, 67, 289-314.
- Adriaanse, M.A. et al. (2011). Breaking habits with implementation intentions. *Journal of Experimental Social Psychology*, 47(2), 502-507.
- BehavioralSynthesisPhase — `mindmap-intelligence/src/.../consolidation/BehavioralSynthesisPhase.java`
- BehavioralPromptSection — `cognition/src/.../BehavioralPromptSection.java`
- CapsSettler — `caps-engine/src/.../CapsSettler.java`
- docs/research/2026-11-28-cognitive-model-rationale.md §4.5 — situation classification cache
- docs/specs/issue-406-emergent-behavioral-synthesis/decisions.md — D1-D24 behavioral synthesis decisions
