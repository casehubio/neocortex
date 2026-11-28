package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.CuriosityConfig;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.CuriositySignalGenerator;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class CuriosityRefreshPhaseTest {

    private static final String TENANT = "t1";

    @Test
    void implementsConsolidationPhase() {
        assertThat(ConsolidationPhase.class).isAssignableFrom(CuriosityRefreshPhase.class);
    }

    @Test
    void name_returnsCuriosityRefresh() {
        assertThat(new CuriosityRefreshPhase(null).name()).isEqualTo("curiosity-refresh");
    }

    private static CognitiveDefaults profile(String agent, String autonomy, String ruleFollowing) {
        return CognitiveDefaults.empty(agent).withDescriptor(new DescriptorView(agent,
                new DispositionAxes(null, ruleFollowing, null, autonomy, null), List.of(), List.of(), null, List.of()));
    }

    @Test
    void eachProfiledAgentGetsSignalsRankedByItsOwnDerivedCategoryWeights() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        // An orphan (STRUCTURAL) and a contradiction plus unvalidated edges (QUALITY) in the same graph.
        store.addNode(NodeInput.of("Loner", sg), TENANT);
        String bob = store.addNode(NodeInput.of("Bob", sg), TENANT);
        String acme = store.addNode(NodeInput.of("Acme", sg), TENANT);
        String globex = store.addNode(NodeInput.of("Globex", sg), TENANT);
        store.addEdge(EdgeInput.of(bob, acme, "works-at"), TENANT);
        store.addEdge(EdgeInput.of(bob, globex, "works-at"), TENANT);

        // Derived (CognitiveDerivationEngine): autonomous -> STRUCTURAL 1.2, flexible -> QUALITY 0.8;
        // directed -> STRUCTURAL 0.8, strict -> QUALITY 1.2.
        var defaults = EffectiveCognitiveDefaults.forTesting(
                profile("explorer", "autonomous", "flexible"),
                profile("checker", "directed", "strict"));
        var generator = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), null, defaults);
        var phase = new CuriosityRefreshPhase(generator);

        phase.beginTick();
        phase.run(TENANT, List.of());
        Map<String, List<AttentionSignal>> byAgent = phase.signals().stream()
                .filter(s -> s.principalId() != null)
                .collect(Collectors.groupingBy(AttentionSignal::principalId));

        assertThat(byAgent).containsOnlyKeys("explorer", "checker");
        String explorerTop = top(byAgent.get("explorer"));
        String checkerTop = top(byAgent.get("checker"));
        assertThat(explorerTop).contains("Loner");
        // A QUALITY question (contradiction or unvalidated edges) outranks the orphan for the checker.
        assertThat(checkerTop).startsWith("Is the information about").doesNotContain("Loner");
    }

    private static String top(List<AttentionSignal> signals) {
        return signals.stream().max(Comparator.comparingDouble(AttentionSignal::significance)).orElseThrow().reason();
    }
}
