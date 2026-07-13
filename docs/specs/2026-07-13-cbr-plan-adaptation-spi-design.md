# CBR Plan Adaptation SPI — Design Spec

**Issue:** casehubio/neocortex#85
**Date:** 2026-07-13
**Status:** Approved

## Problem

The CBR cycle has four phases: Retain, Retrieve, Reuse, Revise. Neocortex implements Retain (`CbrCaseRetainObserver`), Retrieve (`CbrCaseMemoryStore` + decorator chain), and Revise (`recordOutcome` + EMA confidence). **Reuse is missing.** Retrieved plans pass unchanged to routing strategies.

Today, `CbrAgentRoutingStrategy.analyseExperiences()` does primitive inline adaptation — filtering steps by current capability, checking worker eligibility, computing weighted success rates. This logic is scattered, incomplete, and closed to extension. Different consumers (engine routing, clinical AE escalation) need different adaptation strategies.

## Solution

A `PlanAdapter` SPI in `memory-api` that transforms a retrieved `PlanCbrCase` into an `AdaptedPlan` for the current case context. The SPI operates on a single retrieved plan per invocation. Cross-plan structural analysis is a separate concern (tracked in other issues).

### Position in the data flow

```
retrieveSimilar() → [reranking] → [outcome weighting] → [tracking]
    → PlanAdapter.adapt() ← NEW
    → map to RetrievedExperience → routing strategies
```

The adapter sits between retrieval (storage-layer concern) and consumption (routing-layer concern). It is NOT a `@Decorator` on `CbrCaseMemoryStore` — it's a separate SPI called by the consumer between retrieval and consumption. Reasons:
1. The decorator chain doesn't know the case type (would require downcasting)
2. Adaptation is a domain operation, not a storage operation
3. The adapter needs current case features, which aren't in the `retrieveSimilar()` signature

### Responsibility separation

- **Adapter**: transforms plan structure — substitute workers, adjust priorities, add/remove steps
- **Routing strategy**: selects a worker from the adapted steps for the current capability

## SPI Contract

### PlanAdapter

```java
package io.casehub.neocortex.memory.cbr;

@FunctionalInterface
public interface PlanAdapter {
    AdaptedPlan adapt(ScoredCbrCase<PlanCbrCase> retrieved,
                      Map<String, FeatureValue> currentFeatures);
}
```

The context parameter is the current case's feature map — the same data that drove retrieval. Engine-specific context (available workers, trust scores, capability registry) is injected by the implementation via CDI, not passed through the SPI method. This keeps the SPI in Tier 1 (zero engine deps).

### AdaptedPlan

```java
public record AdaptedPlan(
    List<AdaptedStep> steps
) {
    public AdaptedPlan {
        Objects.requireNonNull(steps, "steps");
        steps = List.copyOf(steps);
    }
}
```

### AdaptedStep

```java
public record AdaptedStep(
    String bindingName,
    String capabilityName,
    String workerName,
    int priority,
    Map<String, Object> parameters,
    AdaptationAction action,
    String reason
) {
    public AdaptedStep {
        Objects.requireNonNull(bindingName, "bindingName");
        Objects.requireNonNull(capabilityName, "capabilityName");
        if (priority < 0) throw new IllegalArgumentException("priority must be >= 0");
        parameters = parameters != null ? Map.copyOf(parameters) : Map.of();
        Objects.requireNonNull(action, "action");
        // workerName nullable (REMOVED steps)
        // reason nullable (RETAINED steps)
    }
}
```

### AdaptationAction

```java
public enum AdaptationAction {
    RETAINED,       // kept unchanged from original
    SUBSTITUTED,    // worker or capability changed
    BOOSTED,        // priority increased (lower number = higher priority)
    SUPPRESSED,     // priority decreased
    ADDED,          // new step not in original plan
    REMOVED         // original step dropped
}
```

### AdaptationTrace

Audit record analogous to `CbrRetrievalTrace`:

```java
public record AdaptationTrace(
    String traceId,
    String sourceCaseId,
    double sourceScore,
    List<AdaptedStep> steps,
    Map<String, FeatureValue> currentFeatures,
    Instant timestamp
) {
    public AdaptationTrace {
        Objects.requireNonNull(traceId, "traceId");
        Objects.requireNonNull(steps, "steps");
        steps = List.copyOf(steps);
        Objects.requireNonNull(currentFeatures, "currentFeatures");
        currentFeatures = Map.copyOf(currentFeatures);
        Objects.requireNonNull(timestamp, "timestamp");
        // sourceCaseId nullable (when caseId unavailable)
    }
}
```

