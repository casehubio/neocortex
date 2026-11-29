package io.casehub.neocortex.memory;

import java.time.Instant;
import java.util.Objects;

/**
 * CDI event fired after {@link CaseMemoryStore#supersede} superseded a memory (the counterpart of the
 * CBR store's {@code CbrRecordSuperseded.ByCase}). Fired by the memory module's
 * {@code SupersessionNotificationCaseMemoryStore}.
 */
public record MemorySuperseded(String tenantId, String memoryId, String supersedingMemoryId,
                               String reason, Instant supersededAt) {
    public MemorySuperseded {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(memoryId, "memoryId");
        Objects.requireNonNull(supersededAt, "supersededAt");
    }
}
