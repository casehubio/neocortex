package io.casehub.neocortex.cognitive.index;

import java.util.Map;
import java.util.Set;

public record RoleDefinition(
    String name,
    String parent,
    Set<String> tags,
    Map<String, SignalCondition> conditions,
    double hysteresis
) {
    public RoleDefinition {
        tags = tags != null ? Set.copyOf(tags) : Set.of();
        conditions = conditions != null ? Map.copyOf(conditions) : Map.of();
    }
}
