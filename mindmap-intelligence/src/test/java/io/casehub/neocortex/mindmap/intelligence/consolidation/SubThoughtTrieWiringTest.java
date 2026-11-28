package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.experience.SubThoughtAttributeKeys;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.ConsolidationTraits;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.MindMapNameTrieProvider;
import io.casehub.neocortex.mindmap.intelligence.SubThoughtExtractionRequested;
import io.casehub.neocortex.mindmap.intelligence.SubThoughtExtractor;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * U4: sub-thought consolidation only works when the extractor can resolve entities. The
 * trie must come from a provider bean; a bare {@code SurfaceFormTrie} injection point is
 * never satisfied.
 */
class SubThoughtTrieWiringTest {

    private static final String TENANT = "t1";
    private static final Subject AGENT = Subject.of("agent", "a1");

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "a1"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void withATrieProviderSubThoughtsGetAnEntityAndGraduate() {
        var memoryStore = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        String people = mindMap.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String sarahId = mindMap.addNode(NodeInput.of("Sarah", people), TENANT);

        var provider = new MindMapNameTrieProvider(mindMap, Duration.ofSeconds(60), Clock.systemUTC());
        var extractor = new SubThoughtExtractor(memoryStore, new NoOpEvent<>(), provider);

        List<String> texts = List.of(
                "Lunch with Sarah. She seemed distracted.",
                "Coffee with Sarah. She seemed tired today.",
                "Met Sarah at the office. She looked upset.");
        for (String text : texts) {
            String id = memoryStore.store(MemoryInput.of(AGENT, ExperienceEvents.DOMAIN, TENANT, text));
            extractor.onExtractionRequested(new SubThoughtExtractionRequested(
                    id, TENANT, text, PrincipalId.agent("a1")));
        }

        var stored = memoryStore.query(MemoryQuery.forSubject(AGENT, ExperienceEvents.DOMAIN, TENANT));
        assertThat(stored).hasSize(3);
        assertThat(stored).allSatisfy(m ->
                assertThat(m.attributes()).containsEntry(SubThoughtAttributeKeys.entity(0), sarahId));

        new SubThoughtConsolidationPhase(memoryStore, mindMap, 3).run(TENANT, List.of());

        var graduated = mindMap.search(MindMapQuery.of(TENANT, 100)
                .withTraits(Set.of(ConsolidationTraits.GRADUATED_SUB_THOUGHT)));
        assertThat(graduated).hasSize(1);
        assertThat(graduated.getFirst().name()).isEqualTo("Sarah — affect-observation");
        assertThat(graduated.getFirst().refs()).hasSize(3);
    }

    @Test
    void withoutAProviderNothingGraduates() {
        var memoryStore = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var extractor = new SubThoughtExtractor(memoryStore, new NoOpEvent<>(),
                (io.casehub.neocortex.entity.token.SurfaceFormTrieProvider) null);
        for (int i = 0; i < 3; i++) {
            String text = "Lunch with Sarah. She seemed distracted " + i + ".";
            String id = memoryStore.store(MemoryInput.of(AGENT, ExperienceEvents.DOMAIN, TENANT, text));
            extractor.onExtractionRequested(new SubThoughtExtractionRequested(id, TENANT, text, PrincipalId.agent("a1")));
        }
        new SubThoughtConsolidationPhase(memoryStore, mindMap, 3).run(TENANT, List.of());
        assertThat(mindMap.search(MindMapQuery.of(TENANT, 100)
                .withTraits(Set.of(ConsolidationTraits.GRADUATED_SUB_THOUGHT)))).isEmpty();
    }

    private static class NoOpEvent<T> implements jakarta.enterprise.event.Event<T> {
        @Override public void fire(T event) {}
        @Override public <U extends T> java.util.concurrent.CompletionStage<U> fireAsync(U event) {return java.util.concurrent.CompletableFuture.completedFuture(event);}
        @Override public <U extends T> java.util.concurrent.CompletionStage<U> fireAsync(U event, jakarta.enterprise.event.NotificationOptions options) {return java.util.concurrent.CompletableFuture.completedFuture(event);}
        @Override public jakarta.enterprise.event.Event<T> select(java.lang.annotation.Annotation... qualifiers) {return this;}
        @Override public <U extends T> jakarta.enterprise.event.Event<U> select(Class<U> subtype, java.lang.annotation.Annotation... qualifiers) {throw new UnsupportedOperationException();}
        @Override public <U extends T> jakarta.enterprise.event.Event<U> select(jakarta.enterprise.util.TypeLiteral<U> subtype, java.lang.annotation.Annotation... qualifiers) {throw new UnsupportedOperationException();}
    }
}
