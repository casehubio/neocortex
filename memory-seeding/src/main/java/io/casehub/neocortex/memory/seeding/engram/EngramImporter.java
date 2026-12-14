package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;

import io.casehub.neocortex.memory.Subject;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

public class EngramImporter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MindMapStore mindMapStore;
    private final CaseMemoryStore memoryStore;
    private final CapsEngine capsEngine;
    private final CognitiveDefaultsRegistry registry;
    private final java.time.Clock clock;

    public EngramImporter(MindMapStore mindMapStore, CaseMemoryStore memoryStore,
                          CapsEngine capsEngine, CognitiveDefaultsRegistry registry) {
        this(mindMapStore, memoryStore, capsEngine, registry, java.time.Clock.systemUTC());
    }

    /**
     * As above, with the clock the import stamps time-of-import values on (the mood baseline). An import into a
     * world on a simulated clock must not read the wall clock, or two imports of one engram differ (A16).
     */
    public EngramImporter(MindMapStore mindMapStore, CaseMemoryStore memoryStore,
                          CapsEngine capsEngine, CognitiveDefaultsRegistry registry, java.time.Clock clock) {
        this.clock = Objects.requireNonNull(clock);
        this.mindMapStore = Objects.requireNonNull(mindMapStore);
        this.memoryStore = Objects.requireNonNull(memoryStore);
        this.capsEngine = Objects.requireNonNull(capsEngine);
        this.registry = Objects.requireNonNull(registry);
    }

    public ImportResult importEngram(InputStream engram, ImportConfig config) {
        JsonNode root;
        try {
            root = MAPPER.readTree(engram);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to parse engram", e);
        }
        var ctx = new ImportContext();

        SubgraphCreationPhase.execute(mindMapStore, config.tenantId(), ctx);
        NodeImportPhase.execute(root.get("nodes"), mindMapStore, config.tenantId(), ctx, config.agentId());
        EdgeImportPhase.execute(root.get("edges"), mindMapStore, config.tenantId(), ctx);

        var subject = resolveSubject(root, config);
        var owner = EngramOwner.of(config);
        MemoryImportPhase.execute(root.get("memories"), memoryStore, config.tenantId(), ctx, subject, owner);
        CooccurrenceEdgePhase.execute(root.get("memories"), mindMapStore, config.tenantId(), ctx);
        GoalLinkagePhase.execute(root.get("nodes"), mindMapStore, config.tenantId(), ctx, config.subjectName());
        GoalNearMissPhase.execute(root, mindMapStore, config.tenantId(), ctx);
        MoodBaselinePhase.execute(root.get("memories"), memoryStore, config.tenantId(), config.agentId(), clock.instant());
        EntityEnrichmentPhase.execute(root.get("entity_enrichments"), mindMapStore, memoryStore,
                capsEngine, config.tenantId(), config.agentId(), ctx, subject, owner);
        PersonalityImportPhase.execute(root.get("personality_profile"), mindMapStore,
                registry, config.agentId(), ctx, config.tenantId(), config.subjectName());
        TrajectoryImportPhase.execute(root.get("trajectories"), memoryStore,
                config.tenantId(), ctx, subject, owner);

        VocabularyRegistrationPhase.execute(mindMapStore, ctx.edgeTypes());

        ImportQualityGate.analyze(mindMapStore, memoryStore, config.tenantId(), subject, ctx.qualityReport());

        var s = ctx.stats();
        return new ImportResult(s.nodeCount, s.edgeCount, s.memoryCount,
                s.enrichmentsApplied, s.trajectoriesImported,
                s.personalityDerived, config.subjectName(), ctx.qualityReport());
    }

    private static Subject resolveSubject(JsonNode root, ImportConfig config) {
        String subjectId = root.has("subject") ? root.get("subject").asText() : config.subjectName().toLowerCase();
        return new Subject("person", subjectId);
    }


}
