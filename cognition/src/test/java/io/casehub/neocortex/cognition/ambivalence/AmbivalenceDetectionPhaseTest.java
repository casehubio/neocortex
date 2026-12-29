package io.casehub.neocortex.cognition.ambivalence;

import io.casehub.neocortex.cognition.dissonance.TensionSnapshot;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AmbivalenceDetectionPhaseTest {

    private InMemoryMindMapStore store;
    private AmbivalenceDetectionPhase phase;
    private static final String TENANT = "test-tenant";
    private static final String AGENT = "agent-1";
    private String cognitiveSubgraphId;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        var config = AmbivalenceDetectionConfig.defaults();
        phase = new AmbivalenceDetectionPhase(store,
                new AmbivalenceDetectionConfig(true, 0.3, 0.1, 0.15, 0.3, 3));
        cognitiveSubgraphId = store.createSubgraph(
            new SubgraphInput("Cognitive", SubgraphTypes.COGNITIVE, null), TENANT);
    }

    @Test
    void producesSnapshotFromExistingStancePair() {
        String subjectId = seedSubjectNode("publishing");
        seedStance("approach", "Scientific ambition", subjectId, 0.7, 0.8, 0.5);
        seedStance("avoidance", "Fear of backlash", subjectId, -0.3, 0.6, -0.2);

        phase.run(TENANT, List.of());

        var snapshots = phase.cachedAmbivalenceSnapshots(AGENT, TENANT);
        assertEquals(1, snapshots.size());
        var s = snapshots.getFirst();
        assertEquals("approach-avoidance", s.tensionType());
        assertEquals("Scientific ambition", s.elementAText());
        assertEquals("Fear of backlash", s.elementBText());
        assertTrue(s.strength() > 0.3, "Ambivalence strength should exceed minimum threshold");
    }

    @Test
    void noSnapshotWhenOnlyOneDirection() {
        String subjectId = seedSubjectNode("career");
        seedStance("approach", "Career drive", subjectId, 0.8, 0.5, 0.6);

        phase.run(TENANT, List.of());

        var snapshots = phase.cachedAmbivalenceSnapshots(AGENT, TENANT);
        assertTrue(snapshots.isEmpty());
    }

    @Test
    void skipsWhenDisabled() {
        var disabled = new AmbivalenceDetectionPhase(store, AmbivalenceDetectionConfig.defaults());
        String subjectId = seedSubjectNode("publishing");
        seedStance("approach", "Ambition", subjectId, 0.7, 0.8, 0.5);
        seedStance("avoidance", "Dread", subjectId, -0.3, 0.6, -0.2);

        disabled.run(TENANT, List.of());
        assertTrue(disabled.cachedAmbivalenceSnapshots(AGENT, TENANT).isEmpty());
    }

    @Test
    void groupsBySubjectId() {
        String subject1 = seedSubjectNode("publishing");
        String subject2 = seedSubjectNode("emma");
        seedStance("approach", "Scientific ambition", subject1, 0.7, 0.8, 0.5);
        seedStance("avoidance", "Fear of backlash", subject1, -0.3, 0.6, -0.2);
        seedStance("approach", "Deep love", subject2, 0.8, 0.4, 0.3);
        seedStance("avoidance", "Religious pain", subject2, -0.5, 0.5, -0.4);

        phase.run(TENANT, List.of());

        var snapshots = phase.cachedAmbivalenceSnapshots(AGENT, TENANT);
        assertEquals(2, snapshots.size());
    }

    @Test
    void nameIsAmbivalenceDetection() {
        assertEquals("ambivalence-detection", phase.name());
    }

    private String seedSubjectNode(String name) {
        return store.addNode(
            NodeInput.of(name, cognitiveSubgraphId)
                .withProvenance("test"),
            TENANT);
    }

    private void seedStance(String direction, String description,
                             String subjectId, double p, double a, double d) {
        var props = Map.of(
            "subject-id", subjectId,
            "subject-name", "test-subject",
            "description", description,
            "agent-id", AGENT,
            "ambivalence-source", "authored");
        String stanceId = store.addNode(
            NodeInput.of(description, cognitiveSubgraphId)
                .withTraits(Set.of("evaluative-stance", direction))
                .withPad(p, a, d)
                .withProvenance("test")
                .withProperties(props),
            TENANT);
        store.addEdge(EdgeInput.of(stanceId, subjectId, "evaluates")
            .withProvenance("test"), TENANT);
    }
}
