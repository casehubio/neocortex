package io.casehub.neocortex.generation.bioml;

import org.jspecify.annotations.Nullable;
import java.util.List;

public record MemoryScope(
        @Nullable String period,
        List<String> relatedEntities,
        List<String> mentionedEntities,
        @Nullable String developmentalPeriod
) {
    public MemoryScope {
        relatedEntities = List.copyOf(relatedEntities);
        mentionedEntities = List.copyOf(mentionedEntities);
    }

    public static MemoryScope empty() {
        return new MemoryScope(null, List.of(), List.of(), null);
    }

    public MemoryScope withPeriod(String period) {
        return new MemoryScope(period, relatedEntities, mentionedEntities, developmentalPeriod);
    }

    public MemoryScope withEntities(List<String> related, List<String> mentioned) {
        return new MemoryScope(period, related, mentioned, developmentalPeriod);
    }

    public MemoryScope withDevelopmentalPeriod(String dp) {
        return new MemoryScope(period, relatedEntities, mentionedEntities, dp);
    }
}
