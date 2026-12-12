package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognitive.index.EntityKnowledge;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EntityKnowledgePromptSectionTest {

    @Test
    void anEntityWithNothingKnownRendersNoEmptyHeading() {
        var store = new InMemoryMindMapStore();
        var sg = store.createSubgraph(new SubgraphInput("people", SubgraphTypes.PERSON, null), "t1");
        var node = store.getNode(store.addNode(NodeInput.of("sam", sg), "t1"), "t1");
        var empty = new EntityKnowledge(node, List.of(), Map.of(), null, Set.of(), "t1", null);

        assertThat(new EntityKnowledgePromptSection(List.of(empty)).render(new CognitionRenderContext("a1", "t1", null)))
                .isNull();
    }
}