### CbrAdaptationRecorded

CDI event fired after adaptation, for observability:

```java
public record CbrAdaptationRecorded(AdaptationTrace trace) {
    public CbrAdaptationRecorded {
        Objects.requireNonNull(trace, "trace");
    }
}
```

No dedicated `AdaptationTracker` SPI — the CDI event is sufficient. If persistent tracking becomes needed, it follows the `memory-cbr-tracking` pattern.

## Default Implementation

```java
@DefaultBean
@ApplicationScoped
public class NoOpPlanAdapter implements PlanAdapter {
    @Override
    public AdaptedPlan adapt(ScoredCbrCase<PlanCbrCase> retrieved,
                             Map<String, FeatureValue> currentFeatures) {
        return new AdaptedPlan(
            retrieved.cbrCase().planTrace().stream()
                .map(t -> new AdaptedStep(
                    t.bindingName(), t.capabilityName(), t.workerName(),
                    t.priority(), t.parameters(),
                    AdaptationAction.RETAINED, null))
                .toList()
        );
    }
}
```

Zero behavioral change by default. Existing consumers work without adaptation until they provide an implementation.

## Plan Quality Scoring

The issue mentions "this plan succeeded 4/5 times for similar cases" as a retrieval ranking signal. This is already implemented:

- `CbrOutcome.adjustConfidence()` — EMA tracks per-case quality
- `OutcomeWeightingCbrCaseMemoryStore` `@Decorator @Priority(65)` — modulates retrieval scores by confidence

A plan with 4/5 success rate has high confidence → higher retrieval rank. No additional work needed in this issue.

Per-step quality across multiple plans (cross-plan structural analysis) is tracked in separate issues (#88).

## Module Placement

| Type | Module | Package |
|------|--------|---------|
| `PlanAdapter` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `AdaptedPlan` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `AdaptedStep` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `AdaptationAction` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `AdaptationTrace` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `CbrAdaptationRecorded` | `memory-api` | `io.casehub.neocortex.memory.cbr` |
| `NoOpPlanAdapter` | `memory` | `io.casehub.neocortex.memory.cbr.runtime` |
| Contract tests | `memory-testing` | `io.casehub.neocortex.memory.cbr.testing` |

## Testing Strategy

### Contract tests in memory-testing

`PlanAdapterContractTest` — abstract base class that implementations extend:

1. **retained_steps_when_no_adaptation_needed** — all steps RETAINED with null reason
2. **adapted_plan_preserves_step_order** — step ordering matches original
3. **adapted_plan_immutable** — steps list is unmodifiable
4. **null_retrieved_case_rejected** — NPE on null input
5. **null_features_rejected** — NPE on null features
6. **empty_plan_trace_produces_empty_steps** — edge case

### NoOpPlanAdapter unit tests in memory/

1. **noOp_retains_all_steps** — all steps RETAINED, null reasons
2. **noOp_preserves_step_fields** — bindingName, capabilityName, workerName, priority, parameters all round-trip
3. **noOp_empty_trace** — empty plan trace → empty steps

### Value type tests in memory-api

1. **AdaptedStep validation** — null bindingName rejected, negative priority rejected, null action rejected, null workerName allowed (REMOVED), null reason allowed (RETAINED)
2. **AdaptedPlan immutability** — steps list is defensively copied
3. **AdaptationTrace immutability** — steps and features defensively copied
4. **AdaptationAction coverage** — all enum values accessible

## Downstream Integration

### Engine (casehubio/engine#727)

`CbrRetrievalService` wires `PlanAdapter` between retrieval and mapping:

```
retrieveSimilar() → planAdapter.adapt(each) → map AdaptedPlan → RetrievedExperience
```

Engine provides a real `PlanAdapter` implementation that injects `CapabilityRegistry`, `TrustScoreSource`, etc. `CbrAgentRoutingStrategy.analyseExperiences()` refactored to consume adapted steps.

### Clinical (casehubio/clinical#118)

Clinical provides its own `PlanAdapter` for AE escalation plans — different adaptation logic (regulatory steps, escalation rules).

## Out of Scope

- Engine-side `PlanAdapter` implementation (casehubio/engine#727)
- Cross-plan structural analysis / ensemble adaptation (#88)
- Persistent adaptation tracking storage (follow-on if needed)
- `ReactivePlanAdapter` — add when a reactive consumer needs it (same pattern as `ReactiveCbrCaseMemoryStore`)
