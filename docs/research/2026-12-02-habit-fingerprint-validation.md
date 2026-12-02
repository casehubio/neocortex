# Habit Fingerprint Empirical Validation

**Date:** 2026-12-02
**Issue:** casehubio/neocortex#1267
**Spec review:** casehubio/neocortex#597 §9.4
**Test class:** `S17HabitFingerprintValidationTest`

## Summary

Four experiments validated the empirical limitations identified in the spec review. Two limitations are **not concerns** in practice: sparsity sensitivity is manageable (cosine similarity discriminates at 0.63–0.85) and EMA convergence is excellent (converges within 5 passes, resists outlier spikes with only 2.4% drop). Two limitations are **confirmed**: the keyword classifier cannot discriminate social context (identical vectors, cosine 1.0), and batched consolidation suppresses minority context attractors entirely (0 social\_threat nodes in batched vs 15 in sequential processing). The granularity limitation is inherent to keyword classification and would require an LLM classifier or additional metadata signals. The batch effect is a design concern in `BehavioralSynthesisPhase` — the max-pooled composite activation vector causes dominant contexts to crowd out weaker ones.

## Experiment 1: Sparsity Sensitivity

### Question

Does cosine similarity on sparse activation vectors (3–5 of 40 input nodes active) discriminate secondary activation patterns, or does the dominant term overwhelm?

### Method

Hand-constructed activation vectors sharing a dominant input (`physical_threat=0.8`) with different secondary patterns:
- Variant A: `powerlessness=0.4`, `social_threat=0.3`
- Variant B: `agency_granted=0.4`, `mastery=0.3`
- Variant C: `betrayal=0.5`, `exclusion=0.4`, `punishment=0.3`

Also tested secondary magnitude scaling (same dominant, one secondary at 0.15 / 0.4 / 0.7).

### Results

| Comparison | Cosine Similarity |
|---|---|
| Dominant-only vs Variant A (2 secondaries) | 0.8480 |
| Dominant-only vs Variant B (2 secondaries) | 0.8480 |
| Variant A vs B (same dominant, different secondaries) | 0.7191 |
| Variant A vs C (2 vs 3 secondaries, all different) | 0.6354 |
| Variant B vs C (2 vs 3 secondaries, all different) | 0.6354 |

**Secondary magnitude scaling:**

| Secondary magnitude | Cosine vs base (powerlessness=0.4) |
|---|---|
| betrayal=0.15 | 0.8791 |
| betrayal=0.40 | 0.8000 |
| betrayal=0.70 | 0.6731 |

### Finding

**NOT A CONCERN.** Cosine similarity provides adequate discrimination across secondary patterns. The similarity range of 0.63–0.85 falls in the useful discrimination zone — different enough to distinguish contexts but not so different that minor activation noise produces false negatives. The dominant term does contribute heavily (bare dominant vs variant: 0.85), but secondaries move the similarity measurably. Higher secondary magnitudes produce more differentiation (0.88 → 0.67), confirming that the signal scales with activation strength.

The `pullBand=0.3` threshold in `HabitConfig` means a context match of 0.63 multiplied by full experience depth (1.0) and strength would still need strength ≥ 0.48 to reach the pull band — a reasonable bar.

## Experiment 2: EMA Convergence Under Classification Noise

### Question

Does EMA averaging (retention=0.85) smooth noisy LLM classifications within 10 passes? How robust is the fingerprint to outlier spikes?

### Method

Defined a "true" activation vector (`physical_threat=0.80`, `powerlessness=0.40`, `social_threat=0.30`). Simulated noisy classifications by perturbing each activation value by ±15% (seeded `Random(42)`). Ran 20 EMA updates and measured cosine similarity to the true vector at each step. Then tested outlier resistance: established a stable fingerprint over 10 passes, injected a single wildly different classification (`mastery=0.9`, `competence_recognition=0.7`, `agency_granted=0.5`), measured the spike damage and recovery.

### Results

**Convergence trajectory:**

| Pass | Cosine to true |
|---|---|
| 1 | 0.9998 |
| 5 | 0.9999 |
| 10 | 0.9999 |
| 20 | 1.0000 |

**Outlier spike resistance:**

| Measurement | Value |
|---|---|
| Pre-spike similarity | 1.0000 |
| Post-spike (1 outlier) | 0.9763 |
| Post-recovery (1 true after spike) | 0.9896 |
| Spike damage (drop) | 0.0237 |

### Finding

**NOT A CONCERN.** The EMA with retention=0.85 converges almost immediately — within the first pass, the fingerprint is already at 0.9998 similarity to the true vector. This is because ±15% perturbation on a 3-dimensional vector is small enough that the perturbed vector already has near-identical direction (the perturbation is multiplicative on each dimension, preserving relative proportions). A single outlier spike causes only a 2.4% drop in similarity, and one true observation recovers most of that damage. With `CbrCachingSituationDecorator` caching identical descriptions and the EMA smoothing what gets through, classifier inconsistency is well-managed at this retention rate.

Note: the convergence is so fast because ±15% noise on proportional values barely changes the direction of the vector. A higher-noise scenario (±50%, or noise that changes which dimensions are active) would be harder, but that level of noise would indicate a classifier failure, not normal variation.

## Experiment 3: Contextual Granularity

### Question

Can the fingerprint system discriminate situations that share CAPS input nodes but differ in social context (e.g. confrontation with stranger vs close friend)?

### Method

