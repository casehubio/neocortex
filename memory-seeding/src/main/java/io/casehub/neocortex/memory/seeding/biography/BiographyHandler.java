package io.casehub.neocortex.memory.seeding.biography;

import java.util.Set;

public interface BiographyHandler {
    Set<String> handledTypes();
    void handle(BiographyProfile profile, String agentId, String tenantId);

    /**
     * The clock the handler stamps imported state with (confidence reference times, mood times).
     * The default ignores it; handlers that stamp times override it. Without a call they use the
     * system clock.
     */
    default void setClock(java.time.Clock clock) {}
}
