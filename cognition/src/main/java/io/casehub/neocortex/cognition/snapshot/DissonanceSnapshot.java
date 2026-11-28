package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.dissonance.TensionSnapshot;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * An agent's dissonance state.
 *
 * @param tensions active tensions as last read by consolidation; null when consolidation has not reported any
 * @param raised   tension node ids already brought to the agent's attention
 */
public record DissonanceSnapshot(@Nullable List<TensionSnapshot> tensions, Set<String> raised) {
    public DissonanceSnapshot {
        tensions = tensions != null ? List.copyOf(tensions) : null;
        raised = Set.copyOf(raised);
    }
}
