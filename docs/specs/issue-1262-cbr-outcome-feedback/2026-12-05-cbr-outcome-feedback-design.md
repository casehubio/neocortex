# Cross-System Feedback from CBR Outcome Learning to Habit System

**Issue:** casehubio/neocortex#1262
**Date:** 2026-12-05
**Deferred from:** #597 (habit/deliberation dual-process action selection)
**Literature:** Daw, Niv & Dayan (2005); Botvinick, Braver, Barch & Carter (2001); Pearce & Hall (1980); Wood & Rünger (2016)

## 1. Overview

The CBR outcome signal — computed by `ClassificationOutcomeEvaluator.evaluate()` after each CAPS settling during consolidation — is recorded but never consumed. This design adds two indirect feedback pathways from CBR outcomes to the habit system, preserving the core psychological constraint that established habits are outcome-insensitive (Wood & Rünger 2016).

### 1.1 Key Constraint

Habits persist after outcome devaluation — the character must actually re-experience the situation and produce a different response for the habit to weaken. Direct modulation of habit reliability by CBR outcomes is ruled out. Both pathways operate indirectly: one modulates how much new re-experiences reinforce the habit (formation speed), the other modulates when deliberation overrides the habit (arousal threshold).

### 1.2 Scope

**In scope:**
- `context-outcome-ema` property on BEHAVIORAL nodes (outcome signal storage)
- Formation speed modulation via boosted-strength scaling in `BehavioralSynthesisPhase`
- Arousal threshold modulation via onset reduction in `BehavioralPromptSection`
- Config parameters on `BehavioralSynthesisConfig` and `HabitConfig`
- Feature toggle (opt-in, default disabled)
- Spike test retained as regression coverage

**Out of scope:**
- Cross-context generalisation (stimulus generalisation across dominant inputs)
- Per-pathway toggles (single toggle gates both)
- Modulation curve alternatives (linear validated by spike)

## 2. Architecture

### 2.1 Data Flow

```
Consolidation time (BehavioralSynthesisPhase.run()):
  For each partition (by dominant-input):
    1. Read existing context-outcome-ema from BEHAVIORAL nodes
       matching this dominant-input + agent-id
       (absent = 1.0 — optimistic prior, D6)

    2. CAPS settle → SettlingResult (existing)

    3. createOrStrengthenAttractor():
       Modulate formation speed (D1, D2):
         outcomeModulation = cautionFloor + outcomeEma × (1 - cautionFloor)
         modulatedStrength = boostedStrength × outcomeModulation
         newStrength = currentStrength × retention + modulatedStrength × (1 - retention)
       Write updated attractor to MindMap (existing)

    4. Record CBR outcome (existing):
       successRate = convergenceFactor × attractorFactor (D5)

    5. Update context-outcome-ema on all BEHAVIORAL nodes
       sharing this dominant-input + agent-id (D7):
       newEma = oldEma × outcomeEmaRetention + successRate × (1 - outcomeEmaRetention)

Render time (BehavioralPromptSection.renderHabitPath()):
  For each matched habit candidate:
    1. Read context-outcome-ema from BEHAVIORAL node (absent = no modulation)
    2. Compute effective arousal onset (D1, D2):
       effectiveOnset = arousalOnset - (1 - outcomeEma) × maxOnsetReduction
    3. Pass effectiveOnset to HabitReliabilityComputer.compute()
       (via modified ArousalContext or onset parameter)
```

### 2.2 Timing: One-Pass Delay (D7)

Formation speed modulation reads the EMA accumulated from PREVIOUS passes. The current pass's outcome updates the EMA AFTER attractor creation. This avoids circular dependency (outcome affecting its own formation) and mirrors learning: act, observe, adjust future behaviour.

### 2.3 Relationship to Existing Systems

| System | Relationship |
|---|---|
| `BehavioralSynthesisPhase` | Extended: reads `context-outcome-ema` before attractor loop, modulates boosted strength, writes EMA after CBR outcome recording |
| `BehavioralPromptSection` | Extended: reads `context-outcome-ema` from matched habits, computes effective arousal onset |
| `HabitReliabilityComputer` | Extended: accepts onset override or context outcome parameter |
| `ClassificationOutcomeEvaluator` | Unchanged: `successRate` formula reused as-is (D5) |
| `CbrCachingSituationDecorator` | Unchanged: CBR classification cache unaffected |
| `CbrRecordStore` | Unchanged: outcome recording continues to work via existing `recordOutcome()` |
| `SearchBudgetTickParticipant` | Unchanged: `pathologicalThreshold` is independent (arousal + habituation failure, not outcome history) |
| `HabitConfig` | Extended: gains `maxOnsetReduction` parameter |
| `BehavioralSynthesisConfig` | Extended: gains `outcomeEmaRetention`, `cautionFloor`, `outcomeFeedbackEnabled` |

