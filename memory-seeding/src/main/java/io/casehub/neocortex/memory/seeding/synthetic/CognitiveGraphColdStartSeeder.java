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

    private final Instance<EffectiveCognitiveDefaults> effectiveDefaultsInstance;
    private final Instance<MindMapStore> mindMapStoreInstance;
    private final Instance<CaseMemoryStore> memoryStoreInstance;
    private final Instance<CapsEngine> capsEngineInstance;

    @Inject
    public CognitiveGraphColdStartSeeder(
            Instance<EffectiveCognitiveDefaults> effectiveDefaults,
            Instance<MindMapStore> mindMapStore,
            Instance<CaseMemoryStore> memoryStore,
            Instance<CapsEngine> capsEngine) {
        this.effectiveDefaultsInstance = effectiveDefaults;
        this.mindMapStoreInstance = mindMapStore;
        this.memoryStoreInstance = memoryStore;
        this.capsEngineInstance = capsEngine;
    }

    public CognitiveGraphColdStartSeeder(
            EffectiveCognitiveDefaults effectiveDefaults,
            MindMapStore mindMapStore,
            CaseMemoryStore memoryStore,
            CapsEngine capsEngine,
            Object pipeline) {
        this.effectiveDefaultsInstance = new ResolvedInstance<>(effectiveDefaults);
        this.mindMapStoreInstance = new ResolvedInstance<>(mindMapStore);
        this.memoryStoreInstance = new ResolvedInstance<>(memoryStore);
        this.capsEngineInstance = new ResolvedInstance<>(capsEngine);
    }

    @Override
    public SeedResult seed(String agentId, String tenantId) {
        if (!effectiveDefaultsInstance.isResolvable() || !mindMapStoreInstance.isResolvable()
                || !memoryStoreInstance.isResolvable() || !capsEngineInstance.isResolvable()) {
            return SeedResult.NOTHING_TO_SEED;
        }

        var memoryStore = memoryStoreInstance.get();
        var mindMapStore = mindMapStoreInstance.get();

        if (hasExistingContent(agentId, tenantId, memoryStore)) {
            return SeedResult.ALREADY_SEEDED;
        }

        var defaults = effectiveDefaultsInstance.get().forAgentOrDefaults(tenantId, agentId);
        var disposition = defaults.descriptor() != null
                ? defaults.descriptor().disposition() : null;
        if (disposition == null) {
            return SeedResult.NOTHING_TO_SEED;
        }

        var request = new GenerationRequest(
                agentId, tenantId, defaults, disposition,
                mindMapStore, memoryStore, capsEngineInstance.get(),
                null,
                GenerationConfig.defaults());

        var result = new CognitiveGraphGenerator().generate(request);

        // The generator writes the affinity goals itself; writing them here as well gave every
        // declared affinity two goal nodes.
        int totalNodes = result.cognitiveNodesCreated()
                + result.behaviouralNodesCreated() + result.affinityGoalsCreated();

        return new SeedResult(
                result.memoriesCreated() + result.affectPointsCreated(),
                totalNodes,
                false);
    }

    // PROVENANCE(seed.coldStart.skipWhenAnyExperience): engineering choice — no seeding when the agent already has any experience memory; register.
    private static boolean hasExistingContent(String agentId, String tenantId,
                                               CaseMemoryStore store) {
        var memories = store.query(
                MemoryQuery.forSubject(
                        Subject.of("agent", agentId),
                        new MemoryDomain("experience"),
                        tenantId
                ).withLimit(1));
        return !memories.isEmpty();
    }

    private static final class ResolvedInstance<T> implements Instance<T> {
        private final T value;
        ResolvedInstance(T value) { this.value = value; }
        @Override public Instance<T> select(java.lang.annotation.Annotation... qualifiers) { return this; }
        @Override public <U extends T> Instance<U> select(Class<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public <U extends T> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public boolean isUnsatisfied() { return value == null; }
        @Override public boolean isAmbiguous() { return false; }
        @Override public boolean isResolvable() { return value != null; }
        @Override public T get() { return value; }
        @Override public void destroy(T instance) {}
        @Override public Handle<T> getHandle() { throw new UnsupportedOperationException(); }
        @Override public Iterable<? extends Handle<T>> handles() { throw new UnsupportedOperationException(); }
        @Override public java.util.Iterator<T> iterator() { return value != null ? java.util.List.of(value).iterator() : java.util.Collections.emptyIterator(); }
    }
}
