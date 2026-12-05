package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AffinityProfileHandlerTest {

    private static final String TENANT = "tenant-1";

    @Test
    void writesAffinityProperties() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new AffinityProfileHandler(store);
        var entry = new AffinityProfileEntry("ap1", "Frida Kahlo",
            Map.of("art", 0.95, "politics", 0.8, "medicine", 0.3),
            0.7, 0.4, 0.9,
            Map.of("art", "Lifelong dedication to painting"));

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.properties()).containsEntry("affinity-art", "0.95");
        assertThat(node.properties()).containsEntry("affinity-politics", "0.8");
        assertThat(node.properties()).containsEntry("affinity-medicine", "0.3");
        assertThat(node.properties()).containsEntry("reward-sensitivity", "0.7");
        assertThat(node.properties()).containsEntry("reward-dependence", "0.4");
        assertThat(node.properties()).containsEntry("reward-persistence", "0.9");
    }

    @Test
    void skipsWhenAlreadyPresent() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new AffinityProfileHandler(store);
        var entry = new AffinityProfileEntry("ap1", "Frida Kahlo",
            Map.of("art", 0.95), 0.7, 0.4, 0.9, Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
        handler.handle(profileWith(List.of(new AffinityProfileEntry("ap2", "Frida Kahlo",
            Map.of("art", 0.1), 0.1, 0.1, 0.1, Map.of()))), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node.properties()).containsEntry("reward-sensitivity", "0.7");
    }

    @Test
    void skipsUnresolvedEntity() {
        var store = new InMemoryMindMapStore();
        var handler = new AffinityProfileHandler(store);
        var entry = new AffinityProfileEntry("ap1", "Unknown Person",
            Map.of("art", 0.95), 0.7, 0.4, 0.9, Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
    }

    private BiographyProfile profileWith(List<AffinityProfileEntry> entries) {
        return new BiographyProfile("a1", "t1",
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), entries);
    }
}
