package io.casehub.neocortex.cognition.temporal;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.index.TemporalEntry;
import io.casehub.neocortex.cognitive.index.TemporalQuery;
import io.casehub.neocortex.cognitive.index.TemporalSource;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.reflection.ReflectionAttributeKeys;
import io.casehub.neocortex.mindmap.MindMapNode;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultTemporalOrchestratorsTest {

    private static final Instant NOW   = Instant.parse("2026-11-28T12:00:00Z");
    private static final Clock   CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static TemporalEntry upcoming(String name, Duration in) {
        var node = mock(MindMapNode.class);
        when(node.id()).thenReturn(name);
        when(node.name()).thenReturn(name);
        when(node.validFrom()).thenReturn(NOW.plus(in));
        return new TemporalEntry(NOW.plus(in), new TemporalSource.FromMindMap(node), "tenant", null);
    }

    @Test
    void sooneritemsRankAboveLaterOnes() {
        var orchestrator = new DefaultTemporalFocusOrchestrator(
                query -> query.upcoming()
                         ? List.of(upcoming("in a month", Duration.ofDays(30)), upcoming("tomorrow", Duration.ofDays(1)))
                         : List.of(),
                null, CLOCK);

        orchestrator.tick("alice", "tenant", Set.of());

        var focus = orchestrator.lastFocus("alice", "tenant");
        assertThat(focus).hasSize(2);
        assertThat(focus.get(0).salience()).isGreaterThan(focus.get(1).salience());
    }

    @Test
    void focusIsKeptPerAgentAndQueriedAsThatAgent() {
        var queries = new ArrayList<TemporalQuery>();
        var orchestrator = new DefaultTemporalFocusOrchestrator(query -> {
            queries.add(query);
            boolean alice = query.callerPrincipal() != null && query.callerPrincipal().toString().contains("alice");
            return query.upcoming() && alice ? List.of(upcoming("alice's deadline", Duration.ofDays(2))) : List.of();
        }, null, CLOCK);

        orchestrator.tick("alice", "tenant", Set.of());
        orchestrator.tick("bob", "tenant", Set.of());

        assertThat(orchestrator.lastFocus("alice", "tenant")).hasSize(1);
        assertThat(orchestrator.lastFocus("bob", "tenant")).isEmpty();
        assertThat(queries).allMatch(q -> q.callerPrincipal() != null);
    }

    @Test
    void focusIsCappedAtSevenItems() {
        var many = new ArrayList<TemporalEntry>();
        for (int i = 1; i <= 20; i++) {many.add(upcoming("item" + i, Duration.ofDays(i)));}
        var orchestrator = new DefaultTemporalFocusOrchestrator(q -> q.upcoming() ? many : List.of(), null, CLOCK);

        orchestrator.tick("alice", "tenant", Set.of());

        assertThat(orchestrator.lastFocus("alice", "tenant")).hasSize(7);
    }

    @Test
    void reflectionsAreRetrievedPerAgentWithTheirSources() {
        var store = mock(CaseMemoryStore.class);
        var reflection = new Memory("m1", "alice", new MemoryDomain("reflection"), "tenant", null,
                                    "I back down when challenged in public",
                                    Map.of(ReflectionAttributeKeys.SOURCE_MEMORY_IDS, "e1, e2"),
                                    NOW, (Confidence) null, null, null, null);
        when(store.query(any(MemoryQuery.class))).thenAnswer(inv -> {
            MemoryQuery q = inv.getArgument(0);
            return q.toString().contains("alice") ? List.of(reflection) : List.of();
        });
        var orchestrator = new DefaultReflectionRetrievalOrchestrator(store);

        orchestrator.tick("alice", "tenant");
        orchestrator.tick("bob", "tenant");

        assertThat(orchestrator.lastReflections("alice", "tenant")).singleElement().satisfies(r -> {
            assertThat(r.insight()).contains("back down");
            assertThat(r.sourceCaseIds()).containsExactly("e1", "e2");
        });
        assertThat(orchestrator.lastReflections("bob", "tenant")).isEmpty();
    }

    @Test
    void aFailingStoreKeepsThePreviousReflections() {
        var store = mock(CaseMemoryStore.class);
        var reflection = new Memory("m1", "alice", new MemoryDomain("reflection"), "tenant", null,
                                    "insight", Map.of(), NOW, (Confidence) null, null, null, null);
        when(store.query(any(MemoryQuery.class))).thenReturn(List.of(reflection))
                                                 .thenThrow(new IllegalStateException("down"));
        var orchestrator = new DefaultReflectionRetrievalOrchestrator(store);

        orchestrator.tick("alice", "tenant");
        orchestrator.tick("alice", "tenant");

        assertThat(orchestrator.lastReflections("alice", "tenant")).hasSize(1);
    }
}
