# Inception Pipeline — Engram to Connectome-0

Issue: #1341 (child of epic #1338)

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

New compile dependency: `casehub-neocortex-memory-seeding`. Note:
`memory-seeding` has `quarkus-arc` on its compile classpath (for CDI
annotations on `BiographyImportRunner` etc.), but `EngramImporter` itself
is plain Java with no CDI annotations. The transitive `quarkus-arc` dep
is acceptable since `cognition` already depends on `jakarta.enterprise.cdi-api`
(provided) and the CDI classes are not loaded at runtime without a
container. `casehub-neocortex-mindmap-intelligence` is already a compile
dependency.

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
  deterministic IDs. Essential for restore verification. The builder
  propagates this to ALL stores and to the `CognitionCore` (see
  Determinism below).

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

Runs three consolidation phases that graduate raw imported data into
formed cognitive structure. These are the phases that transform the
engram's flat data into higher-level cognitive organisation — graduated
beliefs, crystallised behavioural patterns, and a wired goal graph.
Phases that only make sense after lived experience (merge detection,
surfacing aggregation, access frequency, community summaries, curiosity
descriptions) are excluded — they will run in later ticks once the
agent is live.

Each phase is instantiated directly with its non-CDI constructor.
The package-private constructors in `mindmap-intelligence` are accessed
via a public factory: `InceptionConsolidationFactory` in the same
package (`io.casehub.neocortex.mindmap.intelligence.consolidation`),
following the `LongitudinalConsolidationAccess` pattern.

#### ExperienceConsolidationPhase

Graduates experience memories to COGNITIVE subgraph nodes.

```java
InceptionConsolidationFactory.experienceConsolidation(memoryStore, mindMapStore)
// → ExperienceConsolidationPhase(memoryStore, mindMapStore,
//     new DefaultGraduationScorer(2), new DefaultGraduationClassifier(),
//     0.3 threshold, 50 maxPerPass, 2 minCorroboration)
```

**Dependencies:** `CaseMemoryStore`, `MindMapStore`, `DefaultGraduationScorer`,
`DefaultGraduationClassifier`.

#### BehavioralSynthesisPhase

Settles CAPS per graduated experience, crystallises BEHAVIORAL attractors.

```java
new BehavioralSynthesisPhase(mindMapStore, capsEngine,
    new RuleBasedSituationClassifier(capsEngine.topology()), 20)
// 4-arg constructor: no CbrRecordStore, no EffectiveCognitiveDefaults
```

**Dependencies:** `MindMapStore`, `CapsEngine`,
`RuleBasedSituationClassifier` (keyword-matching, no LLM).

#### GoalResolutionPhase

Prunes distant goals, revises dependency state, cycle detection.

```java
new GoalResolutionPhase(mindMapStore,
    new NoOpCognitiveGoalDecomposer(),
    new NoOpGoalLifecycleProvider())
```

**Dependencies:** `MindMapStore`, `NoOpCognitiveGoalDecomposer`,
`NoOpGoalLifecycleProvider`.

**What inception loses from NoOps:** Goal decomposition (breaking
high-level goals into sub-goals) and lifecycle transitions (goal
state changes from external providers) are skipped. The phase still
prunes, merges similar sibling goals, revises dependency edges, detects
cycles, and computes progress. The imported goal structure is cleaned
and wired but not expanded. Goal expansion can happen in later ticks
when an LLM-backed decomposer is available.

#### Subgraph priority

Each phase's `run(tenantId, subgraphPriority)` takes a subgraph priority
list. The pipeline passes the subgraph types created by
`SubgraphCreationPhase` during import — obtained from `ImportContext`
(which tracks `subgraphIds`). Order: PERSON, GOAL, COGNITIVE,
BEHAVIORAL, then remaining types.

#### Stat collection

After each phase runs, the pipeline queries the stores to count what
was produced:
- `graduatedExperiences`: count COGNITIVE subgraph nodes with
  graduated traits (MindMap query after experience consolidation)
- `crystallisedAttractors`: count BEHAVIORAL subgraph nodes with
  CapsGenerated trait (MindMap query after behavioural synthesis)
- `goalsResolved`: count GOAL subgraph nodes (MindMap query after
  goal resolution)
- `consolidationPhasesRun`: always 3

### Stage 4: Capture

```java
var world = CognitiveWorld.of(core, config.tenantId())
    .agents(config.agentId())
    .clock(clock);
// CognitiveWorld.of() already pulls components from core.worldComponents()
// — no manual .with() calls needed for stores the builder registered

WorldSnapshot snapshot = world.capture();
String sha = ConnectomeWriter.computeSha(snapshot);
var metadata = ConnectomeMetadata.incepted(config.instanceName(), sha, clock.instant());
var connectome = new Connectome(metadata, snapshot);
```

### CognitionCore Assembly

The pipeline assembles a minimal `CognitionCore` for world component
registration. No ticks are run — the consolidation phases operate
directly on the stores. The core provides the world-capture scaffold.