## 3. Outcome Signal

### 3.1 Source

The outcome signal is `CbrOutcome.successRate()` from `ClassificationOutcomeEvaluator.evaluate(SettlingResult, Instant)`:

```
successRate = convergenceFactor × attractorFactor
```

Where:
- `convergenceFactor`: CONVERGED = 1.0, OSCILLATION = 0.7, MAX_ITERATIONS = 0.1
- `attractorFactor`: max attractor strength from the settling result

This captures both dimensions of CAPS performance: convergence quality (did the network reach a stable state?) and attractor strength (did it produce a clear behavioural signal?). Reused from the existing CBR outcome recording — no new formula (D5).

### 3.2 Storage

Property `context-outcome-ema` on BEHAVIORAL nodes. Scoped by existing `dominant-input` + `agent-id` properties (D3). One EMA per dominant-input per agent.

### 3.3 EMA Update

Component-wise exponential moving average with retention 0.8 (D4):

```
newEma = oldEma × 0.8 + successRate × 0.2
```

Initial value: 1.0 (optimistic prior — no modulation until evidence accumulates, D6).

Convergence: all-bad outcomes (successRate ~0.1) reach ~0.12 by pass 20. Mixed outcomes (60/40 good/bad) stabilise around ~0.57. Same timescale as habit formation (habitThreshold=10).

## 4. Formation Speed Modulation

### 4.1 Mechanism

Scale the boosted strength input to the EMA by an outcome factor before the attractor strength update:

```java
double outcomeEma = readContextOutcomeEma(existingNode); // 1.0 if absent
double outcomeModulation = cautionFloor + outcomeEma * (1 - cautionFloor);
double modulatedStrength = boostedStrength * outcomeModulation;
double newStrength = Math.min(1.0,
    currentStrength * emaRetention + modulatedStrength * (1 - emaRetention));
```

### 4.2 Why Not EMA Retention Modulation

The spike test (`formationSpeedModulation_retentionOnlyIsWeak`) demonstrated that modulating the EMA retention parameter only affects convergence speed, not the asymptotic value. After 25 passes, the difference between good and bad outcomes was 0.38% — negligible. The EMA always converges to `boostedStrength` regardless of retention.

Boosted-strength scaling modulates the ASYMPTOTIC VALUE: with `cautionFloor=0.5`, bad outcomes cap the asymptote at 50% of good outcomes (0.4500 vs 0.9000 after 15 passes).

### 4.3 Integration Point

In `BehavioralSynthesisPhase.createOrStrengthenAttractor()`, between the existing reinforcement boost computation and the EMA strength update. For existing attractors, `outcomeEma` is read from the node's stored property. For new attractors, absent = 1.0 (no modulation on first creation).

### 4.4 Outcome-Insensitivity

This modulation operates during re-experiencing (each consolidation pass processes new graduated experiences). The existing stored strength is preserved through EMA retention — only the INCOMING reinforcement signal is discounted. An established habit that stops being re-experienced retains its strength indefinitely. This is Pearce & Hall (1980) associability: the learning rate itself is modulated by prediction error, not the learned value.

## 5. Arousal Threshold Modulation

### 5.1 Mechanism

At render time, lower the effective arousal onset based on the aggregate `context-outcome-ema` from matched BEHAVIORAL nodes:

```java
double outcomeEma = aggregateOutcomeEma(matchedHabits); // 1.0 if no property
double effectiveOnset = config.arousalOnset()
    - (1 - outcomeEma) * config.maxOnsetReduction();
```

This feeds into the existing arousal gate formula in `HabitReliabilityComputer.compute()`:

```
arousalGate = 1 - smoothstep((arousalDelta - effectiveOnset) / arousalWidth)
```

### 5.2 Integration Point

In `BehavioralPromptSection.renderHabitPath()`, after querying BEHAVIORAL habit candidates and before computing reliability. The `context-outcome-ema` is already available on the queried nodes. The aggregate is the minimum EMA across matched habits sharing the same dominant input (conservative — if any attractor in this context has poor outcomes, the whole context gets lower onset).

### 5.3 Interaction with Existing Arousal Gate

The existing arousal gate responds to CURRENT arousal state (from appraisal). The onset reduction shifts WHERE the gate activates — the character is more vigilant at BASELINE in contexts with poor outcome history, independent of current emotional state. At zero arousal, the onset modulation has no effect (the gate is 1.0 regardless). This is the ACC conflict monitoring model (Botvinick 2001): sustained vigilance based on accumulated conflict, separate from moment-to-moment arousal.

