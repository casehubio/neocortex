package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognition.core.ColdStartSeeder;
import io.casehub.neocortex.cognition.core.SeedResult;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.mindmap.MindMapStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

@ApplicationScoped
public class CognitiveGraphColdStartSeeder implements ColdStartSeeder {

    private final EffectiveCognitiveDefaults effectiveDefaults;
    private final MindMapStore mindMapStore;
    private final CaseMemoryStore memoryStore;
    private final CapsEngine capsEngine;
    private final Object pipeline;

    @Inject
    public CognitiveGraphColdStartSeeder(
            Instance<EffectiveCognitiveDefaults> effectiveDefaults,
            Instance<MindMapStore> mindMapStore,
            Instance<CaseMemoryStore> memoryStore,
            Instance<CapsEngine> capsEngine) {
        this.effectiveDefaults = effectiveDefaults.isResolvable() ? effectiveDefaults.get() : null;
        this.mindMapStore = mindMapStore.isResolvable() ? mindMapStore.get() : null;
        this.memoryStore = memoryStore.isResolvable() ? memoryStore.get() : null;
        this.capsEngine = capsEngine.isResolvable() ? capsEngine.get() : null;
        this.pipeline = null;
    }

    public CognitiveGraphColdStartSeeder(
            EffectiveCognitiveDefaults effectiveDefaults,
            MindMapStore mindMapStore,
            CaseMemoryStore memoryStore,
            CapsEngine capsEngine,
            Object pipeline) {
        this.effectiveDefaults = effectiveDefaults;
        this.mindMapStore = mindMapStore;
        this.memoryStore = memoryStore;
        this.capsEngine = capsEngine;
        this.pipeline = pipeline;
    }

    @Override
    public SeedResult seed(String agentId, String tenantId) {
        if (effectiveDefaults == null || mindMapStore == null
                || memoryStore == null || capsEngine == null) {
            return SeedResult.NOTHING_TO_SEED;
        }

        if (hasExistingContent(agentId, tenantId)) {
            return SeedResult.ALREADY_SEEDED;
        }

        var defaults = effectiveDefaults.forAgentOrDefaults(tenantId, agentId);
        var disposition = defaults.descriptor() != null
                ? defaults.descriptor().disposition() : null;
        if (disposition == null) {
            return SeedResult.NOTHING_TO_SEED;
        }

        var request = new GenerationRequest(
                agentId, tenantId, defaults, disposition,
                mindMapStore, memoryStore, capsEngine,
                pipeline,
                GenerationConfig.defaults());

        var result = new CognitiveGraphGenerator().generate(request);

        int affinityGoals = 0;
        var affinityProfile = defaults.affinityProfile();
        if (affinityProfile != null) {
            affinityGoals = SyntheticGraphWriter.writeAffinityGoals(
                    agentId, tenantId, affinityProfile, mindMapStore);
        }

        int totalNodes = result.cognitiveNodesCreated()
                + result.behaviouralNodesCreated() + affinityGoals;

        return new SeedResult(
                result.memoriesCreated() + result.affectPointsCreated(),
                totalNodes,
                false);
    }

    private boolean hasExistingContent(String agentId, String tenantId) {
        var memories = memoryStore.query(
                MemoryQuery.forSubject(
                        Subject.of("agent", agentId),
                        new MemoryDomain("experience"),
                        tenantId
                ).withLimit(1));
        return !memories.isEmpty();
    }
}