Two-part experiment:
1. **Classification level:** Classified "A stranger mocked you in front of everyone" vs "Your best friend mocked you in front of everyone" through `RuleBasedSituationClassifier` and compared activation vectors.
2. **Pipeline level:** Built two separate pipelines, each trained on one context variant for 10 days × 20 experiences/day, then compared the resulting fingerprints.

### Results

**Classification level:**

| Description | Activation vector |
|---|---|
| Stranger mocking | `{social_threat: 0.7}` |
| Friend mocking | `{social_threat: 0.7}` |
| Cosine similarity | 1.0000 |

**Pipeline level:**

| Fingerprint | Value |
|---|---|
| Stranger context | `social_threat:0.70` |
| Friend context | `social_threat:0.70` |
| Cosine similarity | 1.0000 |

### Finding

**CONFIRMED LIMITATION.** The keyword classifier produces identical activation vectors because both descriptions contain the same discriminating keyword ("mocked") and the relationship words ("stranger", "best friend") are not in any input node's vocabulary. The fingerprints are therefore also identical. The fingerprint system cannot discriminate contexts that map to the same CAPS inputs.

**Mitigation options:**
1. **LLM classifier:** `LlmSituationClassifier` would likely produce different activation vectors for these descriptions, as it understands social context semantically. The `CbrCachingSituationDecorator` would cache these distinct classifications.
2. **Metadata signals:** Additional metadata in the experience record (relationship type, social context) could be used as supplementary discriminators in `HabitReliabilityComputer`, beyond the cosine similarity of the CAPS activation vector alone.
3. **Social context inputs:** The topology already has `social_context` input nodes (`perceived_responsiveness`, `power_asymmetry`). An LLM classifier could activate these differently for stranger vs friend scenarios, providing natural discrimination.

## Experiment 4: Batch Effects on CAPS Settling

### Question

Does processing multiple experience types in a single consolidation pass degrade attractor quality compared to sequential processing?

### Method

Two pipelines with the same total experiences (100 threat + 100 social):
- **Batched:** 10 days × (10 threat + 10 social), consolidated together each day
- **Sequential:** 10 days × 10 threat-only (consolidated), then 10 days × 10 social-only (consolidated)

Also tested extreme batching: 4 context types (threat, social, failure, acceptance) with unequal counts (20/20/20/5 per day) over 10 days.

### Results

**Batched vs sequential:**

| Metric | Batched | Sequential |
|---|---|---|
| Total behavioral nodes | 16 | 24 |
| Dominant input diversity | 1 (`physical_threat` only) | 2 (`physical_threat`, `social_threat`) |
| `physical_threat` nodes | 16 (max strength 0.7371) | 9 (max strength 0.5243) |
| `social_threat` nodes | 0 | 15 (max strength 0.3173) |

**Extreme batch (4 contexts):**

| Metric | Value |
|---|---|
| Total behavioral nodes | 28 |
| Dominant inputs present | `physical_threat` only |
| All other contexts | Suppressed — zero attractor diversity |

### Finding

**CONFIRMED — batch effects degrade attractor diversity.** When threat and social experiences are consolidated together, the max-pooled composite activation vector in `BehavioralSynthesisPhase` has `physical_threat` as dominant because its keyword confidences (0.9 for "attacked", 0.8 for "weapon") exceed `social_threat` (0.7 for "mocked"). Every attractor from the batched consolidation gets `dominant-input=physical_threat`, and the per-experience fingerprint filtering in `computeFingerprintVector` only keeps activations matching that dominant. The social context experiences are classified correctly but their attractors never emerge because they're never the dominant input in the composite.

Sequential processing avoids this: when social experiences are consolidated alone, `social_threat` IS the dominant input, and distinct attractors emerge.

**Root cause:** `BehavioralSynthesisPhase` merges all per-experience activations via max-pooling into a single `experienceActivations` vector before settling. The CAPS network settles once on this composite, and attractors reflect the composite — not individual experience types. The per-experience `perExperienceActivations` list is used for fingerprints, but attractor creation/strengthening depends on the composite settling result.

**Mitigation options:**
1. **Per-dominant-input settling:** Group graduated experiences by their dominant classification input, settle CAPS separately for each group, and merge the resulting attractors. This preserves context diversity without changing the consolidation schedule.
2. **Smaller consolidation windows:** More frequent consolidation with fewer experiences per pass would reduce composite averaging. The existing `ConsolidationScheduler` already supports this via `significance-threshold`.
3. **Classification-aware batching:** `BehavioralSynthesisPhase` could partition experiences by dominant input before settling, running separate CAPS passes for each partition. This is architecturally the cleanest solution.

## Conclusions

| Limitation | Status | Severity | Mitigation |
|---|---|---|---|
| Sparsity sensitivity | NOT A CONCERN | — | Cosine similarity at 0.63–0.85 provides adequate discrimination |
| Classifier consistency | NOT A CONCERN | — | EMA converges in <5 passes; outlier spike only 2.4% drop |
| Contextual granularity | CONFIRMED | Medium | LLM classifier would discriminate; keyword classifier cannot |
| Batch effects | CONFIRMED | High | Per-dominant settling or classification-aware batching needed |

The granularity limitation is acceptable for production if `LlmSituationClassifier` is used (which it is in production — `RuleBasedSituationClassifier` is test-only). The batch effect is a real architectural concern that affects production: even with an LLM classifier, mixed-context consolidation passes will produce composite activation vectors where the dominant context crowds out weaker ones. Classification-aware batching in `BehavioralSynthesisPhase` is the recommended mitigation.
