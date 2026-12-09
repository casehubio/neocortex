# Inception Pipeline Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `docs/specs/issue-1338-inception-pipeline/2026-12-09-inception-pipeline-design.md`
**Focal issue:** #1341 — Inception pipeline — engram to connectome-0
**Issue group:** #1341, #1338 (parent epic)

**Goal:** Build the end-to-end pipeline that takes `engram.json` and produces `connectome-0.json` — a formed, deterministic inception connectome.

**Architecture:** `InceptionPipeline` in `cognition/world/` orchestrates 4 stages: (1) `EngramImporter` populates in-memory stores, (2) CAPS topology settles with imported personality weights, (3) consolidation phases graduate experiences and crystallise behavioural attractors, (4) `CognitiveWorld.capture()` produces a `WorldSnapshot` wrapped as `Connectome`. A public `InceptionConsolidationFactory` in `mindmap-intelligence` provides access to the package-private consolidation phase constructors.

**Tech Stack:** Java 21, plain Java (no CDI), in-memory stores (`InMemoryMindMapStore`, `InMemoryMemoryStore`, `InMemoryCapsEngine`, `InMemoryCbrRecordStore`), `CognitivePipelineBuilder`, `CognitiveWorld`, `ConnectomeWriter`

## Global Constraints

- Java 21 source, Java 26 JVM
- No CDI annotations in new production code — plain Java, constructor injection
- Deterministic: `IdSource.sequence()` and `SimulatedClock` throughout
- All tests use in-memory store implementations
- `EngramImporter` is used as-is from #1339 — no modifications
- Maven build: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install`

---

## Batch 1: Foundation — types + consolidation factory

### Task 1: InceptionConsolidationFactory + result types

**Files:**
- Create: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/InceptionConsolidationFactory.java`
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/world/InceptionResult.java`
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/world/ProcessingSummary.java`
- Modify: `cognition/pom.xml` (add memory-seeding dependency)
- Test: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/InceptionConsolidationFactoryTest.java`

**Interfaces:**
- Consumes: `ExperienceConsolidationPhase` (package-private constructor), `DefaultGraduationScorer`, `DefaultGraduationClassifier` (all in `mindmap-intelligence`)
- Produces: `InceptionConsolidationFactory.experienceConsolidation(CaseMemoryStore, MindMapStore) → ExperienceConsolidationPhase`, `InceptionResult(Connectome, ImportResult, ProcessingSummary)`, `ProcessingSummary(int graduatedExperiences, int crystallisedAttractors, int goalsResolved, int consolidationPhasesRun)`

- [ ] **Step 1: Write test for InceptionConsolidationFactory**

```java
package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InceptionConsolidationFactoryTest {

    @Test
    void experienceConsolidationCreatesPhaseWithDefaults() {
        var memory = new InMemoryMemoryStore();
        var mindMap = new InMemoryMindMapStore();

        var phase = InceptionConsolidationFactory.experienceConsolidation(memory, mindMap);

        assertNotNull(phase);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=InceptionConsolidationFactoryTest -Dsurefire.failIfNoTests=false`
Expected: FAIL — `InceptionConsolidationFactory` does not exist

- [ ] **Step 3: Create InceptionConsolidationFactory**

```java
package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;

public final class InceptionConsolidationFactory {

    private InceptionConsolidationFactory() {}

    public static ExperienceConsolidationPhase experienceConsolidation(
            CaseMemoryStore memory, MindMapStore mindMap) {
        return new ExperienceConsolidationPhase(memory, mindMap,
                new DefaultGraduationScorer(2), new DefaultGraduationClassifier(),
                0.3, 50, 2);
    }
}
```

- [ ] **Step 4: Create InceptionResult record**

```java
package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.memory.seeding.engram.ImportResult;

import java.util.Objects;

public record InceptionResult(
        Connectome connectome,
        ImportResult importResult,
        ProcessingSummary processing
) {
    public InceptionResult {
        Objects.requireNonNull(connectome, "connectome");
        Objects.requireNonNull(importResult, "importResult");
        Objects.requireNonNull(processing, "processing");
    }
}
```

- [ ] **Step 5: Create ProcessingSummary record**

```java
package io.casehub.neocortex.cognition.world;

public record ProcessingSummary(
        int graduatedExperiences,
        int crystallisedAttractors,
        int goalsResolved,
        int consolidationPhasesRun
) {}
```

- [ ] **Step 6: Add memory-seeding dependency to cognition/pom.xml**

Add to `cognition/pom.xml` dependencies section:

```xml
<dependency>
    <groupId>io.casehub</groupId>
    <artifactId>casehub-neocortex-memory-seeding</artifactId>
</dependency>
```

- [ ] **Step 7: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mindmap-intelligence -Dtest=InceptionConsolidationFactoryTest`
Expected: PASS

- [ ] **Step 8: Compile cognition module to verify dependency wiring**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn compile -pl cognition -am`
Expected: BUILD SUCCESS

- [ ] **Step 9: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/InceptionConsolidationFactory.java
git add mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/InceptionConsolidationFactoryTest.java
git add cognition/src/main/java/io/casehub/neocortex/cognition/world/InceptionResult.java
git add cognition/src/main/java/io/casehub/neocortex/cognition/world/ProcessingSummary.java
git add cognition/pom.xml
git commit -m "feat(world): InceptionConsolidationFactory + result types

Refs #1341"
```

---

## Batch 2: InceptionPipeline — the orchestrator

### Task 2: InceptionPipeline with builder and 4-stage incept()

**Files:**
- Create: `cognition/src/main/java/io/casehub/neocortex/cognition/world/InceptionPipeline.java`
- Test: `cognition/src/test/java/io/casehub/neocortex/cognition/world/InceptionPipelineTest.java`

**Interfaces:**
- Consumes: `EngramImporter(MindMapStore, CaseMemoryStore, CapsEngine, CognitiveDefaultsRegistry)`, `EngramImporter.importEngram(InputStream, ImportConfig) → ImportResult`, `InceptionConsolidationFactory.experienceConsolidation(CaseMemoryStore, MindMapStore) → ExperienceConsolidationPhase`, `BehavioralSynthesisPhase(MindMapStore, CapsEngine, SituationClassifier, int)`, `GoalResolutionPhase(MindMapStore, CognitiveGoalDecomposer, GoalLifecycleProvider)`, `CognitiveWorld.of(CognitionCore, String)`, `ConnectomeWriter.computeSha(WorldSnapshot) → String`, `ConnectomeMetadata.incepted(String, String, Instant) → ConnectomeMetadata`
- Produces: `InceptionPipeline.builder() → Builder`, `InceptionPipeline.incept(InputStream, ImportConfig) → InceptionResult`

- [ ] **Step 1: Write failing unit test with minimal engram**

Create a minimal engram JSON fixture. The test verifies the pipeline runs end-to-end and produces a valid `InceptionResult`.

```java
package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class InceptionPipelineTest {

    static final String MINIMAL_ENGRAM = """
            {
              "nodes": [
                {"name": "Alice", "type": "person", "pad": {"pleasure": 0.3, "arousal": 0.1, "dominance": 0.5}},
                {"name": "Learn painting", "type": "goal"}
              ],
              "edges": [
                {"source": "Alice", "target": "Learn painting", "type": "pursues"}
              ],
              "memories": {
                "experience": [
                  {"text": "Alice started painting at age 10", "domain": "experience",
                   "event_type": "observation", "subject": "alice",
                   "pad": {"pleasure": 0.6, "arousal": 0.3, "dominance": 0.4},
                   "confidence": 0.8}
                ],
                "mood": [],
                "reflection": [],
                "relationship": []
              },
              "entity_enrichments": {},
              "personality_profile": {
                "disposition": {"conscientiousness": "high", "risk_appetite": "low",
                                "social_orientation": "cooperative", "conflict_mode": "compromising",
                                "autonomy": "semi-autonomous", "rule_following": "principled"}
              },
              "trajectories": {}
            }
            """;

    @Test
    void inceptProducesValidConnectome() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore();
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();

        var pipeline = InceptionPipeline.builder()
                .mindMapStore(mindMap)
                .memoryStore(memory)
                .capsEngine(caps)
                .cognitiveDefaults(registry)
                .build();

        var config = new ImportConfig("tenant-test", "alice-agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.incept(input, config);

        assertNotNull(result.connectome());
        assertNotNull(result.connectome().metadata());
        assertTrue(result.connectome().metadata().isIncepted());
        assertEquals(0, result.connectome().metadata().tick());
        assertNotNull(result.connectome().metadata().sha());
        assertEquals(result.connectome().metadata().sha(), result.connectome().metadata().inceptionSha());

        assertTrue(result.importResult().nodes() > 0);
        assertTrue(result.importResult().memories() > 0);

        assertEquals(3, result.processing().consolidationPhasesRun());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=InceptionPipelineTest -Dsurefire.failIfNoTests=false`
Expected: FAIL — `InceptionPipeline` does not exist

- [ ] **Step 3: Implement InceptionPipeline**

The full builder + 4-stage orchestrator. Key implementation details:

```java
package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.drive.*;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.EngramImporter;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.memory.seeding.engram.ImportResult;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NoOpCognitiveGoalDecomposer;
import io.casehub.neocortex.mindmap.NoOpGoalLifecycleProvider;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalResolutionPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.InceptionConsolidationFactory;

import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public final class InceptionPipeline {

    private static final Instant INCEPTION_EPOCH = Instant.parse("2026-01-01T00:00:00Z");

    private final MindMapStore mindMapStore;
    private final CaseMemoryStore memoryStore;
    private final CapsEngine capsEngine;
    private final CognitiveDefaultsRegistry registry;
    private final Clock clock;

    private InceptionPipeline(Builder builder) {
        this.mindMapStore = Objects.requireNonNull(builder.mindMapStore, "mindMapStore");
        this.memoryStore = Objects.requireNonNull(builder.memoryStore, "memoryStore");
        this.capsEngine = Objects.requireNonNull(builder.capsEngine, "capsEngine");
        this.registry = Objects.requireNonNull(builder.registry, "registry");
        this.clock = builder.clock != null ? builder.clock : new SimulatedClock(INCEPTION_EPOCH);
    }

    public static Builder builder() { return new Builder(); }

    public InceptionResult incept(InputStream engram, ImportConfig config) {
        // Stage 1: Import
        var importer = new EngramImporter(mindMapStore, memoryStore, capsEngine, registry);
        var importResult = importer.importEngram(engram, config);

        // Stage 2: CAPS initialisation (already done by EntityEnrichmentPhase during import)

        // Stage 3: Consolidation
        var processing = runConsolidation(config.tenantId(), config.agentId());

        // Stage 4: Capture
        var core = assembleCore(config, clock);
        var world = CognitiveWorld.of(core, config.tenantId())
                .agents(config.agentId())
                .clock(clock);

        WorldSnapshot snapshot = world.capture();
        String sha = ConnectomeWriter.computeSha(snapshot);
        var metadata = ConnectomeMetadata.incepted(config.instanceName(), sha, clock.instant());
        var connectome = new Connectome(metadata, snapshot);

        return new InceptionResult(connectome, importResult, processing);
    }

    private ProcessingSummary runConsolidation(String tenantId, String agentId) {
        var subgraphPriority = List.of(
                SubgraphTypes.PERSON, SubgraphTypes.GOAL,
                SubgraphTypes.COGNITIVE, SubgraphTypes.BEHAVIORAL);

        // Experience graduation
        var experience = InceptionConsolidationFactory.experienceConsolidation(memoryStore, mindMapStore);
        experience.setClock(clock);
        experience.run(tenantId, subgraphPriority);

        // Behavioural synthesis
        var classifier = new RuleBasedSituationClassifier(capsEngine.topology());
        var behavioural = new BehavioralSynthesisPhase(mindMapStore, capsEngine, classifier, 20);
        behavioural.setClock(clock);
        behavioural.run(tenantId, subgraphPriority);

        // Goal resolution
        var goals = new GoalResolutionPhase(mindMapStore,
                new NoOpCognitiveGoalDecomposer(), new NoOpGoalLifecycleProvider());
        goals.run(tenantId, subgraphPriority);

        return collectStats(tenantId);
    }

    private ProcessingSummary collectStats(String tenantId) {
        // Count graduated experiences: COGNITIVE subgraph nodes
        int graduated = mindMapStore.search(
                MindMapQuery.builder(tenantId).subgraph(SubgraphTypes.COGNITIVE).build()).size();
        // Count crystallised attractors: BEHAVIORAL subgraph nodes
        int attractors = mindMapStore.search(
                MindMapQuery.builder(tenantId).subgraph(SubgraphTypes.BEHAVIORAL).build()).size();
        // Count goals
        int goalsResolved = mindMapStore.search(
                MindMapQuery.builder(tenantId).subgraph(SubgraphTypes.GOAL).build()).size();

        return new ProcessingSummary(graduated, attractors, goalsResolved, 3);
    }

    private CognitionCore assembleCore(ImportConfig config, Clock clock) {
        // Minimal core for world capture — no ticks will be run
        var moodConfig = new MoodConfig();
        var mood = new MoodOrchestrator(moodConfig, clock);

        var driveConfig = new DriveConfig();
        var drives = new DriveOrchestrator(
                new DriveComposer(List.of(), driveConfig, clock, mood),
                driveConfig, clock, mood);

        return CognitivePipelineBuilder.create(mood, drives)
                .mindMapStore(mindMapStore)
                .config(CognitionConfig.none())
                .clock(clock)
                .build();
    }

    public static final class Builder {
        private MindMapStore mindMapStore;
        private CaseMemoryStore memoryStore;
        private CapsEngine capsEngine;
        private CognitiveDefaultsRegistry registry;
        private Clock clock;

        public Builder mindMapStore(MindMapStore store) { this.mindMapStore = store; return this; }
        public Builder memoryStore(CaseMemoryStore store) { this.memoryStore = store; return this; }
        public Builder capsEngine(CapsEngine engine) { this.capsEngine = engine; return this; }
        public Builder cognitiveDefaults(CognitiveDefaultsRegistry registry) { this.registry = registry; return this; }
        public Builder clock(Clock clock) { this.clock = clock; return this; }
        public InceptionPipeline build() { return new InceptionPipeline(this); }
    }
}
```

**Note:** The exact constructor signatures for `MoodOrchestrator`, `DriveOrchestrator`, `DriveComposer`, and `CognitivePipelineBuilder.create()` must be verified against the source at implementation time using `ide_find_class` and reading constructors. The pseudocode above shows the intent; adjust parameter lists to match actual signatures.

**Note:** The `CognitionConfig.none()` method must be verified — if it doesn't exist, use `new CognitionConfig(false, false, ...)` with all subsystems disabled, or `CognitionConfig.all()` since no ticks are run.

**Note:** `MindMapQuery.builder(tenantId).subgraph(type)` must be verified against the actual API. Use `ide_find_class` to check `MindMapQuery` and its builder.

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=InceptionPipelineTest`
Expected: PASS

If it fails due to constructor signature mismatches, use `ide_find_class` to look up the actual constructors for `MoodOrchestrator`, `DriveOrchestrator`, `DriveComposer`, `CognitivePipelineBuilder`, `MindMapQuery`, and `CognitionConfig.none()`. Adjust the implementation accordingly.

- [ ] **Step 5: Commit**

```bash
git add cognition/src/main/java/io/casehub/neocortex/cognition/world/InceptionPipeline.java
git add cognition/src/test/java/io/casehub/neocortex/cognition/world/InceptionPipelineTest.java
git commit -m "feat(world): InceptionPipeline — engram to connectome-0

4-stage pipeline: import → CAPS init → consolidation → world capture.
Builder pattern, plain Java, deterministic via SimulatedClock.

Refs #1341"
```

---

## Batch 3: Integration + determinism verification

### Task 3: Darwin inception integration test + determinism

**Files:**
- Create: `cognition/src/test/java/io/casehub/neocortex/cognition/world/DarwinInceptionTest.java`

**Interfaces:**
- Consumes: `InceptionPipeline.builder()...build().incept(InputStream, ImportConfig) → InceptionResult`, `ConnectomeWriter.write(Connectome) → String`, `ConnectomeWriter.read(String) → Connectome`, `WorldJson.canonical(WorldSnapshot) → String`

- [ ] **Step 1: Write Darwin integration test**

```java
package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class DarwinInceptionTest {

    private static final Instant EPOCH = Instant.parse("2026-01-01T00:00:00Z");
    private static final String TENANT = "tenant-darwin";
    private static final String AGENT = "darwin-agent";

    private InputStream darwinEngram() {
        var stream = getClass().getResourceAsStream("/engrams/darwin-engram.json");
        assertNotNull(stream, "Darwin engram not found on classpath");
        return stream;
    }

    private InceptionPipeline buildPipeline(InMemoryMindMapStore mindMap,
                                             InMemoryMemoryStore memory,
                                             InMemoryCapsEngine caps) {
        var clock = new SimulatedClock(EPOCH);
        mindMap.setIdSource(IdSource.sequence("node"));
        mindMap.setClock(clock);
        memory.setIdSource(IdSource.sequence("mem"));

        return InceptionPipeline.builder()
                .mindMapStore(mindMap)
                .memoryStore(memory)
                .capsEngine(caps)
                .cognitiveDefaults(new CognitiveDefaultsRegistry())
                .clock(clock)
                .build();
    }

    @Test
    void darwinEngramProducesValidConnectome() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore();
        var caps = new InMemoryCapsEngine();

        var pipeline = buildPipeline(mindMap, memory, caps);
        var config = new ImportConfig(TENANT, AGENT, "Charles Darwin", "darwin");

        var result = pipeline.incept(darwinEngram(), config);

        assertTrue(result.connectome().metadata().isIncepted());
        assertTrue(result.importResult().nodes() > 100,
                "Expected 200+ nodes, got " + result.importResult().nodes());
        assertTrue(result.importResult().memories() > 200,
                "Expected 400+ memories, got " + result.importResult().memories());
        assertTrue(result.processing().consolidationPhasesRun() == 3);
    }

    @Test
    void restoreProducesIdenticalCanonicalOutput() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore();
        var caps = new InMemoryCapsEngine();

        var pipeline = buildPipeline(mindMap, memory, caps);
        var config = new ImportConfig(TENANT, AGENT, "Charles Darwin", "darwin");
        var result = pipeline.incept(darwinEngram(), config);

        // Write and read back
        String json = ConnectomeWriter.write(result.connectome());
        Connectome restored = ConnectomeWriter.read(json);

        // Verify SHA survives serialization
        assertEquals(result.connectome().metadata().sha(), restored.metadata().sha());

        // Verify canonical form is identical
        String originalCanonical = WorldJson.canonical(result.connectome().snapshot());
        String restoredCanonical = WorldJson.canonical(restored.snapshot());
        assertEquals(originalCanonical, restoredCanonical);
    }

    @Test
    void twoRunsProduceIdenticalConnectomes() {
        // Run 1
        var mindMap1 = new InMemoryMindMapStore();
        var memory1 = new InMemoryMemoryStore();
        var caps1 = new InMemoryCapsEngine();
        var pipeline1 = buildPipeline(mindMap1, memory1, caps1);
        var config = new ImportConfig(TENANT, AGENT, "Charles Darwin", "darwin");
        var result1 = pipeline1.incept(darwinEngram(), config);

        // Run 2 — fresh stores, same IdSource prefixes and clock
        var mindMap2 = new InMemoryMindMapStore();
        var memory2 = new InMemoryMemoryStore();
        var caps2 = new InMemoryCapsEngine();
        var pipeline2 = buildPipeline(mindMap2, memory2, caps2);
        var result2 = pipeline2.incept(darwinEngram(), config);

        // Identical canonical output = identical brain
        String canonical1 = WorldJson.canonical(result1.connectome().snapshot());
        String canonical2 = WorldJson.canonical(result2.connectome().snapshot());
        assertEquals(canonical1, canonical2, "Two runs of the same engram must produce identical connectomes");
        assertEquals(result1.connectome().metadata().sha(), result2.connectome().metadata().sha());
    }
}
```

**Note:** The Darwin engram JSON must be on the test classpath. Check if `DarwinEngramIntegrationTest` in `memory-seeding` already has the fixture. If the engram is at `memory-seeding/src/test/resources/engrams/darwin-engram.json`, copy it to `cognition/src/test/resources/engrams/darwin-engram.json` or add `memory-seeding` test-jar as a test dependency. Use `ide_find_file` to locate the engram fixture.

**Note:** `InMemoryMemoryStore.setIdSource()` and `InMemoryMindMapStore.setIdSource()`/`setClock()` must be verified. If they don't exist, the stores use internal ID generation and the determinism test may need adjustment. Use `ide_find_references` to check how `LongRunPipeline` handles this.

- [ ] **Step 2: Run tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=DarwinInceptionTest`
Expected: PASS for all 3 tests

