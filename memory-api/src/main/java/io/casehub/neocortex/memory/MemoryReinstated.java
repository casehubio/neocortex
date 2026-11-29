package io.casehub.neocortex.memory;

import java.time.Instant;
import java.util.Objects;

/**
 * CDI event fired after {@link CaseMemoryStore#reinstate} reinstated a memory (the counterpart of the
 * CBR store's {@code CbrRecordReinstated.ByCase}).
 */
public record MemoryReinstated(String tenantId, String memoryId, Instant reinstatedAt) {
    public MemoryReinstated {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(memoryId, "memoryId");
        Objects.requireNonNull(reinstatedAt, "reinstatedAt");
    }
}
