package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefenseMechanismsHandlerTest {

    private static final String TENANT = "tenant-1";

    @Test
    void writesDefenseMechanismProperties() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new DefenseMechanismsHandler(store);
        var entry = new DefenseMechanismsEntry("dm1", "Frida Kahlo",
            "sublimation", List.of("humour", "intellectualization"), "mature",
            Map.of("sublimation", "Channelled pain into art"));

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.properties()).containsEntry("defense-primary", "sublimation");
        assertThat(node.properties()).containsEntry("defense-maturity", "mature");
        assertThat(node.properties()).containsEntry("defense-secondary-0", "humour");
        assertThat(node.properties()).containsEntry("defense-secondary-1", "intellectualization");
        assertThat(node.properties()).containsEntry("defense-evidence-sublimation", "Channelled pain into art");
    }

    @Test
    void skipsWhenAlreadyPresent() {
        var store = new InMemoryMindMapStore();
        var sgId = store.createSubgraph(new SubgraphInput(SubgraphTypes.PERSON, SubgraphTypes.PERSON, null), TENANT);
        store.addNode(NodeInput.of("Frida Kahlo", sgId), TENANT);

        var handler = new DefenseMechanismsHandler(store);
        var entry = new DefenseMechanismsEntry("dm1", "Frida Kahlo",
            "sublimation", List.of(), "mature", Map.of());

        handler.handle(profileWith(List.of(entry)), "agent-1", TENANT);
        handler.handle(profileWith(List.of(new DefenseMechanismsEntry("dm2", "Frida Kahlo",
            "denial", List.of(), "pathological", Map.of()))), "agent-1", TENANT);

        var node = store.resolveNode("Frida Kahlo", sgId, TENANT);
        assertThat(node.properties()).containsEntry("defense-primary", "sublimation");
    }

    private BiographyProfile profileWith(List<DefenseMechanismsEntry> entries) {
        return new BiographyProfile("a1", "t1",
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), entries, List.of(), List.of());
    }
}
