package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.SituationActivation;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The dominant classification input of an experience decides which partition it settles in and which
 * attractor it crystallises into. When two inputs tie, the choice must not depend on the iteration order
 * of the activation map: the phase holds the activations in {@code Map.copyOf}, whose iteration order is
 * randomised per JVM, so a tie broken by iteration order made the same scripted world consolidate
 * differently from one JVM to the next (cognition-longitudinal's PsycheSavePointTest digest).
 */
class BehavioralSynthesisTieBreakTest {

    @Test
    void aTieIsBrokenTheSameWayWhateverTheMapOrder() {
        var rewardFirst = new LinkedHashMap<String, Double>();
        rewardFirst.put("reward", 0.8);
        rewardFirst.put("threat", 0.8);
        var threatFirst = new LinkedHashMap<String, Double>();
        threatFirst.put("threat", 0.8);
        threatFirst.put("reward", 0.8);

        var a = new BehavioralSynthesisPhase.NodeClassification(null, rewardFirst, "c").dominantInput();
        var b = new BehavioralSynthesisPhase.NodeClassification(null, threatFirst, "c").dominantInput();

        assertThat(a).isEqualTo(b);
        // design choice: among equal activations the input whose name sorts first
        assertThat(a).isEqualTo("reward");
    }

    @Test
    void theHighestActivationStillWins() {
        var m = new LinkedHashMap<String, Double>();
        m.put("reward", 0.4);
        m.put("threat", 0.9);
        assertThat(new BehavioralSynthesisPhase.NodeClassification(null, m, "c").dominantInput()).isEqualTo("threat");
        assertThat(new BehavioralSynthesisPhase.NodeClassification(null, Map.of(), "c").dominantInput()).isEmpty();
    }

    @Test
    void aTiedExperienceCrystallisesUnderTheSameDominantInputWhateverTheClassifierOrder() {
        assertThat(dominantInputsAfterOnePass(List.of(new SituationActivation("threat", 0.8), new SituationActivation("reward", 0.8))))
                .isEqualTo(dominantInputsAfterOnePass(List.of(new SituationActivation("reward", 0.8), new SituationActivation("threat", 0.8))))
                .containsOnly("reward");
    }

    private static List<String> dominantInputsAfterOnePass(List<SituationActivation> activations) {
        var store = new InMemoryMindMapStore();
        var engine = new BehavioralSynthesisPhaseTest.StubCapsEngine();
        SituationClassifier classifier = (desc, meta, ctx) -> new ClassificationResult(activations);
        var phase = new BehavioralSynthesisPhase(store, engine, classifier, 20);
        var sg = store.createSubgraph(new SubgraphInput("Cognitive", SubgraphTypes.COGNITIVE, null), "t1");
        engine.initializeAgent("t1", "agent1",
                               new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
        store.addNode(NodeInput.of("Was praised and warned at once", sg)
                               .withProperties(Map.of("source-memory-id", "mem1", "agent-id", "agent1",
                                                      "event-type", "observation", "graduation-score", "0.7")), "t1");
        phase.run("t1", List.of());
        return store.search(MindMapQuery.of("t1", 100).withType(SubgraphTypes.BEHAVIORAL)).stream()
                    .map(n -> n.property("dominant-input").orElse("")).toList();
    }
}
