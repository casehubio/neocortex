# D1 Exploration: Habit/Deliberation Arbiter Architecture

## Approaches Considered

### A: Pre-settling attractor lookup
Query BEHAVIORAL subgraph for attractors matching dominant inputs; if strong single attractor, skip CAPS settling entirely.

**Strengths:** Minimal new infrastructure. Clear architectural boundary. Psychologically grounded — attractor strength IS Daw's model-free Q-value.

**Weaknesses:**
- Binary skip-or-settle decision (Daw uses continuous weighting)
- `dominant-input` as situation key is too coarse — two different situations sharing the same dominant input get the same habit
- Strength alone doesn't capture context specificity — doesn't distinguish "habit that should fire" from "habit that is merely the most common response"

### B: Reliability-weighted blending (Daw-faithful)
Both pathways always run (habit lookup + full CAPS settling). Output is a reliability-weighted blend following Daw's formula.

**Strengths:** Faithful to Daw et al. 2005. Smooth transition, no binary switch.

**Weaknesses:**
- No computational savings — CAPS settling always runs
- Blending two behavioral outputs (attractor node vs settling result) is ill-defined when they produce different response types
- Model-based reliability only known after settling (circularity)

### C: Progressive compilation (ACT-R-inspired)
Track situation→response pairings during consolidation. After N consistent pairings, compile a frozen "habit rule." Three stages: deliberate → procedural → automatic.

**Strengths:** Clean three-phase model. Explicit compilation makes formation observable.

**Weaknesses:**
- Heaviest implementation — new storage, compilation logic, staging mechanism
- Duplicates information already in the BEHAVIORAL subgraph
- Three-phase staging adds complexity without clear benefit over strength-based thresholds

### D: Situation-fingerprinted habit reliability with continuous prompt modulation (Selected)
Reframes the problem: the arbiter is NOT about skipping CAPS settling (regulation settling must always run). Behavioral output comes from the BEHAVIORAL subgraph via BehavioralPromptSection. The question is how crystallised responses should be presented in the prompt.

Three changes:
1. Store full situation fingerprint on BEHAVIORAL nodes (not just dominant-input)
2. Compute habit reliability at tick time (cosine similarity × strength × source-count × arousal gate) — cheap, pre-settling
3. BehavioralPromptSection renders by reliability band: automatic (>0.7), pull-toward (0.3–0.7), deliberative (<0.3)

**Strengths:** Continuous [0,1] signal. Rich context discrimination. No circularity. No new storage mechanism. Maps to all three literature models (Daw, Wood, MDL-C). The LLM IS the deliberation system — prompt framing modulates how automatic the response feels.

## Key Architectural Insight

The critical reframing: regulation settling at tick time serves regulation strategy selection and situational personality evidence — it must always run when there's an appraisal. Behavioral output is a prompt-level concern, not a settling-level concern. The habit system modulates how established patterns are communicated to the LLM, not whether CAPS settling runs.

## Literature Sources

- Daw, Niv & Dayan (2005) — Bayesian posterior variance σ² as uncertainty measure; reliability-weighted arbiter
- Lee, Shimojo & O'Doherty (2014) — Pearce-Hall associability for reliability signals (structurally identical to CAPS precision)
- Wood & Neal (2007) — Context-dependent habit triggering; multimodal cue ensemble; arousal breaks habits
- Wood & Rünger (2016) — Habit strength = frequency × context stability; insensitivity to outcome devaluation
- Moskovitz et al. (2024) — MDL-C: habit formation as compression; KL(π ‖ π₀) as cognitive effort cost
