package io.casehub.neocortex.memory;

import java.time.Instant;

/**
 * Supersession state of one memory, as {@link CaseMemoryStore#getSupersessionStatus} and
 * {@link CaseMemoryStore#findSupersededMemories} report it. Mirrors the CBR store's
 * {@code io.casehub.neocortex.memory.cbr.SupersessionStatus}, with {@code memoryId} in place of
 * {@code caseId}.
 *
 * @param memoryId            the memory; {@code null} in {@link #NOT_SUPERSEDED} for a memory the store does not hold
 * @param superseded          whether the memory is superseded now
 * @param supersededAt        when it was superseded (null when not superseded)
 * @param supersedingMemoryId the memory that replaced it, if any
 * @param reason              why it was superseded
 * @param reinstatedAt        when it was last reinstated, if ever
 */
public record MemorySupersessionStatus(
        String memoryId,
        boolean superseded,
        Instant supersededAt,
        String supersedingMemoryId,
        String reason,
        Instant reinstatedAt
) {
    /** Status of a memory that is not superseded and of a memory the store does not hold. */
    public static final MemorySupersessionStatus NOT_SUPERSEDED =
            new MemorySupersessionStatus(null, false, null, null, null, null);

    public boolean wasReinstated() {
        return reinstatedAt != null;
    }
}
