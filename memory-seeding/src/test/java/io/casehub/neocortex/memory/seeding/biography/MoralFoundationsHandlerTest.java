package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MoralFoundationsHandlerTest {

    private static final String TENANT = "tenant-1";

    @Test
    void writesMoralFoundationScores() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new MoralFoundationsHandler(store);
        var entry = new MoralFoundationsEntry("mf1", "Frida Kahlo",
            0.9, 0.7, 0.3, 0.2, 0.6, 0.8,
            Map.of("care", "Acts of compassion throughout life"));

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.properties()).containsEntry("moral-care", "0.9");
        assertThat(node.properties()).containsEntry("moral-fairness", "0.7");
        assertThat(node.properties()).containsEntry("moral-loyalty", "0.3");
        assertThat(node.properties()).containsEntry("moral-authority", "0.2");
        assertThat(node.properties()).containsEntry("moral-sanctity", "0.6");
        assertThat(node.properties()).containsEntry("moral-liberty", "0.8");
        assertThat(node.properties()).containsEntry("moral-evidence-care", "Acts of compassion throughout life");
    }

    @Test
    void skipsWhenAlreadyPresent() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new MoralFoundationsHandler(store);
        var entry = new MoralFoundationsEntry("mf1", "Frida Kahlo",
            0.9, 0.7, 0.3, 0.2, 0.6, 0.8, Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
        handler.handle(profileWith(List.of(new MoralFoundationsEntry("mf2", "Frida Kahlo",
            0.1, 0.1, 0.1, 0.1, 0.1, 0.1, Map.of()))), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node.properties()).containsEntry("moral-care", "0.9");
    }

    @Test
    void skipsUnresolvedEntity() {
        var store = new InMemoryMindMapStore();
        var handler = new MoralFoundationsHandler(store);
        var entry = new MoralFoundationsEntry("mf1", "Unknown Person",
            0.9, 0.7, 0.3, 0.2, 0.6, 0.8, Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
    }

    private BiographyProfile profileWith(List<MoralFoundationsEntry> entries) {
        return new BiographyProfile("a1", "t1",
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            entries, List.of(), List.of(), List.of());
    }
}
