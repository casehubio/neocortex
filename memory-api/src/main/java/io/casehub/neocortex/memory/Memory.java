package io.casehub.neocortex.memory;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.platform.api.identity.PrincipalId;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

public record Memory(
        String memoryId,
        Subject subject,
        MemoryDomain domain,
        String tenantId,
        String caseId,
        String text,
        Map<String, String> attributes,
        Instant createdAt,
        Confidence confidence, Double pleasure, Double arousal, Double dominance,
        PrincipalId principalId,
        Set<String> sharedWith) {
    public Memory {
        // Sorted, so iteration over a memory's attributes is the same in every run and every JVM.
        attributes = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(Map.copyOf(attributes)));
        sharedWith = sharedWith != null
                     ? java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(Set.copyOf(sharedWith))) : Set.of();
    }

    @Deprecated(forRemoval = true)
    public Memory(String memoryId, String entityId, MemoryDomain domain, String tenantId,
                  String caseId, String text, Map<String, String> attributes, Instant createdAt,
                  Confidence confidence, Double pleasure, Double arousal, Double dominance) {
        this(memoryId, Subject.of("unknown", entityId), domain, tenantId, caseId, text,
             attributes, createdAt, confidence, pleasure, arousal, dominance, null, null);
    }

    @Deprecated(forRemoval = true)
    public String entityId() {
        return subject.id();
    }
}
