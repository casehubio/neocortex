package io.casehub.neocortex.mindmap.decay;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class UseDependentDecayStoreTest {

    private static final String TENANT = "t";
    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant DAY_60 = T0.plus(Duration.ofDays(60));

    private InMemoryMindMapStore raw;
    private UseDependentDecayStore store;
    private String sg;

    @BeforeEach
    void setUp() {
        raw = new InMemoryMindMapStore();
        store = new UseDependentDecayStore(raw,
                UseDependentConfidenceDecay.withDefaults(30.0, Clock.fixed(DAY_60, ZoneOffset.UTC)));
        sg = raw.createSubgraph(new SubgraphInput("concepts", SubgraphTypes.CONCEPT, null), TENANT);
    }

    private String inferredNode(String name) {
        return raw.addNode(NodeInput.of(name, sg).withConfidence(Confidence.inferred(0.8, T0)), TENANT);
    }

    @Test
    void neverReusedInferredNodeHalvesEveryThirtyDays() {
        String id = inferredNode("idle");
        assertThat(store.getNode(id, TENANT).confidence().value()).isCloseTo(0.2, within(1e-6));
    }

    @Test
    void reobservationAtDay29RefreshesTheDecayReference() {
        String idle = inferredNode("idle");
        String seen = inferredNode("seen");
        raw.updateNode(seen, NodeActivity.observed(raw.getNode(seen, TENANT), T0.plus(Duration.ofDays(29))), TENANT);

        double idleAt60 = store.getNode(idle, TENANT).confidence().value();
        double seenAt60 = store.getNode(seen, TENANT).confidence().value();

        assertThat(seenAt60).isGreaterThan(idleAt60);
        // 31 days since use, one observation of storage strength: h = 30 × (1 + ln 2) days.
        double expected = 0.8 * Math.pow(2.0, -31.0 / (30.0 * (1 + Math.log(2))));
        assertThat(seenAt60).isCloseTo(expected, within(1e-6));
    }

    @Test
    void frequentlyAccessedNodesDecaySlower() {
        String rare = inferredNode("rare");
        String frequent = inferredNode("frequent");
        Instant lastUse = T0.plus(Duration.ofDays(10));
        raw.updateNode(rare, NodeUpdate.empty().withPropertiesToSet(Map.of(
                NodeActivity.LAST_ACCESSED, lastUse.toString(), NodeActivity.STORAGE_STRENGTH, "1")), TENANT);
        raw.updateNode(frequent, NodeUpdate.empty().withPropertiesToSet(Map.of(
                NodeActivity.LAST_ACCESSED, lastUse.toString(), NodeActivity.STORAGE_STRENGTH, "20")), TENANT);

        assertThat(store.getNode(frequent, TENANT).confidence().value())
                .isGreaterThan(store.getNode(rare, TENANT).confidence().value());
    }

    @Test
    void statedFactsOutlastSpeculation() {
        String stated = raw.addNode(NodeInput.of("stated", sg).withConfidence(Confidence.stated(0.8, T0)), TENANT);
        String speculated = raw.addNode(NodeInput.of("guess", sg).withConfidence(Confidence.speculated(0.8, T0)), TENANT);

        double statedAt60 = store.getNode(stated, TENANT).confidence().value();
        double speculatedAt60 = store.getNode(speculated, TENANT).confidence().value();

        assertThat(statedAt60).isCloseTo(0.8 * Math.pow(2, -60.0 / 120.0), within(1e-6));
        assertThat(speculatedAt60).isCloseTo(0.8 * Math.pow(2, -60.0 / 15.0), within(1e-6));
    }

    @Test
    void decayAppliesToSearchAndMinConfidence() {
        inferredNode("idle");
        String seen = inferredNode("seen");
        raw.updateNode(seen, NodeActivity.observed(raw.getNode(seen, TENANT), DAY_60.minus(Duration.ofDays(1))), TENANT);

        var results = store.search(io.casehub.neocortex.mindmap.MindMapQuery.of(TENANT, 10).withMinConfidence(0.5));
        assertThat(results).extracting(n -> n.name()).containsExactly("seen");
    }

    @Test
    void edgeDecayUsesPerTypeHalfLifeFromVocabulary() {
        var shortLivedType = new io.casehub.neocortex.mindmap.EdgeTypeDefinition("ephemeral-link",
                                                                                 java.util.Set.of(), 7.0);
        raw.registerVocabulary(new io.casehub.neocortex.mindmap.MindMapVocabulary(
                java.util.List.of(shortLivedType)));

        String a = raw.addNode(NodeInput.of("A", sg).withConfidence(Confidence.inferred(0.8, T0)), TENANT);
        String b = raw.addNode(NodeInput.of("B", sg).withConfidence(Confidence.inferred(0.8, T0)), TENANT);

        String defaultEdge = raw.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(a, b, "relates-to")
                                                                               .withConfidence(Confidence.inferred(0.8, T0)), TENANT);
        String shortEdge = raw.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(a, b, "ephemeral-link")
                                                                             .withConfidence(Confidence.inferred(0.8, T0)), TENANT);

        double defaultDecayed = store.getEdge(defaultEdge, TENANT).confidence().value();
        double shortDecayed   = store.getEdge(shortEdge, TENANT).confidence().value();

        assertThat(shortDecayed).isLessThan(defaultDecayed);

        double expectedDefault = 0.8 * Math.pow(2, -60.0 / 30.0);
        double expectedShort   = 0.8 * Math.pow(2, -60.0 / 7.0);
        assertThat(defaultDecayed).isCloseTo(expectedDefault, within(1e-6));
        assertThat(shortDecayed).isCloseTo(expectedShort, within(1e-6));
    }
}
