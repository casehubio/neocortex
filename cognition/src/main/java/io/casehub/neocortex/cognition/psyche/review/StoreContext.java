package io.casehub.neocortex.cognition.psyche.review;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.util.Objects;

public record StoreContext(
        MindMapStore mindMap,
        CaseMemoryStore memory,
        CapsEngine caps,
        CognitiveDefaultsRegistry defaults,
        String tenantId
) {
    public StoreContext {
        Objects.requireNonNull(mindMap, "mindMap");
        Objects.requireNonNull(memory, "memory");
        Objects.requireNonNull(caps, "caps");
        Objects.requireNonNull(defaults, "defaults");
        Objects.requireNonNull(tenantId, "tenantId");
    }
}