```java
var moodConfig = new MoodConfig(/* defaults */);
var mood = new MoodOrchestrator(moodConfig, clock);

var driveConfig = new DriveConfig(/* defaults */);
var curiosity = new CuriosityDrive(gapDetector, channelComputer, mindMapStore);
var driveComposer = new DriveComposer(
    List.of(curiosity, new CompetenceDrive(), new AffiliationDrive(), new AutonomyDrive()),
    driveConfig, clock, mood);
var drives = new DriveOrchestrator(driveComposer, driveConfig, clock, mood);

var cogConfig = CognitionConfig.none();  // no subsystems needed — no ticks run
var defaults = CognitiveDerivationEngine.derive(descriptorView);
var effective = EffectiveCognitiveDefaults.of(defaults, config.agentId());

var core = CognitivePipelineBuilder.create(mood, drives)
    .mindMapStore(mindMapStore)
    .config(cogConfig)
    .clock(clock)
    .effectiveDefaults(effective)
    .situationClassifier(new RuleBasedSituationClassifier(capsEngine.topology()))
    .build();
```

The `DescriptorView` for `CognitiveDerivationEngine.derive()` is built
by `PersonalityImportPhase` during Stage 1 — the pipeline captures it
from the import context.

This assembly is extracted into a private method
`assembleCore(ImportConfig, MindMapStore, CapsEngine, Clock, EffectiveCognitiveDefaults)`
for clarity. The `LongRunPipeline` wires ~40 components; this wires ~8
because no ticks are run and no LLM-backed orchestrators are needed.

## Determinism

For byte-level canonical restore verification, all sources of
non-determinism must be controlled:

| Component | IdSource | Clock |
|-----------|----------|-------|
| `MindMapStore` | `IdSource.sequence("node")` via `store.setIdSource()` | `SimulatedClock` via `store.setClock()` |
| `CaseMemoryStore` | `IdSource.sequence("mem")` via `store.setIdSource()` | `SimulatedClock` via constructor |
| `CapsEngine` | N/A (no ID generation) | N/A |
| `CognitionCore` | `IdSource.sequence("core")` via builder `.idSource()` | `SimulatedClock` via builder `.clock()` |

The builder's `idSource(IdSource)` sets the core's source. The builder's
`build()` also calls `setIdSource()` / `setClock()` on each store if
the store supports it (checked via `instanceof`).

## Restore Verification

The integration test verifies round-trip fidelity:

1. `incept()` → `InceptionResult` with `Connectome`
2. `ConnectomeWriter.write(connectome)` → JSON string
3. `ConnectomeWriter.read(json)` → `Connectome` (deserialized)
4. Build fresh world with fresh in-memory stores (same IdSource prefixes)
5. `freshWorld.restore(connectome.snapshot())`
6. `freshWorld.capture()` → second `WorldSnapshot`
7. Assert `WorldJson.canonical(original) == WorldJson.canonical(restored)`
8. Assert SHA matches

## Failure Semantics

The pipeline is not atomic. Each stage mutates the stores in place.
If a stage fails (exception), the stores are left in an intermediate
state. Callers should use fresh in-memory stores per attempt — a
failed inception attempt is discarded, not rolled back.

Specific failure modes:
- **Malformed engram JSON:** `EngramImporter` throws
  `UncheckedIOException`. Propagated as-is.
- **Partial consolidation:** If experience graduation succeeds but
  behavioural synthesis fails, the stores contain graduated nodes
  but no attractors. Not useful — discard and retry.
- **CAPS init with no prior state:** Normal for inception —
  `CapsEngine.loadState()` returns null, the pipeline initialises
  from the topology defaults.

## New Source File

### InceptionConsolidationFactory

```
mindmap-intelligence/src/main/java/
  io/casehub/neocortex/mindmap/intelligence/consolidation/
    InceptionConsolidationFactory.java
```

Public factory in the same package as the consolidation phases,
providing access to their package-private constructors. Follows
the `LongitudinalConsolidationAccess` pattern but as production
code rather than test-only.

```java
public final class InceptionConsolidationFactory {
    public static ExperienceConsolidationPhase experienceConsolidation(
            CaseMemoryStore memory, MindMapStore mindMap) {
        return new ExperienceConsolidationPhase(memory, mindMap,
            new DefaultGraduationScorer(2), new DefaultGraduationClassifier(),
            0.3, 50, 2);
    }
}
```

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

Run `incept()` twice with the same engram, same `IdSource.sequence()`
prefixes, same `SimulatedClock`. Assert identical canonical output.
This is the replication guarantee: any system that runs this pipeline
on the same engram gets the same connectome.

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
| `mindmap-intelligence/src/main/java/.../consolidation/InceptionConsolidationFactory.java` | Package-private constructor access |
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
- `cognition-longitudinal/.../LongitudinalConsolidationAccess.java` — package-private accessor pattern
- `docs/specs/issue-1339-engram-importer/decisions.md` — #1339 design decisions
- #1338 comment: "Naming Convention (finalised)" — engram/connectome/inception terminology