### 5.4 `HabitReliabilityComputer.compute()` Change

Add an optional `contextOutcomeEma` parameter (default 1.0 for backward compatibility). The arousal gate formula becomes:

```java
double effectiveOnset = config.arousalOnset()
    - (1 - contextOutcomeEma) * maxOnsetReduction;
double arousalGate = 1.0 - smoothstep(
    (arousal.delta() - effectiveOnset) / config.arousalWidth());
```

Where `maxOnsetReduction` comes from `HabitConfig`. The existing 4-parameter `compute()` overload remains for backward compatibility.

## 6. Configuration

### 6.1 BehavioralSynthesisConfig Extensions

```java
@WithDefault("false")
boolean outcomeFeedbackEnabled();

@WithDefault("0.8")
double outcomeEmaRetention();

@WithDefault("0.5")
double cautionFloor();
```

Property prefix: `casehub.mindmap.consolidation.behavioral.*`

### 6.2 HabitConfig Extension

```java
double maxOnsetReduction  // default 0.15 via HabitConfig.defaults()
```

Per-agent override via `HabitDefaults` (existing pattern from `CognitiveDefaults`).

### 6.3 Toggle Semantics

When `outcomeFeedbackEnabled=false` (default):
- No `context-outcome-ema` properties are written to BEHAVIORAL nodes
- Formation speed modulation is a no-op (`outcomeModulation = 1.0`)
- Arousal threshold modulation is a no-op (property absent → no onset reduction)

Both pathways activate or deactivate together via one toggle. The arousal pathway gracefully degrades: absent property = no modulation = backward compatible.

## 7. Combined Effect

Spike-validated combined table (15 passes, settled=0.6, cautionFloor=0.5, maxOnsetReduction=0.15, arousal delta=0.15):

| Outcome EMA | Strength | Reliability | Band | Context |
|---|---|---|---|---|
| 1.0 | 0.9000 | 0.9000 | automatic | stable |
| 0.7 | 0.7650 | 0.7650 | automatic | mostly good |
| 0.5 | 0.6750 | 0.6750 | pull-toward | mixed |
| 0.3 | 0.5850 | 0.5850 | pull-toward | mostly bad |
| 0.0 | 0.4500 | 0.4500 | pull-toward | volatile |

Smooth gradient from automatic to pull-toward. No discontinuities. The two mechanisms compound proportionally.

## 8. Testing

### 8.1 Spike Test (retained)

`OutcomeFeedbackSpikeTest` — 7 tests covering:
- Formation speed with boosted-strength scaling (convergence profile)
- Caution floor parameter sweep
- Retention-only baseline (demonstrates weakness)
- Arousal onset modulation (band differentiation)
- Arousal reliability comparison
- Combined effect (both pathways)
- Outcome EMA convergence profile

### 8.2 Unit Tests (new)

- `BehavioralSynthesisPhase`: outcome EMA write after settling, formation modulation reads stored EMA, absent property = no modulation, toggle disabled = no writes
- `BehavioralPromptSection`: arousal onset reduction from outcome EMA, absent property = no modulation, aggregate across matched habits
- `HabitReliabilityComputer`: compute with contextOutcomeEma parameter, backward compatibility of existing overload

### 8.3 Longitudinal Test (new)

Add to `cognition-longitudinal`:
- Scenario: agent in a volatile context (oscillating CAPS outcomes) vs stable context
- Verify: volatile context habits form slower AND render in lower reliability bands
- Verify: switching from volatile to stable outcomes → EMA recovers → formation speed normalises

## References

- `BehavioralSynthesisPhase.java` — formation speed integration point
- `BehavioralPromptSection.java` — arousal threshold integration point
- `HabitReliabilityComputer.java` — arousal gate formula
- `ClassificationOutcomeEvaluator.java` — outcome signal source
- `CbrCachingSituationDecorator.java` — CBR classification cache (unchanged)
- `OutcomeFeedbackSpikeTest.java` — spike validation
- `docs/specs/issue-597-habit-deliberation-dual-process/2026-11-30-habit-deliberation-dual-process-design.md` — parent design
- Daw, Niv & Dayan (2005) — model-based/model-free arbitration
- Botvinick, Braver, Barch & Carter (2001) — ACC conflict monitoring
- Pearce & Hall (1980) — associability as learning rate modulation
- Wood & Rünger (2016) — habit outcome-insensitivity
- Issue #1262 — this issue
- Issue #597 — habit/deliberation dual-process (parent)
- Issue #1267 — habit fingerprint validation (sibling, informs #1262 status comment)
- Issue #1277 — classification-aware batching (prerequisite)
