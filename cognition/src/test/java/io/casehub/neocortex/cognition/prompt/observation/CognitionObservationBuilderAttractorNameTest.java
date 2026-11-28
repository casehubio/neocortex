package io.casehub.neocortex.cognition.prompt.observation;

import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CognitionObservationBuilderAttractorNameTest {

    @Test
    void attractorIsNamedByItsNodeNotByAStrayLabelProperty() {
        var store = new InMemoryMindMapStore();
        var sg = store.createSubgraph(new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "tenant");
        var id = store.addNode(NodeInput.of("withdraw", sg).withTraits(Set.of("CapsGenerated"))
                                       .withProperties(Map.of("strength", "0.8", "agent-id", "agent",
                                                              "personality-label", "stale label nobody writes")),
                               "tenant");
        var builder = new CognitionObservationBuilder("agent", "tenant", store, null,
                (text, metadata, context) -> new ClassificationResult(List.of()), List.of());

        var felt = builder.renderAttractorAsFelt(store.getNode(id, "tenant"));

        assertThat(felt).contains("withdraw").doesNotContain("stale label");
    }
}
