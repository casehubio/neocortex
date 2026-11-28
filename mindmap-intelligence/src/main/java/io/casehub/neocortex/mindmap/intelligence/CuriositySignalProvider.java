package io.casehub.neocortex.mindmap.intelligence;

import java.util.List;
import java.util.Set;

public interface CuriositySignalProvider {
    List<CuriositySignal> computeSignals(String tenantId, Set<String> recentEntityIds);

    /** Signals weighted for one agent's curiosity profile; tenant-wide by default. */
    default List<CuriositySignal> computeSignals(String tenantId, String agentId, Set<String> recentEntityIds) {
        return computeSignals(tenantId, recentEntityIds);
    }
}
