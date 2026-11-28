package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.entity.token.SurfaceFormTrie;
import io.casehub.neocortex.entity.token.SurfaceFormTrieProvider;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.experience.SubThoughtAttributeKeys;
import io.casehub.neocortex.memory.experience.SubThoughtClassifier;
import io.casehub.neocortex.memory.experience.SubThoughtTypes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class SubThoughtExtractor {

    private static final Logger LOG = Logger.getLogger(SubThoughtExtractor.class.getName());

    private final CaseMemoryStore memoryStore;
    private final jakarta.enterprise.event.Event<SubThoughtsEnriched> enrichedEvent;
    private final SurfaceFormTrieProvider trieProvider;

    /**
     * {@code SurfaceFormTrie} is an immutable value, not a bean, so the extractor asks a
     * {@link SurfaceFormTrieProvider} for the tenant's current trie. entity-token-cdi's
     * {@code SurfaceFormTrieManager} is the full provider; {@link MindMapNameTrieProvider}
     * is the {@code @DefaultBean} fallback. With neither, sub-thoughts carry no entity and
     * sub-thought consolidation has nothing to accumulate.
     */
    @Inject
    public SubThoughtExtractor(CaseMemoryStore memoryStore,
                               jakarta.enterprise.event.Event<SubThoughtsEnriched> enrichedEvent,
                               jakarta.enterprise.inject.Instance<SurfaceFormTrieProvider> trieProvider) {
        this(memoryStore, enrichedEvent,
             trieProvider.isResolvable() ? trieProvider.get() : (SurfaceFormTrieProvider) null);
    }

    public SubThoughtExtractor(CaseMemoryStore memoryStore,
                               jakarta.enterprise.event.Event<SubThoughtsEnriched> enrichedEvent,
                               SurfaceFormTrieProvider trieProvider) {
        this.memoryStore   = memoryStore;
        this.enrichedEvent = enrichedEvent;
        this.trieProvider  = trieProvider;
    }

    SubThoughtExtractor(CaseMemoryStore memoryStore,
                        jakarta.enterprise.event.Event<SubThoughtsEnriched> enrichedEvent,
                        SurfaceFormTrie trie) {
        this(memoryStore, enrichedEvent, trie == null ? (SurfaceFormTrieProvider) null : t -> trie);
    }


    public void onExtractionRequested(@ObservesAsync SubThoughtExtractionRequested event) {
        try {
            LOG.fine(() -> "Sub-thought extraction requested for memory " + event.memoryId());
            var subThoughts = extractFromText(event.experienceText(), event.tenantId());
            if (!subThoughts.isEmpty()) {
                applySubThoughts(event.memoryId(), subThoughts, event.tenantId());
                var agentId = event.principalId() != null ? event.principalId().id() : "unknown";
                enrichedEvent.fire(new SubThoughtsEnriched(
                        event.memoryId(), agentId, event.tenantId(), subThoughts));
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Sub-thought extraction failed for memory " + event.memoryId(), e);
        }
    }

    List<ParsedSubThought> extractFromText(String text) {
        return extractFromText(text, null);
    }

    /**
     * Classifies the experience text into sub-thoughts and attaches the entity each one is
     * about. The entity is the first entity mentioned in the sub-thought's own sentence;
     * failing that, the single entity mentioned anywhere in the experience (a sentence such
     * as "She seemed distracted" is about the one person the experience names). When the
     * experience names several entities and the sentence names none, no entity is guessed.
     */
    List<ParsedSubThought> extractFromText(String text, String tenantId) {
        SurfaceFormTrie trie = trieFor(tenantId);
        String fallbackEntity = soleEntity(trie, text);
        return SubThoughtClassifier.classify(text).stream()
                                   .map(m -> {
                                       String entity = resolveEntity(trie, m.text());
                                       return new ParsedSubThought(m.type(), m.text(),
                                                                   entity != null ? entity : fallbackEntity, 0.8);
                                   })
                                   .toList();
    }

    private SurfaceFormTrie trieFor(String tenantId) {
        if (trieProvider == null) {return null;}
        try {
            return trieProvider.trieForTenant(tenantId);
        } catch (Exception e) {
            LOG.log(Level.FINE, "Trie lookup failed for tenant " + tenantId, e);
            return null;
        }
    }

    private static String resolveEntity(SurfaceFormTrie trie, String text) {
        if (trie == null || text == null) {return null;}
        var matches = trie.scan(text);
        return matches.isEmpty() ? null : matches.get(0).form().entityId();
    }

    private static String soleEntity(SurfaceFormTrie trie, String text) {
        if (trie == null || text == null) {return null;}
        var ids = trie.scan(text).stream().map(m -> m.form().entityId()).distinct().toList();
        return ids.size() == 1 ? ids.get(0) : null;
    }


    public void applySubThoughts(String memoryId, List<ParsedSubThought> subThoughts,
                                  String tenantId) {
        Map<String, String> attrs = new HashMap<>();
        attrs.put(SubThoughtAttributeKeys.COUNT, String.valueOf(subThoughts.size()));
        for (int i = 0; i < subThoughts.size(); i++) {
            var st = subThoughts.get(i);
            SubThoughtTypes.validate(st.type());
            attrs.put(SubThoughtAttributeKeys.type(i), st.type());
            attrs.put(SubThoughtAttributeKeys.text(i), st.text());
            if (st.entity() != null) {
                attrs.put(SubThoughtAttributeKeys.entity(i), st.entity());
            }
            attrs.put(SubThoughtAttributeKeys.confidence(i), String.valueOf(st.confidence()));
        }
        memoryStore.enrichAttributes(memoryId, attrs, tenantId);
    }

    public record ParsedSubThought(String type, String text, String entity, double confidence) {
        public ParsedSubThought(String type, String text, String entity) {
            this(type, text, entity, 0.8);
        }
    }
}
