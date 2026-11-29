package io.casehub.neocortex.memory;

import io.casehub.neocortex.cognitive.Confidence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a case memory store holds for one tenant, as plain values: the save-point form of a store
 * (see {@code io.casehub.neocortex.cognitive.world.Snapshottable}). Backend-neutral. Memories are
 * ordered by id (insertion order for {@code MonotonicId} and sequence ids); superseded memories are
 * included with their supersession state.
 *
 * @param idPosition how many ids the store's {@code SequenceIdSource} had handed out, or null when
 *                   the store mints {@code MonotonicId}s
 */
public record MemoryStoreSnapshot(String tenantId, Long idPosition, List<Entry> memories) {

    public MemoryStoreSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        memories = List.copyOf(memories);
    }

    /**
     * One memory. {@code principalId} is in {@code PrincipalId.value()} form; {@code sharedWith} is
     * sorted; the supersession fields are null for a memory that was never superseded.
     */
    public record Entry(String memoryId, String subjectType, String subjectId, String domain, String caseId,
                        String text, Map<String, String> attributes, Instant createdAt, Confidence confidence,
                        Double pleasure, Double arousal, Double dominance, String principalId,
                        List<String> sharedWith, Instant supersededAt, String supersedingMemoryId,
                        String supersessionReason, Instant reinstatedAt) {
        public Entry {
            attributes = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(Map.copyOf(attributes)));
            sharedWith = List.copyOf(sharedWith);
        }
    }
}
