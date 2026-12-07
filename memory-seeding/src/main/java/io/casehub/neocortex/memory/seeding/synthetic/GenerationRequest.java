package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public record GenerationRequest(
        String agentId,
        String tenantId,
        CognitiveDefaults defaults,
        DispositionAxes disposition,
        MindMapStore mindMapStore,
        CaseMemoryStore memoryStore,
        CapsEngine capsEngine,
        @Nullable Object pipeline,
        GenerationConfig config
) {
    public GenerationRequest {
        Objects.requireNonNull(agentId, "agentId");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(defaults, "defaults");
        Objects.requireNonNull(disposition, "disposition");
        Objects.requireNonNull(mindMapStore, "mindMapStore");
        Objects.requireNonNull(memoryStore, "memoryStore");
        Objects.requireNonNull(capsEngine, "capsEngine");
        Objects.requireNonNull(config, "config");
    }
}
