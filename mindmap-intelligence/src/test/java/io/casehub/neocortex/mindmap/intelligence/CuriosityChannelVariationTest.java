package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognition.drive.CuriosityChannel;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O9: curiosity channels must vary with the shape of what is known. Gaps come from expected
 * but missing structure (fields schema discovery found on peers of the same type), not from
 * provenance or degree alone.
 */
class CuriosityChannelVariationTest {

    private static final String T = "t";
    private static final Instant NOW = Instant.now();
    private static final List<String> FIELDS = List.of("employer", "city", "role");

    private InMemoryMindMapStore store;
    private InformationGapDetector detector;
    private final CuriosityChannelComputer computer = new CuriosityChannelComputer();
    private String people;
    private String concepts;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        var types = new TypeRegistry(store);
        types.typeExists(SubgraphTypes.PERSON, T); // bootstrap the type system
        String typeSg = store.listSubgraphs(T).stream()
                .filter(sg -> SubgraphTypes.TYPE_SYSTEM.equals(sg.type())).findFirst().orElseThrow().id();
        String personType = store.nodesIn(typeSg, T).stream()
                .filter(n -> SubgraphTypes.PERSON.equals(n.name())).findFirst().orElseThrow().id();
        Map<String, String> schema = new HashMap<>();
        for (String f : FIELDS) {
            schema.put("schema." + f + ".type", "string");
            schema.put("schema." + f + ".source", "discovered");
        }
        store.updateNode(personType, NodeUpdate.empty().withPropertiesToSet(schema), T);
        detector = new InformationGapDetector(store, types);
        people = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), T);
        concepts = store.createSubgraph(new SubgraphInput("Concepts", SubgraphTypes.CONCEPT, null), T);
    }

    private String person(String name, List<String> knownFields) {
        Map<String, String> props = new HashMap<>();
        knownFields.forEach(f -> props.put(f, "known-" + f));
        return store.addNode(NodeInput.of(name, people).withConfidence(Confidence.stated(1.0, NOW))
                                      .withProperties(props), T);
    }

    private void connect(String node, int edges) {
        for (int i = 0; i < edges; i++) {
            String ctx = store.addNode(NodeInput.of(node + "-ctx-" + i, concepts)
                                               .withConfidence(Confidence.stated(1.0, NOW)), T);
            store.addEdge(EdgeInput.of(node, ctx, "relates-to"), T);
        }
    }

    @Test
    void oneDominantGapGivesSpecificFocusWithHighProximity() {
        String sarah = person("Sarah", List.of("role"));          // two of three missing, well connected
        connect(sarah, 6);
        String tom = person("Tom", List.of("role", "city"));      // one missing, barely connected
        connect(tom, 1);
        person("Ann", FIELDS);                                    // fully known
        connect(person("Bo", FIELDS), 3);

        var gaps = detector.detectGaps(T, null);
        CuriosityChannel channel = computer.compute(gaps, 0.0);

        assertThat(gaps.getFirst().nodeName()).isEqualTo("Sarah");
        assertThat(gaps).extracting(InformationGapScore::nodeName).doesNotContain("Ann", "Bo");
        assertThat(channel.focus()).isEqualTo(CuriosityChannel.FocusType.SPECIFIC);
        assertThat(channel.gapProximity()).isGreaterThan(0.6);
    }

    @Test
    void manySimilarGapsGiveDiversiveFocusWithLowerProximity() {
        for (int i = 0; i < 6; i++) {
            connect(person("P" + i, List.of("role", "city")), 1);
        }

        var gaps = detector.detectGaps(T, null);
        CuriosityChannel channel = computer.compute(gaps, 0.0);

        assertThat(gaps).hasSize(6);
        assertThat(channel.focus()).isEqualTo(CuriosityChannel.FocusType.DIVERSIVE);
        assertThat(channel.gapProximity()).isLessThan(0.4); // split between equal gaps
    }

    @Test
    void aFullyKnownGraphHasNoCuriosity() {
        for (int i = 0; i < 4; i++) {
            connect(person("Known" + i, FIELDS), 2);
        }
        var gaps = detector.detectGaps(T, null);
        assertThat(gaps).isEmpty();
        assertThat(computer.compute(gaps, 0.0)).isNull();
    }

    @Test
    void anUnknownButUnconnectedThingIsOnlyWeaklyInteresting() {
        String connected = person("Connected", List.of());
        connect(connected, 6);
        person("Isolated", List.of());
        store.addNode(NodeInput.of("rumour", concepts).withConfidence(Confidence.speculated(0.05, NOW)), T);

        var gaps = detector.detectGaps(T, null);
        double isolated = gaps.stream().filter(g -> g.nodeName().equals("Isolated"))
                              .mapToDouble(InformationGapScore::gapIntensity).findFirst().orElse(0.0);
        double connectedIntensity = gaps.stream().filter(g -> g.nodeName().equals("Connected"))
                                        .mapToDouble(InformationGapScore::gapIntensity).findFirst().orElseThrow();

        assertThat(gaps).extracting(InformationGapScore::nodeName).doesNotContain("rumour");
        assertThat(isolated).isLessThan(0.35);
        assertThat(connectedIntensity).isGreaterThan(2 * isolated);
    }

    @Test
    void openQuestionsAreGaps() {
        String n = store.addNode(NodeInput.of("The plan", concepts).withConfidence(Confidence.stated(1.0, NOW))
                .withProperties(Map.of(InformationGapDetector.OPEN_QUESTIONS_PROPERTY, "who pays?",
                                       "budget", "?")), T);
        connect(n, 2);
        var gaps = detector.detectGaps(T, null);
        assertThat(gaps).extracting(InformationGapScore::nodeName).contains("The plan");
        assertThat(gaps.getFirst().unanswered()).isEqualTo(2);
    }

    @Test
    void comprehensionAndHedonicToneFollowTheGaps() {
        String sarah = person("Sarah", List.of()); // only the name is known: not a tip-of-the-tongue state
        connect(sarah, 6);
        String goals = store.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), T);
        String goal = store.addNode(NodeInput.of("Hire Sarah", goals), T);
        store.addEdge(EdgeInput.of(goal, sarah, "requires"), T);

        var withoutGoal = computer.compute(detector.detectGaps(T, null), 0.25);
        var withGoal = computer.compute(detector.detectGaps(T, Set.of(goal)), 0.25);

        assertThat(withoutGoal.hedonic()).isEqualTo(CuriosityChannel.HedonicType.I_TYPE);
        assertThat(withGoal.hedonic()).isNotEqualTo(CuriosityChannel.HedonicType.I_TYPE);
        assertThat(withoutGoal.comprehension()).isCloseTo(0.4, org.assertj.core.data.Offset.offset(1e-9)); // 1 of 2.5 known
        assertThat(withGoal.gapProximity()).isGreaterThanOrEqualTo(withoutGoal.gapProximity());
    }

    @Test
    void oneStrongGapAmongManyWeakOnesIsStillSpecific() {
        // The old top-5 entropy rule called this DIVERSIVE: five gaps above the 0.1 floor always
        // had normalised entropy >= 0.6, however unequal.
        var gaps = new java.util.ArrayList<InformationGapScore>();
        gaps.add(new InformationGapScore("a", "a", "concept", 0.9, 0.9, 5, 0.5,
                                         InformationGapScore.GapType.PARTIAL_KNOWLEDGE, 0.0));
        for (int i = 0; i < 8; i++) {
            gaps.add(new InformationGapScore("w" + i, "w" + i, "concept", 0.12, 0.3, 1, 0.5,
                                             InformationGapScore.GapType.PARTIAL_KNOWLEDGE, 0.0));
        }
        assertThat(computer.compute(gaps, 0.0).focus()).isEqualTo(CuriosityChannel.FocusType.SPECIFIC);
    }
}
