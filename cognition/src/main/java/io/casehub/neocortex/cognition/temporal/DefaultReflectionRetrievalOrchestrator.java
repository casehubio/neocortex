package io.casehub.neocortex.cognition.temporal;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.ReflectionEntry;
import io.casehub.neocortex.memory.reflection.ReflectionAttributeKeys;
import io.casehub.neocortex.memory.reflection.ReflectionQuery;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Brings an agent's own stored reflections back into view. Reflections are written by the
 * reflection service after consolidation; without retrieval they are never read again and so
 * cannot inform what the agent does next (Park et al. 2023, generative agents: reflections
 * are retrieved alongside observations).
 *
 * <p>Retrieval is by salience, so the reflections the agent holds with most confidence come
 * first. The cap of five is a design choice to keep the section short.
 */
public final class DefaultReflectionRetrievalOrchestrator implements ReflectionRetrievalOrchestrator {

    private static final Logger LOG       = Logger.getLogger(DefaultReflectionRetrievalOrchestrator.class.getName());
    private static final int    MAX_ITEMS = 5;

    private final CaseMemoryStore                    memoryStore;
    private final Map<String, List<ReflectionEntry>> byAgent = new ConcurrentHashMap<>();
    private volatile List<ReflectionEntry>           latest  = List.of();

    public DefaultReflectionRetrievalOrchestrator(CaseMemoryStore memoryStore) {
        this.memoryStore = memoryStore;
    }

    @Override
    public void tick(String agentId, String tenantId) {
        List<ReflectionEntry> entries;
        try {
            entries = memoryStore.query(ReflectionQuery.salient(agentId, tenantId).withLimit(MAX_ITEMS)).stream()
                                 .map(m -> toEntry(agentId, tenantId, m))
                                 .toList();
        } catch (SecurityException e) {
            throw e;
        } catch (RuntimeException e) {
            // A store that cannot order by salience or is unavailable: keep what we had.
            LOG.log(Level.FINE, "Reflection retrieval failed for " + agentId, e);
            return;
        }
        byAgent.put(key(agentId, tenantId), entries);
        latest = entries;
    }

    @Override
    public List<ReflectionEntry> lastReflections() {
        return latest;
    }

    @Override
    public List<ReflectionEntry> lastReflections(String agentId, String tenantId) {
        return byAgent.getOrDefault(key(agentId, tenantId), List.of());
    }

    private static ReflectionEntry toEntry(String agentId, String tenantId, Memory memory) {
        String sources = memory.attributes().get(ReflectionAttributeKeys.SOURCE_MEMORY_IDS);
        List<String> sourceIds = sources == null || sources.isBlank()
                                 ? List.of()
                                 : Arrays.stream(sources.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new ReflectionEntry(agentId, tenantId, memory.text(), memory.createdAt(), sourceIds);
    }

    private static String key(String agentId, String tenantId) {
        return agentId + ":" + tenantId;
    }
}
