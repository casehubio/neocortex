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
    void curiosityRefresh_doesNotNameAnotherAgentsNode_norANodeWithNoOwner() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("Beliefs", SubgraphTypes.COGNITIVE, null), TENANT);
        store.addNode(NodeInput.of("ben suspects ava", sg).withProperties(Map.of("agent-id", "ben")), TENANT);
        store.addNode(NodeInput.of("ava fears the cellar", sg).withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addNode(NodeInput.of("somebody's stray thought", sg), TENANT);

        var defaults = EffectiveCognitiveDefaults.forTesting(
                profile("ava", "autonomous", "flexible"),
                profile("ben", "directed", "strict"));
        var generator = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), null, defaults);
        var phase = new CuriosityRefreshPhase(generator);

        phase.beginTick();
        phase.run(TENANT, List.of());
        var signals = phase.signals();

        assertThat(signals).allSatisfy(s -> assertThat(s.principalId()).isIn("ava", "ben"));
        var toAva = signals.stream().filter(s -> "ava".equals(s.principalId())).map(AttentionSignal::reason).toList();
        var toBen = signals.stream().filter(s -> "ben".equals(s.principalId())).map(AttentionSignal::reason).toList();
        assertThat(toAva).anySatisfy(r -> assertThat(r).contains("ava fears the cellar"));
        assertThat(toAva).noneSatisfy(r -> assertThat(r).contains("ben suspects ava"));
        assertThat(toAva).noneSatisfy(r -> assertThat(r).contains("stray thought"));
        assertThat(toBen).anySatisfy(r -> assertThat(r).contains("ben suspects ava"));
        assertThat(toBen).noneSatisfy(r -> assertThat(r).contains("ava fears the cellar"));
    }

    @Test
    void withoutProfiles_onlyPublicNodesAreAskedAbout_andTheSignalIsMarkedPublic() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("Beliefs", SubgraphTypes.COGNITIVE, null), TENANT);
        store.addNode(NodeInput.of("ben suspects ava", sg).withProperties(Map.of("agent-id", "ben")), TENANT);
        store.addNode(NodeInput.of("the locked study", sg).withProperties(Map.of("visibility", "public")), TENANT);
        var phase = new CuriosityRefreshPhase(
                new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), null, null));

        phase.beginTick();
        phase.run(TENANT, List.of());
        var signals = phase.signals();

        assertThat(signals).isNotEmpty().allSatisfy(s -> assertThat(s.isPublic()).isTrue());
        assertThat(signals).noneSatisfy(s -> assertThat(s.reason()).contains("ben suspects ava"));
        assertThat(signals).anySatisfy(s -> assertThat(s.reason()).contains("the locked study"));
    }

    @Test
    void eachProfiledAgentGetsSignalsRankedByItsOwnDerivedCategoryWeights() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        // An orphan (STRUCTURAL) and a contradiction plus unvalidated edges (QUALITY) in the same graph.
        // Host-shared world knowledge: marked public, so every agent may be asked about it.
        var shared = Map.of("visibility", "public");
        store.addNode(NodeInput.of("Loner", sg).withProperties(shared), TENANT);
        String bob = store.addNode(NodeInput.of("Bob", sg).withProperties(shared), TENANT);
        String acme = store.addNode(NodeInput.of("Acme", sg).withProperties(shared), TENANT);
        String globex = store.addNode(NodeInput.of("Globex", sg).withProperties(shared), TENANT);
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
