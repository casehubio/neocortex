package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.entity.token.SurfaceForm;
import io.casehub.neocortex.entity.token.SurfaceFormTrie;
import io.casehub.neocortex.entity.token.SurfaceFormTrieProvider;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fallback {@link SurfaceFormTrieProvider} used when entity-token-cdi is not deployed.
 *
 * <p>Builds a trie from the names (and the comma-separated {@code aliases} property) of the
 * nodes in entity subgraphs. Unlike entity-token-cdi's {@code SurfaceFormTrieManager} it has
 * no name parts, pronouns or persona handling, and it is rebuilt on a time-to-live rather
 * than on graph-change events. The 60 s TTL is a design heuristic: long enough that a
 * consolidation pass does not rebuild per memory, short enough that a newly extracted entity
 * is recognised within a minute.
 */
@DefaultBean
@ApplicationScoped
public class MindMapNameTrieProvider implements SurfaceFormTrieProvider {

    static final Duration DEFAULT_TTL = Duration.ofSeconds(60);

    /** Same entity subgraph set as entity-token-cdi's EntityIdentityCache. */
    static final Set<String> ENTITY_SUBGRAPH_TYPES = Set.of(
            SubgraphTypes.PERSON, SubgraphTypes.PROJECT,
            SubgraphTypes.RESEARCH_AREA, SubgraphTypes.ORGANISATION,
            SubgraphTypes.CONCEPT, SubgraphTypes.ACTIVITY,
            SubgraphTypes.PLACE, SubgraphTypes.GENERAL);

    private record Cached(SurfaceFormTrie trie, Instant builtAt) {}

    private final MindMapStore store;
    private final Duration ttl;
    private volatile Clock clock;
    private final ConcurrentHashMap<String, Cached> tries = new ConcurrentHashMap<>();

    @Inject
    MindMapNameTrieProvider(Instance<MindMapStore> store) {
        this(store.isResolvable() ? store.get() : null, DEFAULT_TTL, Clock.systemUTC());
    }

    public MindMapNameTrieProvider(MindMapStore store, Duration ttl, Clock clock) {
        this.store = store;
        this.ttl = ttl;
        this.clock = clock;
    }

    /** Replaces the clock that times the rebuild TTL (the CDI constructor starts on the system clock). */
    public void setClock(Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    @Override
    public SurfaceFormTrie trieForTenant(String tenantId) {
        if (store == null || tenantId == null) {return SurfaceFormTrie.build(List.of());}
        Instant now = clock.instant();
        Cached cached = tries.get(tenantId);
        if (cached == null || Duration.between(cached.builtAt(), now).compareTo(ttl) >= 0) {
            cached = new Cached(build(tenantId), now);
            tries.put(tenantId, cached);
        }
        return cached.trie();
    }

    /** Drops the cached trie so the next call rebuilds it. */
    public void invalidate(String tenantId) {
        tries.remove(tenantId);
    }

    private SurfaceFormTrie build(String tenantId) {
        List<SurfaceForm> forms = new ArrayList<>();
        for (var subgraph : store.listSubgraphs(tenantId)) {
            if (!ENTITY_SUBGRAPH_TYPES.contains(subgraph.type())) {continue;}
            for (MindMapNode node : store.nodesIn(subgraph.id(), tenantId)) {
                Set<String> texts = new LinkedHashSet<>();
                if (node.name() != null && !node.name().isBlank()) {texts.add(node.name().trim());}
                node.property("aliases").ifPresent(a -> {
                    for (String alias : a.split(",")) {
                        if (!alias.isBlank()) {texts.add(alias.trim());}
                    }
                });
                boolean first = true;
                for (String text : texts) {
                    forms.add(new SurfaceForm(text, first ? "full" : "other", node.id()));
                    first = false;
                }
            }
        }
        return SurfaceFormTrie.build(forms);
    }
}