If determinism test fails, investigate non-deterministic sources using diff of the two canonical outputs. Common causes: `Map.copyOf()` iteration order (fix: use `TreeMap`), `System.currentTimeMillis()` in MonotonicId (fix: ensure stores use the SimulatedClock), random UUIDs (fix: ensure IdSource.sequence is set on all stores).

- [ ] **Step 3: Run full module test suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition`
Expected: All existing tests still pass

- [ ] **Step 4: Commit**

```bash
git add cognition/src/test/java/io/casehub/neocortex/cognition/world/DarwinInceptionTest.java
git add cognition/src/test/resources/engrams/ 2>/dev/null
git commit -m "test(world): Darwin inception integration + determinism verification

Full Darwin engram → connectome-0 end-to-end.
Restore verification via canonical byte comparison.
Determinism: two runs produce identical connectomes.

Refs #1341"
```

---

## Batch 4: Build verification

### Task 4: Full build + clean up

**Files:**
- None new — verification only

- [ ] **Step 1: Run full project build**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install -pl cognition,mindmap-intelligence -am`
Expected: BUILD SUCCESS with all tests passing

- [ ] **Step 2: Run full test suite including longitudinal**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition-longitudinal`
Expected: All existing longitudinal tests still pass (the new memory-seeding dependency on cognition should not break them)

- [ ] **Step 3: Verify no regressions in memory-seeding tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding`
Expected: All 63 existing tests pass

