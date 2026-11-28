package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.SituationActivation;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** CAPS learns once per new observation of a node, not once per node ever. */
class CapsLearningPerObservationTest {

    private static final String TENANT = "t1";
    private static final String AGENT = "agent1";

    private InMemoryMindMapStore store;
    private BehavioralSynthesisPhaseTest.EmotionAwareStubCapsEngine caps;
    private BehavioralSynthesisPhase phase;
    private String sg;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        caps = new BehavioralSynthesisPhaseTest.EmotionAwareStubCapsEngine();
        caps.initializeAgent(TENANT, AGENT,
                             new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
        SituationClassifier classifier = (d, m, c) -> new ClassificationResult(List.of(new SituationActivation("reward", 0.8)));
        phase = new BehavioralSynthesisPhase(store, caps, classifier, 20);
        sg = store.createSubgraph(new SubgraphInput("Cognitive", SubgraphTypes.COGNITIVE, null), TENANT);
    }

    private long generation() {
        return caps.loadState(TENANT, AGENT).generation();
    }

    @Test
    void kObservationsRunKTrialsAndLaterObservationsOnlyTheirOwn() {
        String id = store.addNode(NodeInput.of("Sam helped me", sg).withProperties(Map.of(
                "source-memory-id", "m1", "agent-id", AGENT, "event-type", "observation",
                "graduation-score", "0.6", NodeActivity.OBSERVATION_COUNT, "3",
                ExperienceConsolidationPhase.PENDING_OBSERVATIONS, "||0.2|0.5;||0.3|0.6;||0.4|0.7")), TENANT);

        long g0 = generation();
        phase.run(TENANT, List.of());
        assertThat(generation() - g0).as("one trial per observation").isEqualTo(3);
        assertThat(caps.lastRegularUpdate.intensity()).isEqualTo(0.7);
        assertThat(caps.lastRegularUpdate.valence()).isEqualTo(0.4);

        long g1 = generation();
        phase.run(TENANT, List.of());
        assertThat(generation() - g1).as("nothing new, nothing learned").isZero();

        // Two further observations of the same node.
        store.updateNode(id, NodeUpdate.empty().withPropertiesToSet(Map.of(
                NodeActivity.OBSERVATION_COUNT, "5",
                ExperienceConsolidationPhase.PENDING_OBSERVATIONS, "FEAR|0.9||0.5;||0.1|0.5")), TENANT);
        long g2 = generation();
        phase.run(TENANT, List.of());
        assertThat(generation() - g2).isEqualTo(2);
        assertThat(caps.lastEmotionUpdate.intensity()).isEqualTo(0.9);
        assertThat(store.getNode(id, TENANT).property(BehavioralSynthesisPhase.CAPS_PROCESSED_COUNT))
                .hasValue("5");
    }

    @Test
    void nodesProcessedBeforeCountsWereKeptHaveLearnedWhatTheyHeld() {
        store.addNode(NodeInput.of("Old node", sg).withProperties(Map.of(
                "source-memory-id", "m1", "agent-id", AGENT, "graduation-score", "0.6",
                "caps-processed", "true")), TENANT);
        long g0 = generation();
        phase.run(TENANT, List.of());
        assertThat(generation() - g0).isZero();
    }
}
