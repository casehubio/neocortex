package io.casehub.neocortex.cognition.temporal;

import io.casehub.neocortex.cognitive.index.AttentionItem;

import java.util.List;
import java.util.Set;

public interface TemporalFocusOrchestrator {
    void tick(String agentId, String tenantId, Set<String> relevantSubjects);

    /** Focus of the most recently ticked agent. Only meaningful when one agent uses this instance. */
    List<AttentionItem> lastFocus();

    /**
     * Focus computed by this agent's last tick. Implementations that serve several agents must
     * override this; the default keeps single-agent implementations working.
     */
    default List<AttentionItem> lastFocus(String agentId, String tenantId) {
        return lastFocus();
    }
}