- [ ] **Step 4: Final commit if any adjustments needed**

Only if previous steps revealed issues that required fixes.

---

## References

- `docs/specs/issue-1338-inception-pipeline/2026-12-09-inception-pipeline-design.md` — design spec
- `memory-seeding/src/main/java/.../engram/EngramImporter.java` — import pipeline (#1339)
- `cognition/src/main/java/.../world/CognitiveWorld.java` — world capture/restore
- `cognition/src/main/java/.../world/Connectome.java` — connectome record
- `cognition/src/main/java/.../world/ConnectomeWriter.java` — serialization + SHA
- `cognition/src/main/java/.../world/WorldJson.java` — canonical serialization
- `cognition-longitudinal/.../LongRunPipeline.java` — full wiring reference
- `cognition-longitudinal/.../WorldScenario.java` — consolidation + save point pattern
- `cognition-longitudinal/.../LongitudinalConsolidationAccess.java` — package-private accessor pattern
- `mindmap-intelligence/.../consolidation/ExperienceConsolidationPhase.java` — graduation
- `mindmap-intelligence/.../consolidation/BehavioralSynthesisPhase.java` — attractor crystallisation
- `mindmap-intelligence/.../consolidation/GoalResolutionPhase.java` — goal graph wiring
- GitHub #1341, #1338
