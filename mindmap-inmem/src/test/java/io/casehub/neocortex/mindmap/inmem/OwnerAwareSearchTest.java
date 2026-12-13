package io.casehub.neocortex.mindmap.inmem;

import io.casehub.neocortex.mindmap.AgentScopedMindMapStore;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A query made for one agent counts its limit after the agent rule, so one agent's volume cannot push
 * another agent's own nodes out of its read.
 */
class OwnerAwareSearchTest {

    private static final String T = "t1";
    private InMemoryMindMapStore store;
    private String sg;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        sg = store.createSubgraph(new SubgraphInput("things", "topic", null), T);
        // ben's volume comes first in the store, then nobody's, then ava's two and a public one.
        for (int i = 0; i < 30; i++) {
            store.addNode(NodeInput.of("ben " + i, sg).withProperties(Map.of("agent-id", "ben")), T);
        }
        store.addNode(NodeInput.of("nobody's", sg), T);
        store.addNode(NodeInput.of("ava 1", sg).withProperties(Map.of("agent-id", "ava")), T);
        store.addNode(NodeInput.of("ava 2", sg).withProperties(Map.of("agent-id", "ava")), T);
        store.addNode(NodeInput.of("host's", sg).withProperties(Map.of("visibility", "public")), T);
    }

    @Test
    void theAgentScopedView_countsItsLimitAfterTheAgentRule() {
        List<MindMapNode> seen = AgentScopedMindMapStore.forAgent(store, "ava").search(MindMapQuery.of(T, 3));

        assertThat(seen).extracting(MindMapNode::name).containsExactlyInAnyOrder("ava 1", "ava 2", "host's");
    }

    @Test
    void theStoresOwnerAwareQuery_countsItsLimitAfterTheAgentRule() {
        assertThat(store.searchVisibleTo(MindMapQuery.of(T, 3), "ava")).extracting(MindMapNode::name)
                .containsExactlyInAnyOrder("ava 1", "ava 2", "host's");
        assertThat(store.searchVisibleTo(MindMapQuery.of(T, 2), "ava")).hasSize(2)
                .allMatch(n -> io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(n, "ava"));
        assertThat(store.search(MindMapQuery.of(T, 100))).as("a caller with no agent sees the store as before")
                .hasSize(34);
    }

    /** The default in the SPI, which every other backend inherits, gives the same answer. */
    @Test
    void theDefaultOwnerAwareQuery_givesTheSameAnswerOnABackendThatDoesNotOverrideIt() {
        var plain = plainBackend(store);

        assertThat(plain.searchVisibleTo(MindMapQuery.of(T, 3), "ava")).extracting(MindMapNode::name)
                .containsExactlyInAnyOrder("ava 1", "ava 2", "host's");
        assertThat(plain.searchVisibleTo(MindMapQuery.of(T, 1), "ava")).hasSize(1);
        assertThat(plain.ownerIds(MindMapQuery.of(T, 1))).containsExactly("ava", "ben");
        assertThat(store.ownerIds(MindMapQuery.of(T, 1))).containsExactly("ava", "ben");
    }

    /** A backend that has only the plain query: SPI defaults run, everything else goes to the store. */
    private static io.casehub.neocortex.mindmap.MindMapStore plainBackend(InMemoryMindMapStore store) {
        return (io.casehub.neocortex.mindmap.MindMapStore) java.lang.reflect.Proxy.newProxyInstance(
                OwnerAwareSearchTest.class.getClassLoader(),
                new Class<?>[]{io.casehub.neocortex.mindmap.MindMapStore.class},
                (proxy, method, args) -> method.isDefault()
                        ? java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args)
                        : method.invoke(store, args));
    }
}
