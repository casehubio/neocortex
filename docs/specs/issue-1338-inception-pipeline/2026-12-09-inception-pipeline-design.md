# Inception Pipeline — Engram to Connectome-0

The end-to-end gestation pipeline: takes an `engram.json` and produces a
formed `connectome-0.json` — the inception connectome, day-0 brain state,
replication source for every instance of this agent.

## Context

#1339 built the `EngramImporter` — a 12-phase plain Java pipeline in
`memory-seeding/` that populates `MindMapStore`, `CaseMemoryStore`, and
`CapsEngine` from an engram. The world capture/restore mechanism exists
in `cognition/world/` (`CognitiveWorld`, `WorldSnapshot`, `Connectome`,
`ConnectomeWriter`). What's missing is the composition that wires them
together and runs cognitive processing between import and snapshot.

## Scope

1. `InceptionPipeline` — builder-pattern orchestrator in `cognition/world/`
2. `InceptionResult` + `ProcessingSummary` — return types
3. Cognitive processing: CAPS init + non-LLM consolidation phases
4. Restore verification via byte-level canonical comparison
5. Integration test with Darwin engram

Out of scope: AAJ quality review (#1342), quality scoring (#1343),
LLM-backed consolidation phases.

## Module Placement

`cognition/src/main/java/io/casehub/neocortex/cognition/world/`

Alongside `CognitiveWorld`, `Connectome`, `ConnectomeWriter`. The inception
pipeline IS cognitive processing — it needs `CognitivePipelineBuilder`,
consolidation phases, and `CognitiveWorld.capture()`, all of which live
in `cognition/`.

New compile dependency: `casehub-neocortex-memory-seeding` (plain Java,
no CDI — lightweight). `casehub-neocortex-mindmap-intelligence` is already
a compile dependency.

## API

```java
package io.casehub.neocortex.cognition.world;

public final class InceptionPipeline {

    public static Builder builder() { ... }

    public InceptionResult incept(InputStream engram, ImportConfig config);

    public static final class Builder {
        public Builder mindMapStore(MindMapStore store);
        public Builder memoryStore(CaseMemoryStore store);
        public Builder capsEngine(CapsEngine engine);
        public Builder cognitiveDefaults(CognitiveDefaultsRegistry registry);
        public Builder clock(Clock clock);
        public Builder idSource(IdSource source);
        public InceptionPipeline build();
    }
}
```

### Return types

```java
public record InceptionResult(
    Connectome connectome,
    ImportResult importResult,
    ProcessingSummary processing
) {}

public record ProcessingSummary(
    int graduatedExperiences,
    int crystallisedAttractors,
    int goalsResolved,
    int consolidationPhasesRun
) {}
```

### Configuration

`ImportConfig` already carries `tenantId`, `agentId`, `subjectName`,
`instanceName`. No new config type needed.

The builder provides optional overrides:
- `clock(Clock)` — defaults to `SimulatedClock` at a fixed epoch. Inception
  is timeless; the clock sets the `createdAt` on the connectome metadata.
- `idSource(IdSource)` — defaults to `IdSource.sequence("inc")` for
  deterministic IDs. Essential for restore verification.

## Processing Pipeline

The `incept()` method executes these stages in order:

### Stage 1: Import

```java
var importer = new EngramImporter(mindMapStore, memoryStore, capsEngine, registry);
var importResult = importer.importEngram(engram, config);
```

Populates all three stores from the engram.

### Stage 2: CAPS Initialisation

Settles the CAPS topology with the imported personality weights. Uses
`CapsEngine.loadState()` / `CapsEngine.saveState()` — the same path
`EntityEnrichmentPhase` uses for `caps_patterns` import, but this settles
the full topology from the derived personality weights to establish
baseline activation levels.

### Stage 3: Consolidation

Runs the non-LLM consolidation phases that graduate raw imported data
into formed cognitive structure:

| Phase | What it does | Priority |
|-------|-------------|----------|
| `ExperienceConsolidationPhase` | Graduates experience memories to COGNITIVE subgraph nodes | 15 |
| `BehavioralSynthesisPhase` | Settles CAPS per graduated experience, crystallises BEHAVIORAL attractors | 19 |
| `GoalResolutionPhase` | Prunes, expands, wires dependency edges in GOAL subgraph | 35 |

These phases are instantiated directly (plain Java, not CDI-discovered).
They need `MindMapStore`, `CaseMemoryStore`, `CapsEngine`, and a
`SituationClassifier` (the `RuleBasedSituationClassifier` from
`caps-engine` — no LLM needed).

The pipeline collects `ProcessingSummary` stats from phase outputs.

### Stage 4: Capture

```java
var world = CognitiveWorld.of(core, config.tenantId())
    .with("mindmap", mindMapStore)
    .with("memory", memoryStore)
    .with("caps", capsEngine)
    .agents(config.agentId())
    .clock(clock);

WorldSnapshot snapshot = world.capture();
String sha = ConnectomeWriter.computeSha(snapshot);
var metadata = ConnectomeMetadata.incepted(config.instanceName(), sha, clock.instant());
var connectome = new Connectome(metadata, snapshot);
```

### CognitionCore Assembly

The pipeline needs a minimal `CognitionCore` for the consolidation phases
and for `CognitiveWorld.of(core, tenant)` to register world components.

Assembly follows `LongRunPipeline` but stripped down — no LLM-backed
orchestrators, no interaction dynamics, no appraisal:

- `MoodOrchestrator` with baseline from imported personality
- `DriveOrchestrator` with drive sources (curiosity, competence,
  affiliation, autonomy) — these read from the imported MindMap data
- `CognitionConfig.all()` with appraisal and salience disabled
- `CognitivePipelineBuilder.create(mood, drives)` with mindMapStore,
  config, and the stores needed for consolidation

The core is built, the agent is registered, but no ticks are run —
the consolidation phases operate directly on the stores, not through
the tick lifecycle.

## Restore Verification

The integration test verifies round-trip fidelity:

1. `incept()` → `InceptionResult` with `Connectome`
2. `ConnectomeWriter.write(connectome)` → JSON string
3. `ConnectomeWriter.read(json)` → `Connectome` (deserialized)
4. Build fresh world with fresh in-memory stores
5. `freshWorld.restore(connectome.snapshot())`
6. `freshWorld.capture()` → second `WorldSnapshot`
7. Assert `WorldJson.canonical(original) == WorldJson.canonical(restored)`
8. Assert SHA matches

Deterministic `IdSource.sequence("inc")` ensures the import produces
identical IDs on every run. The `SimulatedClock` ensures identical
timestamps.

## Testing

### InceptionPipelineTest (unit)

Minimal engram fixture (2-3 nodes, 1 edge, 2 memories, 1 enrichment).
Verifies:
- Import populates stores
- CAPS initialised
- Consolidation runs (at least one graduated experience)
- `InceptionResult` contains valid `Connectome` with SHA
- `ProcessingSummary` has non-zero counts

### DarwinInceptionTest (integration)

Full Darwin 15/15 RICH engram. Verifies:
- End-to-end: `engram.json` → `connectome-0.json`
- Import report matches expected counts (234 nodes, 438 memories)
- Consolidation produces graduated experiences and attractors
- Restore verification: canonical byte comparison passes
- SHA is stable across runs (deterministic IDs + clock)

### Determinism test

Run `incept()` twice with the same engram, same `IdSource.sequence()`,
same `SimulatedClock`. Assert identical canonical output. This is the
replication guarantee: any system that runs this pipeline on the same
engram gets the same connectome.

## Dependencies

Added to `cognition/pom.xml`:

```xml
<dependency>
    <groupId>io.casehub</groupId>
    <artifactId>casehub-neocortex-memory-seeding</artifactId>
</dependency>
```

Already present: `casehub-neocortex-mindmap-intelligence`,
`casehub-neocortex-caps-engine`, `casehub-neocortex-caps-testing` (test).

Test dependencies: `casehub-neocortex-mindmap-inmem`,
`casehub-neocortex-memory-inmem`, `casehub-neocortex-caps-testing`.

## Files

| File | What it is |
|------|-----------|
| `cognition/src/main/java/.../world/InceptionPipeline.java` | Builder + orchestrator |
| `cognition/src/main/java/.../world/InceptionResult.java` | Result record |
| `cognition/src/main/java/.../world/ProcessingSummary.java` | Processing stats |
| `cognition/src/test/java/.../world/InceptionPipelineTest.java` | Unit test |
| `cognition/src/test/java/.../world/DarwinInceptionTest.java` | Integration test |

## References

- `memory-seeding/src/main/java/.../engram/EngramImporter.java` — import pipeline
- `cognition/src/main/java/.../world/CognitiveWorld.java` — world capture/restore
- `cognition/src/main/java/.../world/Connectome.java` — connectome record
- `cognition/src/main/java/.../world/ConnectomeWriter.java` — serialization + SHA
- `cognition-longitudinal/.../LongRunPipeline.java` — full wiring reference
- `cognition-longitudinal/.../WorldScenario.java` — consolidation + save point pattern
- `cognition-longitudinal/.../WorldSavePointTest.java` — restore verification pattern
- `docs/specs/issue-1339-engram-importer/decisions.md` — #1339 design decisions
- #1338 comment: "Naming Convention (finalised)" — engram/connectome/inception terminology
