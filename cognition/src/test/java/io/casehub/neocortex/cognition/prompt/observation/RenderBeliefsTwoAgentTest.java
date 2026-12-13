package io.casehub.neocortex.cognition.prompt.observation;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** "Your Beliefs" in a belief subgraph that two agents (and the host) write into. */
class RenderBeliefsTwoAgentTest {

    @Test
    void yourBeliefs_areTheAgentsOwnAndThePublicOnes_neverAnotherAgentsOrNobodys() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("beliefs", "belief", null), "t1");
        belief(store, sg, "the cellar is safe", Map.of("agent-id", "ava"));
        belief(store, sg, "ava hides the key", Map.of("agent-id", "ben"));
        belief(store, sg, "the manor is old", Map.of("visibility", "public"));
        belief(store, sg, "nobody owns this", Map.of());

        String asAva = new CognitionObservationBuilder("ava", "t1", store, null, null, List.of())
                .renderBeliefs("beliefs").toString();
        String asBen = new CognitionObservationBuilder("ben", "t1", store, null, null, List.of())
                .renderBeliefs("beliefs").toString();

        assertThat(asAva).contains("the cellar is safe", "the manor is old")
                .doesNotContain("ava hides the key").doesNotContain("nobody owns this");
        assertThat(asBen).contains("ava hides the key", "the manor is old")
                .doesNotContain("the cellar is safe").doesNotContain("nobody owns this");
    }

    private static void belief(InMemoryMindMapStore store, String sg, String name, Map<String, String> props) {
        store.addNode(NodeInput.of(name, sg).withTraits(Set.of("Belieflike")).withProperties(props), "t1");
    }
}
