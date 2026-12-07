# Cold-Start Seeding

**Issue:** casehubio/neocortex#1254
**Date:** 2026-12-07
**Status:** Design

## Problem

An agent with a cognitive profile but no interaction history has empty stores. The `CognitiveGraphGenerator` (#1305) can populate stores from a disposition profile, but nothing calls it automatically. Every host must wire seeding manually — and most don't, so agents are flat on first contact.

A second gap: agents have no mechanism for domain-specific goals. The 4 drive-seed goals ("Understand new things", "Be effective at what I do") are generic. Issue #543 proposes affinity profiles for domain preferences, but the YAML schema and seeding path don't exist.

## Solution

Three changes:

1. **ColdStartSeeder SPI** in cognition-api — a `@FunctionalInterface` that CognitionCore calls on first tick for a new agent when stores are empty.
2. **Auto-trigger in CognitionCore.tick()** — per-agent detection, config-gated (`casehub.cognition.cold-start.enabled`, default true).
3. **Affinity profile YAML** in cognitive profile files — parsed into `CognitiveDefaults`, seeded as GOAL nodes supplementing drive seeds.

## Architecture

### ColdStartSeeder SPI

```java
// cognition-api
@FunctionalInterface
public interface ColdStartSeeder {
    SeedResult seed(String agentId, String tenantId);
}
```

```java
// cognition-api
public record SeedResult(
    int memoriesCreated,
    int cognitiveNodesCreated,
    int behaviouralNodesCreated,
    int affectPointsCreated,
    int driveSeedsCreated,
    int affinityGoalsCreated,
    boolean alreadySeeded
) {
    public static final SeedResult ALREADY_SEEDED =
        new SeedResult(0, 0, 0, 0, 0, 0, true);

    public static final SeedResult NOTHING_TO_SEED =
        new SeedResult(0, 0, 0, 0, 0, 0, false);
}
```

The SPI is intentionally narrow — agentId and tenantId only. The implementation resolves everything else (CognitiveDefaults, stores, CapsEngine) via its own CDI injections. This keeps the SPI stable as the generator evolves.

### Detection in CognitionCore

In `CognitionCore.tick()`, before the normal tick pipeline:

```
if (coldStartSeeder != null
        && !agentView.coldStartChecked()
        && coldStartEnabled) {
    var result = coldStartSeeder.seed(agentId, tenantId);
    agentView.markColdStartChecked();
    if (!result.alreadySeeded() && result.memoriesCreated() > 0) {
        log("Cold-start seeded agent %s: %d memories, %d nodes",
            agentId, result.memoriesCreated(),
            result.cognitiveNodesCreated());
    }
}
```

The `coldStartChecked` flag on `AgentView` is volatile — once checked for an agent, it never checks again for that agent in this core's lifetime. The `alreadySeeded()` check inside the generator provides cross-process idempotency (checks the store for `provenance=cognitive-seeding` markers).

**Config:** `casehub.cognition.cold-start.enabled` (boolean, default true). `CognitionConfig` gains a `coldStartEnabled()` field (boolean, default true). The builder passes it through. The factory reads it from the config and passes it to the builder. The property follows the existing `casehub.cognition.*` namespace.

### ColdStartSeeder Implementation (memory-seeding)

```java
// memory-seeding
@ApplicationScoped
public class CognitiveGraphColdStartSeeder implements ColdStartSeeder {

    @Inject Instance<CognitiveDefaultsRegistry> defaultsRegistry;  // or EffectiveCognitiveDefaults
    @Inject Instance<MindMapStore> mindMapStore;
    @Inject Instance<CaseMemoryStore> memoryStore;
    @Inject Instance<CapsEngine> capsEngine;
    @Inject Instance<SessionPipeline> pipeline;

    @Override
    public SeedResult seed(String agentId, String tenantId) {
        if (!defaultsRegistry.isResolvable() || !mindMapStore.isResolvable()
                || !memoryStore.isResolvable() || !capsEngine.isResolvable()) {
            return SeedResult.NOTHING_TO_SEED;
        }

        var defaults = defaultsRegistry.get().forAgentOrDefaults(tenantId, agentId);
        var disposition = defaults.dispositionAxes();
        if (disposition == null) {
            return SeedResult.NOTHING_TO_SEED;
        }

        var request = new GenerationRequest(
                agentId, tenantId, defaults, disposition,
                mindMapStore.get(), memoryStore.get(), capsEngine.get(),
                pipeline.isResolvable() ? pipeline.get() : null,
                GenerationConfig.defaults());

        var result = new CognitiveGraphGenerator().generate(request);
        if (result.memoriesCreated() == 0 && result.cognitiveNodesCreated() == 0) {
            return SeedResult.ALREADY_SEEDED;
        }

        // Affinity goal seeding — supplementary to drive seeds
        int affinityGoals = 0;
        if (defaults.affinityProfile() != null) {
            affinityGoals = seedAffinityGoals(agentId, tenantId,
                    defaults.affinityProfile(), mindMapStore.get());
        }

        return new SeedResult(
                result.memoriesCreated(),
                result.cognitiveNodesCreated(),
                result.behaviouralNodesCreated(),
                result.affectPointsCreated(),
                result.driveSeedsCreated(),
                affinityGoals,
                false);
    }
}
```

### Affinity Profile YAML (#543)

New section in cognitive profile YAML:

```yaml
agentId: bold-strategist

descriptor:
  # ... existing ...

affinities:
  seeded:
    - domain: mastery-and-competence
      subdomain: intellectual-competence
      strength: 0.8
    - domain: creative-expression
      strength: 0.6
      content: "Express ideas through unconventional formats"
  reward-profile:
    feedback-speed: fast      # fast | moderate | slow
    novelty-demand: high      # high | moderate | low
    mastery-satisfaction: high # high | moderate | low
```

**Parsed into:**

```java
// cognitive-index
public record AffinityProfile(
    List<SeededAffinity> seeded,
    @Nullable RewardProfile rewardProfile
) {
    public AffinityProfile {
        seeded = seeded != null ? List.copyOf(seeded) : List.of();
    }

    public static final AffinityProfile EMPTY =
        new AffinityProfile(List.of(), null);
}

public record SeededAffinity(
    String domain,
    @Nullable String subdomain,
    double strength,
    @Nullable String content
) {
    public SeededAffinity {
        if (strength < 0 || strength > 1)
            throw new IllegalArgumentException("strength must be in [0, 1]");
        Objects.requireNonNull(domain, "domain");
    }
}

public record RewardProfile(
    String feedbackSpeed,   // fast | moderate | slow
    String noveltyDemand,   // high | moderate | low
    String masterySatisfaction // high | moderate | low
) {}
```

`CognitiveDefaults` gains an `affinityProfile()` accessor (nullable, 20th field). `CognitiveDefaultsRegistry` YAML parsing picks up the new section. `CognitiveDerivationEngine` can optionally derive a default `RewardProfile` from disposition axes (bold → novelty-demand: high, etc.) — but seeded affinities are always declared, never derived.

### Affinity Goal Seeding

For each `SeededAffinity` with `strength >= 0.3`, create a GOAL node:

- **Text:** `content` if provided, otherwise derived from domain/subdomain ("Develop expertise in [subdomain]" or "Explore and grow in [domain]")
- **Properties:** `source-affinity=<domain>`, `affinity-subdomain=<subdomain>`, `priority=<strength>`, `horizon=ongoing`, `agent-id=<agentId>`, `provenance=cognitive-seeding`
- **Confidence:** `ConfidenceOrigin.STATED` with value = strength

These supplement drive-seed goals. An agent with 4 drives above 0.3 and 2 affinities above 0.3 gets 6 GOAL nodes.

### Reward Profile Usage

The `RewardProfile` is stored on `CognitiveDefaults` for downstream consumers. It influences:
- `CuriosityConfig.categoryWeights` derivation (novelty-demand → higher novelty weight)
- `HabituationConfig` derivation (novelty-demand: high → higher noveltyThreshold)
- Future: reinforcement learning parameters in StrategyLearningOrchestrator

This issue only adds the YAML schema and parsing. Wiring reward profile into derivation is a follow-up.

### Extension Point for #499

`GenerationRequest` already has a `@Nullable Object pipeline` field. For #499 integration, this becomes:

```java
public record GenerationRequest(
    // ... existing fields ...
    @Nullable Object pipeline,          // LLM pipeline for text generation
    @Nullable Object behaviouralTemplate, // #499 template, future
    GenerationConfig config
) {}
```

When a `BehaviouralTemplate` is present, Phase 3 of the generator uses template schemas for covered situations, falling back to CAPS-derived planning for gaps. No code change needed now — just the nullable field.

## Module Changes

| Module | Change |
|--------|--------|
| `cognition-api` | Add `ColdStartSeeder` SPI, `SeedResult` record |
| `cognition` | `CognitionCore` calls seeder on first tick; `CognitionConfig` gains `coldStartEnabled`; `CognitivePipelineBuilder` accepts `ColdStartSeeder`; `CognitionCoreFactory` injects `Instance<ColdStartSeeder>` |
| `cognitive-index` | `AffinityProfile`, `SeededAffinity`, `RewardProfile` records; `CognitiveDefaults` gains `affinityProfile()` field; registry YAML parsing updated |
| `memory-seeding` | `CognitiveGraphColdStartSeeder` implements `ColdStartSeeder`; affinity goal seeding in `SyntheticGraphWriter` |

### Dependency Graph

```
cognition-api  ←── cognition  ←── (host)
     ↑                 ↑
     │                 │ Instance<ColdStartSeeder>
     │                 │
cognitive-index ←── memory-seeding (provides ColdStartSeeder impl)
```

No new module dependencies in `cognition`. memory-seeding already depends on cognition-api transitively.

## Testing Strategy

**Unit tests:**
- `ColdStartSeeder` contract: seed returns counts, idempotent (second call returns ALREADY_SEEDED)
- `AffinityProfile` parsing: valid YAML, missing sections, edge cases
- `SeededAffinity` validation: strength bounds, null domain rejection
- Affinity goal text generation: content provided vs derived from domain/subdomain

**Integration tests (in-memory stores):**
- Full cold-start flow: empty stores → tick → stores populated
- Idempotency: tick twice → second seed is no-op
- Config gate: `cold-start.enabled=false` → no seeding
- Affinity goals alongside drive seeds: verify both present in GOAL subgraph
- Missing CognitiveDefaults: graceful degradation (NOTHING_TO_SEED)
- Missing CapsEngine: graceful degradation

**Cognitive profile YAML tests:**
- Round-trip: write YAML with affinities → parse → verify AffinityProfile
- Backward compatibility: existing YAML without affinities → null AffinityProfile
- Reward profile parsing: all three fields

## References

- `memory-seeding/.../CognitiveGraphGenerator.java` — existing 5-phase generator
- `memory-seeding/.../SyntheticGraphWriter.java` — store writes including drive seeds
- `cognition/.../CognitionCoreFactory.java` — CDI factory, Instance<T> pattern
- `cognition/.../CognitionCore.java` — per-agent AgentView, tick() lifecycle
- `cognitive-index/.../CognitiveDefaults.java` — 19-field record from YAML profiles
- `cognitive-index/.../CognitiveDefaultsRegistry.java` — classpath scan + hot-reload
- `docs/specs/issue-1305-synthetic-cognitive-graph-gen/` — generator design spec
- Issue #499 — behavioural template extraction (future richer input, closed)
- Issue #543 — affinity profile YAML (open, implemented here)
- Issue #1305 — synthetic cognitive graph generator (closed, built)
