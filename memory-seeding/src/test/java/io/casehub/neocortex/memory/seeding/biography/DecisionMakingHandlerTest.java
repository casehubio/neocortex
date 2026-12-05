package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DecisionMakingHandlerTest {

    private static final String TENANT = "tenant-1";

    @Test
    void writesDecisionMakingProperties() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new DecisionMakingHandler(store);
        var entry = new DecisionMakingEntry("dk1", "Frida Kahlo",
            0.7, 0.9, 0.85, 0.3,
            Map.of("art", 0.1, "health", 0.6),
            Map.of("loss_aversion", "Endured multiple surgeries rather than accept limitations"));

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.properties()).containsEntry("risk-gains", "0.7");
        assertThat(node.properties()).containsEntry("risk-losses", "0.9");
        assertThat(node.properties()).containsEntry("loss-aversion", "0.85");
        assertThat(node.properties()).containsEntry("temporal-discount-rate", "0.3");
        assertThat(node.properties()).containsEntry("temporal-rate-art", "0.1");
        assertThat(node.properties()).containsEntry("temporal-rate-health", "0.6");
    }

    @Test
    void skipsWhenAlreadyPresent() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new DecisionMakingHandler(store);
        var entry = new DecisionMakingEntry("dk1", "Frida Kahlo",
            0.7, 0.9, 0.85, 0.3, Map.of(), Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
        handler.handle(profileWith(List.of(new DecisionMakingEntry("dk2", "Frida Kahlo",
            0.1, 0.1, 0.1, 0.1, Map.of(), Map.of()))), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node.properties()).containsEntry("risk-gains", "0.7");
    }

    @Test
    void skipsUnresolvedEntity() {
        var store = new InMemoryMindMapStore();
        var handler = new DecisionMakingHandler(store);
        var entry = new DecisionMakingEntry("dk1", "Unknown Person",
            0.7, 0.9, 0.85, 0.3, Map.of(), Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
    }

    private BiographyProfile profileWith(List<DecisionMakingEntry> entries) {
        return new BiographyProfile("a1", "t1",
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), entries, List.of());
    }
}
