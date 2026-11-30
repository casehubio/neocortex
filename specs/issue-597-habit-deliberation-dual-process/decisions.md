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
