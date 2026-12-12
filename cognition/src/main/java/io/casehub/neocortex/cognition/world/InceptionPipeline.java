package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.EngramImporter;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.memory.seeding.engram.ImportResult;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalResolutionPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.InceptionConsolidationFactory;
import io.casehub.neocortex.mindmap.runtime.NoOpCognitiveGoalDecomposer;
import io.casehub.neocortex.mindmap.runtime.NoOpGoalLifecycleProvider;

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

    public static Builder builder() {
        return new Builder();
    }

    public InceptionResult incept(InputStream engram, ImportConfig config) {
        // Stage 1: Import
        var importer = new EngramImporter(mindMapStore, memoryStore, capsEngine, registry, clock);
        var importResult = importer.importEngram(engram, config);

        // Stage 2: CAPS initialisation is handled by EntityEnrichmentPhase during import

        // Stage 3: Consolidation
        var processing = runConsolidation(config.tenantId());

        // Stage 4: Capture
        var core = assembleCore();
        var world = CognitiveWorld.of(core, config.tenantId())
                .agents(config.agentId())
                .clock(clock);

        WorldSnapshot snapshot = world.capture();
        String sha = ConnectomeWriter.computeSha(snapshot);
        var metadata = ConnectomeMetadata.incepted(config.instanceName(), sha, clock.instant());
        var connectome = new Connectome(metadata, snapshot);

        return new InceptionResult(connectome, importResult, processing);
    }

    private ProcessingSummary runConsolidation(String tenantId) {
        var subgraphPriority = List.of(
                SubgraphTypes.PERSON, SubgraphTypes.GOAL,
                SubgraphTypes.COGNITIVE, SubgraphTypes.BEHAVIORAL);

        var experience = InceptionConsolidationFactory.experienceConsolidation(memoryStore, mindMapStore);
        experience.setClock(clock);
        experience.run(tenantId, subgraphPriority);

        var classifier = new RuleBasedSituationClassifier(capsEngine.topology());
        var behavioural = new BehavioralSynthesisPhase(mindMapStore, capsEngine, classifier, 20);
        behavioural.setClock(clock);
        behavioural.run(tenantId, subgraphPriority);

        var goals = new GoalResolutionPhase(mindMapStore,
                new NoOpCognitiveGoalDecomposer(), new NoOpGoalLifecycleProvider());
        goals.run(tenantId, subgraphPriority);

        return collectStats(tenantId);
    }

    private ProcessingSummary collectStats(String tenantId) {
        int graduated = mindMapStore.search(
                MindMapQuery.of(tenantId, 1000).withType(SubgraphTypes.COGNITIVE)).size();
        int attractors = mindMapStore.search(
                MindMapQuery.of(tenantId, 1000).withType(SubgraphTypes.BEHAVIORAL)).size();
        int goalsResolved = mindMapStore.search(
                MindMapQuery.of(tenantId, 1000).withType(SubgraphTypes.GOAL)).size();

        return new ProcessingSummary(graduated, attractors, goalsResolved, 3);
    }

    private CognitionCore assembleCore() {
        var mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
        var driveConfig = DriveConfig.defaults();
        io.casehub.neocortex.cognition.drive.DriveSource noop =
                (agentId, tenantId) -> new io.casehub.neocortex.cognition.drive.DriveIntensity(
                        io.casehub.neocortex.cognition.drive.DriveAxis.CURIOSITY, 0.0, "inception-noop");
        var drives = new DriveOrchestrator(noop, noop, noop, noop,
                mood, new DriveComposer(), driveConfig, clock);

        var core = CognitivePipelineBuilder.create(mood, drives)
                .mindMapStore(mindMapStore)
                .capsEngine(capsEngine)
                .config(CognitionConfig.none())
                .clock(clock)
                .idSource(IdSource.sequence("core"))
                .build();
        core.registerWorldComponent("memory", memoryStore);
        return core;
    }

    public static final class Builder {
        private MindMapStore mindMapStore;
        private CaseMemoryStore memoryStore;
        private CapsEngine capsEngine;
        private CognitiveDefaultsRegistry registry;
        private Clock clock;

        private Builder() {}

        public Builder mindMapStore(MindMapStore store) {
            this.mindMapStore = store;
            return this;
        }

        public Builder memoryStore(CaseMemoryStore store) {
            this.memoryStore = store;
            return this;
        }

        public Builder capsEngine(CapsEngine engine) {
            this.capsEngine = engine;
            return this;
        }

        public Builder cognitiveDefaults(CognitiveDefaultsRegistry registry) {
            this.registry = registry;
            return this;
        }

        public Builder clock(Clock clock) {
            this.clock = clock;
            return this;
        }

        public InceptionPipeline build() {
            return new InceptionPipeline(this);
        }
    }
}
