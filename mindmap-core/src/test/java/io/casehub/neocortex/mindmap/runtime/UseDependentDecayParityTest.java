package io.casehub.neocortex.mindmap.runtime;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The plain (non-CDI) decay decorator uses the same use-dependent forgetting as the CDI one, and
 * {@link MindMapAnalyzer#staleNodes} measures staleness from the last use.
 */
class UseDependentDecayParityTest {

    private static final String T = "t1";

    @Test
    void reObservationRefreshesConfidenceInThePlainDecorator() {
        var delegate = new InMemoryMindMapStore();
        var decorator = new ConfidenceDecayDecorator(delegate, 30.0);
        String sg = delegate.createSubgraph(new SubgraphInput("G", SubgraphTypes.GENERAL, null), T);
        String id = delegate.addNode(NodeInput.of("Courier", sg)
                .withConfidence(Confidence.inferred(1.0, Instant.now().minus(Duration.ofDays(300)))), T);
        MindMapNode stored = delegate.getNode(id, T);
        delegate.updateNode(id, NodeActivity.observed(stored, Instant.now().minus(Duration.ofHours(1))), T);

        // Re-observed an hour ago: almost no forgetting, although the node is 300 days old.
        assertThat(decorator.getNode(id, T).confidence().value()).isGreaterThan(0.99);
    }

    @Test
    void plainAndCdiDecayGiveTheSameValues() {
        var delegate = new InMemoryMindMapStore();
        String sg = delegate.createSubgraph(new SubgraphInput("G", SubgraphTypes.GENERAL, null), T);
        Instant old = Instant.now().minus(Duration.ofDays(45));
        String stated = delegate.addNode(NodeInput.of("A", sg).withConfidence(Confidence.stated(0.9, old)), T);
        String inferred = delegate.addNode(NodeInput.of("B", sg).withConfidence(Confidence.inferred(0.9, old)), T);
        String speculated = delegate.addNode(NodeInput.of("C", sg).withConfidence(Confidence.speculated(0.9, old)), T);

        var plain = new ConfidenceDecayDecorator(delegate, 30.0);
        var cdiEquivalent = new io.casehub.neocortex.mindmap.decay.UseDependentDecayStore(delegate,
                io.casehub.neocortex.mindmap.decay.UseDependentConfidenceDecay.withDefaults(30.0, java.time.Clock.systemUTC()));
        for (String id : new String[]{stated, inferred, speculated}) {
            assertThat(plain.getNode(id, T).confidence().value())
                    .isCloseTo(cdiEquivalent.getNode(id, T).confidence().value(), within(1e-6));
        }
        // Stated content lasts longer than speculation (origin factors).
        assertThat(plain.getNode(stated, T).confidence().value())
                .isGreaterThan(plain.getNode(speculated, T).confidence().value());
    }

    @Test
    void staleNodesMeasuresAgeFromTheLastUse() {
        var store = new InMemoryMindMapStore();
        String sg = store.createSubgraph(new SubgraphInput("G", SubgraphTypes.GENERAL, null), T);
        Instant now = Instant.now();
        String used = store.addNode(NodeInput.of("Used", sg)
                .withConfidence(Confidence.inferred(1.0, now.minus(Duration.ofDays(200)))), T);
        store.updateNode(used, NodeActivity.observed(store.getNode(used, T), now.minus(Duration.ofDays(2))), T);
        store.addNode(NodeInput.of("Forgotten", sg)
                .withConfidence(Confidence.inferred(1.0, now.minus(Duration.ofDays(200)))), T);

        var stale = MindMapAnalyzer.staleNodes(store, sg, T, Duration.ofDays(90), now);
        assertThat(stale).extracting(MindMapAnalyzer.StaleNode::name).containsExactly("Forgotten");
    }
}
