package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.CompetitionGroup;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** O4 (part): what reaches the prompt is bounded and free of mutually incompatible tendencies. */
class AttractorPromptSelectionTest {

    private static final String T = "t";
    private InMemoryMindMapStore store;
    private String behavioral;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        behavioral = store.createSubgraph(new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), T);
    }

    private static CapsEngine engineWith(List<CompetitionGroup> groups) {
        var topology = new CapsTopology(1, Map.of(), List.of(), Map.of(), List.of(), null, groups);
        return (CapsEngine) Proxy.newProxyInstance(CapsEngine.class.getClassLoader(), new Class<?>[]{CapsEngine.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("topology")) return topology;
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private void attractor(String output, String input, double strength, String agent) {
        store.addNode(NodeInput.of(output + "-" + input, behavioral)
                .withTraits(Set.of("CapsGenerated"))
                .withProperties(Map.of("caps-node-id", output, "dominant-input", input,
                                       "strength", String.valueOf(strength), "agent-id", agent)), T);
    }

    private Map<String, String> eligibility(String agent) {
        return store.search(MindMapQuery.of(T, 100).withType(SubgraphTypes.BEHAVIORAL)).stream()
                    .filter(n -> agent.equals(n.property("agent-id").orElse(null)))
                    .collect(Collectors.toMap(MindMapNode::name,
                                              n -> n.property(BehavioralSynthesisPhase.PROMPT_ELIGIBLE).orElse("")));
    }

    @Test
    void keepsTheStrongestKAndDropsIncompatibleAndDuplicateTendencies() {
        attractor("approach", "reward", 0.9, "a1");
        attractor("withdraw", "social_threat", 0.8, "a1");   // competes with approach
        attractor("approach", "novelty", 0.7, "a1");          // weaker duplicate of approach
        attractor("trust", "warmth", 0.6, "a1");
        attractor("persist", "challenge", 0.5, "a1");
        attractor("explore", "novelty", 0.4, "a1");           // beyond k=3
        attractor("withdraw", "social_threat", 0.95, "a2");   // another agent: own selection

        var phase = new BehavioralSynthesisPhase(store,
                engineWith(List.of(new CompetitionGroup("defensive_direction", List.of("approach", "withdraw", "flight"), 0.4))),
                null, 20);
        phase.selectForPrompt(T, "a1", 3);

        assertThat(eligibility("a1")).containsExactlyInAnyOrderEntriesOf(Map.of(
                "approach-reward", "true",
                "withdraw-social_threat", "false",
                "approach-novelty", "false",
                "trust-warmth", "true",
                "persist-challenge", "true",
                "explore-novelty", "false"));
        assertThat(eligibility("a2")).containsEntry("withdraw-social_threat", "");
    }

    @Test
    void defaultTopKBoundsThePromptWithoutCompetitionGroups() {
        for (int i = 0; i < 9; i++) {
            attractor("out" + i, "in", 0.1 * (i + 1), "a1");
        }
        new BehavioralSynthesisPhase(store, engineWith(List.of()), null, 20).selectForPrompt(T, "a1");

        long eligible = eligibility("a1").values().stream().filter("true"::equals).count();
        assertThat(eligible).isEqualTo(BehavioralSynthesisPhase.DEFAULT_PROMPT_TOP_K);
        assertThat(eligibility("a1")).containsEntry("out8-in", "true").containsEntry("out0-in", "false");
    }
}
