# Cold-Start Seeding

**Issue:** casehubio/neocortex#1254
**Date:** 2026-12-07
**Status:** Design

## Problem

An agent with a cognitive profile but no interaction history has empty stores. The `CognitiveGraphGenerator` (#1305) can populate stores from a disposition profile, but nothing calls it automatically. Every host must wire seeding manually — and most don't, so agents are flat on first contact.

A second gap: agents have no mechanism for domain-specific goals. The 4 drive-seed goals ("Understand new things", "Be effective at what I do") are generic. Issue #543 proposes affinity profiles for domain preferences, but the runtime YAML schema and seeding path don't exist (the extraction/import side landed in memory-seeding biography handlers but was never wired to cognitive profiles or the derivation engine).

### BackstorySeeder Interaction

`BackstorySeeder` already seeds formative content from curated biography catalogues, host-triggered before the first tick. The cold-start seeder must not duplicate that content. Detection uses the `provenance=cognitive-seeding` marker — if present, the generator skips. If the agent has backstory content but no synthetic seeding markers, the seeder recognises the stores are non-empty via a broader check (any experience memories for this agent) and skips. Cold-start seeding is the fallback for agents with *no* content, not an overlay on existing content.

## Solution

Three changes:

1. **ColdStartSeeder SPI** in cognition-api — a `@FunctionalInterface` that CognitionCore calls on first tick for a new agent when stores are empty.
2. **Auto-trigger in CognitionCore.tick()** — per-agent detection via `Set<AgentKey>`, gated by a boolean on `CognitivePipelineBuilder` (not a `Subsystem` enum, since cold-start runs once, not per-tick).
3. **Affinity profile YAML** in cognitive profile files — parsed into `BehavioralDefaults` within `CognitiveDefaults`, seeded as GOAL nodes supplementing drive seeds.

## Architecture

### ColdStartSeeder SPI

```java
// cognition-api
@FunctionalInterface
public interface ColdStartSeeder {
    GenerationResult seed(String agentId, String tenantId);
}
```

The SPI returns `GenerationResult` directly — no parallel type. `GenerationResult` gains two fields:

```java
// memory-seeding (existing, extended)
public record GenerationResult(
    String agentId,
    String tenantId,
    int memoriesCreated,
    int cognitiveNodesCreated,
    int behaviouralNodesCreated,
    int affectPointsCreated,
    int driveSeedsCreated,
    int affinityGoalsCreated,       // new
    List<String> situationsSettled,
    boolean llmTextGenerated,
    boolean alreadySeeded           // new
) {
    public static final GenerationResult ALREADY_SEEDED =
        new GenerationResult("", "", 0, 0, 0, 0, 0, 0, List.of(), false, true);

    public static final GenerationResult NOTHING_TO_SEED =
        new GenerationResult("", "", 0, 0, 0, 0, 0, 0, List.of(), false, false);
}
```

The SPI is intentionally narrow — agentId and tenantId only. The implementation resolves everything else (CognitiveDefaults, stores, CapsEngine) via its own CDI injections. This keeps the SPI stable as the generator evolves.

### Detection in CognitionCore

`CognitionConfig` is an `EnumSet<Subsystem>` — cold-start seeding is not a subsystem (runs once per agent lifecycle, not per tick). The gate lives on `CognitivePipelineBuilder` as a boolean field, configured separately from the subsystem toggles.

`AgentView` is an immutable record. Per-agent cold-start tracking uses a `Set<AgentKey>` on `CognitionCore`:

```java
private final Set<AgentKey> coldStartChecked =
    ConcurrentHashMap.newKeySet();

// In tick(), before the normal pipeline:
if (coldStartSeeder != null
        && coldStartEnabled
        && coldStartChecked.add(new AgentKey(agentId, tenantId))) {
    try {
        var result = coldStartSeeder.seed(agentId, tenantId);
        if (!result.alreadySeeded() && result.memoriesCreated() > 0) {
            log("Cold-start seeded agent %s: %d memories, %d nodes",
                agentId, result.memoriesCreated(),
                result.cognitiveNodesCreated());
        }
    } catch (RuntimeException e) {
        // Partial seeding is acceptable — the provenance marker
        // prevents re-seeding of what was already written, and
        // the agent functions with whatever content was stored.
        // Remove from set so next tick retries.
        coldStartChecked.remove(new AgentKey(agentId, tenantId));
        log("Cold-start seeding failed for agent %s: %s",
            agentId, e.getMessage());
    }
}
```

**Error handling:** If seeding throws midway, the agent has partial content. On retry (next tick), `CognitiveGraphGenerator.alreadySeeded()` checks for `provenance=cognitive-seeding` markers. If markers exist from the failed run, the generator returns zero counts and the broader empty-store check in the seeder prevents re-seeding. This is acceptable: partial seeding produces a less rich but functional agent. The generator's content units are independent — each memory/node stands alone.

**Config:** `CognitivePipelineBuilder.coldStartEnabled(boolean)` (default true when a `ColdStartSeeder` is provided). `CognitionCoreFactory` reads `casehub.cognition.cold-start.enabled` via `@ConfigProperty` and passes it to the builder. This follows the pattern of other builder-level booleans like `interactionDynamicsEnabled`.

**Latency:** Seeding runs synchronously within `tick()`, blocking the first tick for the duration of store writes. This is a one-time latency spike per agent — subsequent ticks are unaffected. The generator typically produces ~16 situations × 5 phases, completing in under 100ms with in-memory stores. With SQLite stores, expect 200-500ms.

### ColdStartSeeder Implementation (memory-seeding)

```java
// memory-seeding
@ApplicationScoped
public class CognitiveGraphColdStartSeeder implements ColdStartSeeder {

    @Inject Instance<EffectiveCognitiveDefaults> effectiveDefaults;
    @Inject Instance<MindMapStore> mindMapStore;
    @Inject Instance<CaseMemoryStore> memoryStore;
    @Inject Instance<CapsEngine> capsEngine;
    @Inject Instance<SessionPipeline> pipeline;

    @Override
    public GenerationResult seed(String agentId, String tenantId) {
        if (!effectiveDefaults.isResolvable() || !mindMapStore.isResolvable()
                || !memoryStore.isResolvable() || !capsEngine.isResolvable()) {
            return GenerationResult.NOTHING_TO_SEED;
        }

        // Check for any existing content — not just synthetic markers
        if (hasExistingContent(agentId, tenantId)) {
            return GenerationResult.ALREADY_SEEDED;
        }

        var defaults = effectiveDefaults.get()
                .forAgentOrDefaults(tenantId, agentId);
        var disposition = defaults.descriptor() != null
                ? defaults.descriptor().disposition() : null;
        if (disposition == null) {
            return GenerationResult.NOTHING_TO_SEED;
        }

        var request = new GenerationRequest(
                agentId, tenantId, defaults, disposition,
                mindMapStore.get(), memoryStore.get(), capsEngine.get(),
                pipeline.isResolvable() ? pipeline.get() : null,
                GenerationConfig.defaults());

        var result = new CognitiveGraphGenerator().generate(request);

        // Affinity goal seeding — supplementary to drive seeds
        int affinityGoals = 0;
        var affinityProfile = defaults.behavioralDefaults() != null
                ? defaults.behavioralDefaults().affinityProfile() : null;
        if (affinityProfile != null) {
            affinityGoals = seedAffinityGoals(agentId, tenantId,
                    affinityProfile, mindMapStore.get());
        }

        return new GenerationResult(
                agentId, tenantId,
                result.memoriesCreated(),
                result.cognitiveNodesCreated(),
                result.behaviouralNodesCreated(),
                result.affectPointsCreated(),
                result.driveSeedsCreated(),
                affinityGoals,
                result.situationsSettled(),
                result.llmTextGenerated(),
                false);
    }

    private boolean hasExistingContent(String agentId, String tenantId) {
        var memories = memoryStore.get().query(
                MemoryQuery.forSubject(
                        Subject.of("agent", agentId),
                        new MemoryDomain("experience"),
                        tenantId
                ).withLimit(1));
        return !memories.isEmpty();
    }
}
```

### Affinity Profile YAML (#543 — partial)

This spec implements the runtime side of #543: YAML schema, Java types, and goal seeding. The extraction-side types (`AffinityProfileEntry` in `memory-seeding.biography`) already exist for biography import. The runtime types serve a different purpose: declared agent affinities in cognitive profiles, not extracted biographical data.

**Relationship to existing types:**
- `AffinityProfileEntry` (biography) — extracted from biographical text, entity-scoped (`entityRef`), evidence-based, writes to MindMap nodes via `AffinityProfileHandler`
- `AffinityProfile` (cognitive profile) — declared per-agent in YAML, domain-scoped, feeds into goal seeding and derivation engine

These are distinct representations of the same concept at different lifecycle stages. A follow-up issue should reconcile the import path so biography-extracted affinities can feed into `CognitiveDefaults.behavioralDefaults().affinityProfile()`.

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
    feedback-speed: fast
    novelty-demand: high
    mastery-satisfaction: high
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

public enum FeedbackSpeed { FAST, MODERATE, SLOW }
public enum NoveltyDemand { HIGH, MODERATE, LOW }
public enum MasterySatisfaction { HIGH, MODERATE, LOW }

public record RewardProfile(
    FeedbackSpeed feedbackSpeed,
    NoveltyDemand noveltyDemand,
    MasterySatisfaction masterySatisfaction
) {}
```

**Placement in CognitiveDefaults:** `AffinityProfile` lives inside `BehavioralDefaults` (the existing grouped sub-record for behavioural configuration), not as a top-level field:

```java
// In BehavioralDefaults (existing record, extended)
public record BehavioralDefaults(
    // ... existing fields ...
    @Nullable AffinityProfile affinityProfile  // new
) { ... }
```

This requires updating `BehavioralDefaults.empty()` and all `withX()` methods on `CognitiveDefaults` that reconstruct the record. `EffectiveCognitiveDefaults.merge()` must merge affinity profiles from explicit and derived layers.

### Affinity Goal Seeding

For each `SeededAffinity` with `strength >= 0.3`, create a GOAL node:

- **Text:** `content` if provided, otherwise derived from domain/subdomain ("Develop expertise in [subdomain]" or "Explore and grow in [domain]")
- **Properties:** `source-affinity=<domain>`, `affinity-subdomain=<subdomain>`, `priority=<strength>`, `horizon=ongoing`, `agent-id=<agentId>`, `provenance=cognitive-seeding`
- **Confidence:** `ConfidenceOrigin.STATED` with value = strength

These supplement drive-seed goals. An agent with 4 drives above 0.3 and 2 affinities above 0.3 gets 6 GOAL nodes.

### Reward Profile Usage

The `RewardProfile` is stored on `BehavioralDefaults` for downstream consumers. Wiring into the derivation engine (CuriosityConfig, HabituationConfig influence) is a follow-up — this spec only adds the YAML schema and parsing.

The composition model when wired: reward profile values will *augment* the derivation engine's existing axis-based derivation, not override it. For example, if disposition axes produce `noveltyThreshold=0.4` and reward profile says `noveltyDemand=HIGH`, the derivation engine applies an additive boost. The exact composition weights are deferred to the follow-up issue.

## Module Changes

| Module | Change |
|--------|--------|
| `cognition-api` | Add `ColdStartSeeder` SPI |
| `cognition` | `CognitionCore` calls seeder on first tick with `Set<AgentKey>` tracking; `CognitivePipelineBuilder.coldStartEnabled(boolean)`; `CognitionCoreFactory` injects `Instance<ColdStartSeeder>` and reads config property |
| `cognitive-index` | `AffinityProfile`, `SeededAffinity`, `RewardProfile` records (with enums); `BehavioralDefaults` gains `affinityProfile` field; registry YAML parsing updated; `EffectiveCognitiveDefaults.merge()` updated |
| `memory-seeding` | `CognitiveGraphColdStartSeeder` implements `ColdStartSeeder`; `GenerationResult` gains `affinityGoalsCreated` + `alreadySeeded` fields; affinity goal seeding in `SyntheticGraphWriter` |

### Dependency Graph

```
cognition-api  ←── cognition  ←── (host)
     ↑                 ↑
     │                 │ Instance<ColdStartSeeder>
     │                 │
cognitive-index ←── memory-seeding (provides ColdStartSeeder impl)
```

No new module dependencies in `cognition`. memory-seeding already depends on cognition-api transitively.

## Scope and Follow-ups

This spec partially addresses #543 (runtime YAML schema and goal seeding only). Follow-up work:
- Derivation pathway: wire `RewardProfile` into `CognitiveDerivationEngine` for CuriosityConfig/HabituationConfig influence
- Reconciliation: bridge biography-extracted `AffinityProfileEntry` to cognitive profile `AffinityProfile`
- Extraction prompts: update extraction pipeline to output #543-compatible affinity data

#543 should not be closed by this spec. File a follow-up issue for the deferred parts.

## Testing Strategy

**Unit tests:**
- `ColdStartSeeder` contract: seed returns counts, idempotent (second call returns ALREADY_SEEDED)
- `AffinityProfile` parsing: valid YAML, missing sections, edge cases
- `SeededAffinity` validation: strength bounds, null domain rejection
- `RewardProfile` enum parsing: valid values, invalid value rejection
- Affinity goal text generation: content provided vs derived from domain/subdomain

**Integration tests (in-memory stores):**
- Full cold-start flow: empty stores → tick → stores populated
- Idempotency: tick twice → second seed is no-op
- Config gate: `coldStartEnabled=false` → no seeding
- BackstorySeeder interaction: backstory content present → cold-start skips
- Affinity goals alongside drive seeds: verify both present in GOAL subgraph
- Missing CognitiveDefaults: graceful degradation (NOTHING_TO_SEED)
- Missing CapsEngine: graceful degradation
- Missing descriptor/disposition: graceful degradation (NOTHING_TO_SEED)
- Partial failure: seeder throws after some writes → next tick retries

**Cognitive profile YAML tests:**
- Round-trip: write YAML with affinities → parse → verify AffinityProfile
- Backward compatibility: existing YAML without affinities → null AffinityProfile
- Reward profile enum parsing: all three fields with valid/invalid values

## References

- `memory-seeding/.../CognitiveGraphGenerator.java` — existing 5-phase generator
- `memory-seeding/.../SyntheticGraphWriter.java` — store writes including drive seeds
- `memory-seeding/.../biography/AffinityProfileEntry.java` — existing extraction-side affinity types
- `cognition/.../CognitionCoreFactory.java` — CDI factory, Instance<T> pattern
- `cognition/.../CognitionCore.java:138` — AgentView immutable record, line 232 PerTickState mutable class
- `cognition-api/.../CognitionConfig.java` — EnumSet<Subsystem> toggle, not boolean fields
- `cognitive-index/.../CognitiveDefaults.java:35` — 9-field grouped record (not flat)
- `cognitive-index/.../EffectiveCognitiveDefaults.java:114` — forAgentOrDefaults(tenantId, agentId) two-arg
- `cognitive-index/.../CognitiveDefaultsRegistry.java:66` — forAgentOrDefaults(agentId) one-arg
- `docs/specs/issue-1305-synthetic-cognitive-graph-gen/` — generator design spec
- Issue #543 — affinity profile YAML (open, partially addressed here)
- Issue #1305 — synthetic cognitive graph generator (closed, built)
