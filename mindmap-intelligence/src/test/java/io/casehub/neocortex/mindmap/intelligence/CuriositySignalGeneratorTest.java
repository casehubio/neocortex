package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.mood.AffectEvents;
import io.casehub.neocortex.cognitive.index.TemporalFocusConfig;
import io.casehub.neocortex.mindmap.CuriosityConfig;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CuriositySignalGeneratorTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore store;
    private CuriositySignalGenerator generator;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        generator = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults());
    }

    @Test
    void emptyGraphProducesNoSignals() {
        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());
        assertThat(signals).isEmpty();
    }

    @Test
    void orphanNodeProducesStructuralSignal() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Alice", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).anyMatch(s ->
            s.category() == SignalCategory.STRUCTURAL
            && s.question().contains("Alice"));
    }

    @Test
    void contradictionProducesQualitySignal() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String aliceId = store.addNode(new NodeInput("Alice", sgId, null, "test",
                                                     null, null, null, null, null, null, null, Map.of()), TENANT);
        String acmeId = store.addNode(new NodeInput("Acme", sgId, null, "test",
                                                    null, null, null, null, null, null, null, Map.of()), TENANT);
        String initechId = store.addNode(new NodeInput("Initech", sgId, null, "test",
                                                       null, null, null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(aliceId, acmeId, "works-at", null, "test",
                                    null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(aliceId, initechId, "works-at", null, "test",
                                    null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).anyMatch(s ->
                                             s.category() == SignalCategory.QUALITY
                                             && s.description().contains("Contradiction"));
    }

    @Test
    void proximitySignalForFutureEvent() {
        String sgId = store.createSubgraph(new SubgraphInput("Events", SubgraphTypes.GENERAL, null), TENANT);
        Instant threeDaysFromNow = Instant.now().plus(3, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Visit parents", sgId, null, "test",
            null, null, threeDaysFromNow, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).anyMatch(s ->
            s.category() == SignalCategory.PROXIMITY
            && s.question().contains("Visit parents")
            && s.score() > 0.5);
    }

    @Test
    void pastEventProducesTemporalCheckSignal() {
        String sgId = store.createSubgraph(new SubgraphInput("Events", SubgraphTypes.GENERAL, null), TENANT);
        Instant yesterday = Instant.now().minus(1, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Meeting", sgId, null, "test",
            null, null, null, yesterday, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).anyMatch(s ->
            s.category() == SignalCategory.TEMPORAL
            && s.question().contains("Meeting")
            && s.question().toLowerCase().contains("outcome"));
    }

    @Test
    void affectDampeningReducesScoreForNegativePleasure() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Sad Topic", sgId, null, "test",
            null, null, null, null, -0.8, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        CuriositySignal sadSignal = signals.stream()
            .filter(s -> s.description().contains("Sad Topic"))
            .findFirst().orElse(null);
        if (sadSignal != null) {
            assertThat(sadSignal.score()).isLessThanOrEqualTo(0.3);
        }
    }

    @Test
    void proximitySignalParticipatesInAffectDampening() {
        String  sgId           = store.createSubgraph(new SubgraphInput("Events", SubgraphTypes.GENERAL, null), TENANT);
        Instant twoDaysFromNow = Instant.now().plus(2, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Funeral", sgId, null, "test",
                                    null, null, twoDaysFromNow, null, -0.9, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        CuriositySignal proximitySignal = signals.stream()
                                                 .filter(s -> s.category() == SignalCategory.PROXIMITY
                                                              && s.description().contains("Funeral"))
                                                 .findFirst().orElse(null);
        assertThat(proximitySignal).isNotNull();
        // PROXIMITY now participates in affect dampening — score is dampened for negative pleasure
        assertThat(proximitySignal.score()).isLessThan(0.5);}

    @Test
    void topicalDistanceDampeningReducesDistantSignals() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String aId = store.addNode(new NodeInput("A", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        String bId = store.addNode(new NodeInput("B", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        String cId = store.addNode(new NodeInput("C", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        String dId = store.addNode(new NodeInput("D", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(aId, bId, "knows", null, "test",
            null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(bId, cId, "knows", null, "test",
            null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(cId, dId, "knows", null, "test",
            null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signalsWithContext = generator.computeSignals(TENANT, Set.of(aId));
        List<CuriositySignal> signalsWithoutContext = generator.computeSignals(TENANT, Set.of());

        CuriositySignal dWithContext = signalsWithContext.stream()
            .filter(s -> s.targetNodeId() != null && s.targetNodeId().equals(dId))
            .findFirst().orElse(null);
        CuriositySignal dWithout = signalsWithoutContext.stream()
            .filter(s -> s.targetNodeId() != null && s.targetNodeId().equals(dId))
            .findFirst().orElse(null);

        if (dWithContext != null && dWithout != null) {
            assertThat(dWithContext.score()).isLessThan(dWithout.score());
        }
    }

    @Test
    void signalsSortedByScoreDescending() {
        String sgId = store.createSubgraph(new SubgraphInput("Mixed", SubgraphTypes.GENERAL, null), TENANT);
        store.addNode(new NodeInput("Orphan1", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Urgent Event", sgId, null, "test",
            null, null, tomorrow, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        for (int i = 1; i < signals.size(); i++) {
            assertThat(signals.get(i).score())
                .isLessThanOrEqualTo(signals.get(i - 1).score());
        }
    }

    @Test
    void centralitySignalForHighDegreeNode() {
        String sgId = store.createSubgraph(new SubgraphInput("Network", SubgraphTypes.GENERAL, null), TENANT);
        String hubId = store.addNode(new NodeInput("Hub", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        for (int i = 0; i < 5; i++) {
            String leafId = store.addNode(new NodeInput("Leaf" + i, sgId, null, "test",
                null, null, null, null, null, null, null, Map.of()), TENANT);
            store.addEdge(new EdgeInput(hubId, leafId, "connects", null, "test",
                null, null, null, null, null, Map.of()), TENANT);
        }

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).anyMatch(s ->
            s.category() == SignalCategory.CENTRALITY
            && s.question().contains("Hub"));
    }

    @Test
    void freshNodeIsNotStale() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("FreshNode", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        assertThat(signals).noneMatch(s ->
            s.category() == SignalCategory.TEMPORAL
            && s.description().contains("stale")
            && s.description().contains("FreshNode"));
    }

    @Test
    void worseningTrajectory_boostsCuriosity() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String nodeId = store.addNode(new NodeInput("Worsening Topic", sgId, null, "test",
                                                    null, null, null, null, -0.5, null, null, Map.of()), TENANT);

        Instant now = Instant.now();
        List<Memory> worseningMemories = List.of(
                new Memory("m1", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(3, ChronoUnit.HOURS), null, -0.2, 0.0, 0.0),
                new Memory("m2", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(2, ChronoUnit.HOURS), null, -0.4, 0.0, 0.0),
                new Memory("m3", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(1, ChronoUnit.HOURS), null, -0.6, 0.0, 0.0)
                                                );

        var gen = new CuriositySignalGenerator(store, stubMemoryStore(worseningMemories), CuriosityConfig.defaults());
        List<CuriositySignal> signals   = gen.computeSignals(TENANT, Set.of());

        CuriositySignal signal = signals.stream()
                                        .filter(s -> s.description().contains("Worsening Topic"))
                                        .findFirst().orElse(null);
        assertThat(signal).isNotNull();
        // Worsening trajectory should boost — score higher than raw structural signal (1.0)
        assertThat(signal.score()).isGreaterThan(1.0);
    }

    @Test
    void improvingTrajectory_dampensCuriosity() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String nodeId = store.addNode(new NodeInput("Improving Topic", sgId, null, "test",
                                                    null, null, null, null, 0.3, null, null, Map.of()), TENANT);

        Instant now = Instant.now();
        List<Memory> improvingMemories = List.of(
                new Memory("m1", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(3, ChronoUnit.HOURS), null, -0.6, 0.0, 0.0),
                new Memory("m2", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(2, ChronoUnit.HOURS), null, -0.3, 0.0, 0.0),
                new Memory("m3", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(1, ChronoUnit.HOURS), null, 0.1, 0.0, 0.0)
                                                );

        var gen = new CuriositySignalGenerator(store, stubMemoryStore(improvingMemories), CuriosityConfig.defaults());
        List<CuriositySignal> signals   = gen.computeSignals(TENANT, Set.of());

        CuriositySignal signal = signals.stream()
                                        .filter(s -> s.description().contains("Improving Topic"))
                                        .findFirst().orElse(null);
        assertThat(signal).isNotNull();
        assertThat(signal.score()).isLessThan(1.0);
    }

    @Test
    void noMemoryStore_fallsBackToSnapshot() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Negative Node", sgId, null, "test",
                                    null, null, null, null, -0.8, null, null, Map.of()), TENANT);

        var                   genNoMemory = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults());
        List<CuriositySignal> signals     = genNoMemory.computeSignals(TENANT, Set.of());

        CuriositySignal signal = signals.stream()
                                        .filter(s -> s.description().contains("Negative Node"))
                                        .findFirst().orElse(null);
        if (signal != null) {
            // Snapshot dampening: factor = max(0.1, 1.0 + (-0.8)) = 0.2
            assertThat(signal.score()).isLessThanOrEqualTo(0.3);
        }
    }

    @Test
    void highVolatility_boostsCuriosity() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String nodeId = store.addNode(new NodeInput("Volatile Topic", sgId, null, "test",
                                                    null, null, null, null, 0.0, null, null, Map.of()), TENANT);

        Instant now = Instant.now();
        // Oscillating arousal values produce high volatility
        List<Memory> volatileMemories = List.of(
                new Memory("m1", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(4, ChronoUnit.HOURS), null, 0.0, 0.8, 0.0),
                new Memory("m2", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(3, ChronoUnit.HOURS), null, 0.0, -0.5, 0.0),
                new Memory("m3", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(2, ChronoUnit.HOURS), null, 0.0, 0.7, 0.0),
                new Memory("m4", nodeId, AffectEvents.DOMAIN, TENANT, null, "PAD update", Map.of(),
                           now.minus(1, ChronoUnit.HOURS), null, 0.0, -0.4, 0.0)
                                               );

        var gen = new CuriositySignalGenerator(store, stubMemoryStore(volatileMemories), CuriosityConfig.defaults());
        List<CuriositySignal> signals = gen.computeSignals(TENANT, Set.of());

        CuriositySignal signal = signals.stream()
                                        .filter(s -> s.description().contains("Volatile Topic"))
                                        .findFirst().orElse(null);
        assertThat(signal).isNotNull();
        // Volatility boost should increase score above base (1.0 for orphan)
        assertThat(signal.score()).isGreaterThan(1.0);
    }

    @Test
    void categoryWeights_scaleSignalScores() {
        var config = CuriosityConfig.defaults().withCategoryWeights(Map.of("STRUCTURAL", 1.5, "QUALITY", 0.5));
        var gen    = new CuriositySignalGenerator(store, null, config);

        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Alice", sgId, null, "test",
                                    null, null, null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = gen.computeSignals(TENANT, Set.of());

        var structural = signals.stream()
                                .filter(s -> s.category() == SignalCategory.STRUCTURAL)
                                .findFirst().orElseThrow();
        assertThat(structural.score()).isEqualTo(1.5);
    }

    @Test
    void emptyCategoryWeights_noScaling() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Bob", sgId, null, "test",
                                    null, null, null, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = generator.computeSignals(TENANT, Set.of());

        var structural = signals.stream()
                                .filter(s -> s.category() == SignalCategory.STRUCTURAL)
                                .findFirst().orElseThrow();
        assertThat(structural.score()).isEqualTo(1.0);
    }

    @Test
    void subgraphProximityWeights_scaleProximitySignals() {
        var tfConfig = TemporalFocusConfig.defaults().withSubgraphProximityWeights(Map.of("person", 1.5));
        var gen = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), tfConfig);

        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Meeting", sgId, null, "test",
            null, null, tomorrow, null, null, null, null, Map.of()), TENANT);

        List<CuriositySignal> signals = gen.computeSignals(TENANT, Set.of());

        var proximityWithWeight = signals.stream()
                .filter(s -> s.category() == SignalCategory.PROXIMITY)
                .findFirst().orElseThrow();

        var genNoWeight = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults());
        List<CuriositySignal> baseSignals = genNoWeight.computeSignals(TENANT, Set.of());
        var proximityNoWeight = baseSignals.stream()
                .filter(s -> s.category() == SignalCategory.PROXIMITY)
                .findFirst().orElseThrow();

        assertThat(proximityWithWeight.score()).isGreaterThan(proximityNoWeight.score());
        assertThat(proximityWithWeight.score() / proximityNoWeight.score()).isCloseTo(1.5, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    void perAgentTemporalFocusWeightsComeFromTheAgentsProfile() {
        var focused = io.casehub.neocortex.cognitive.index.CognitiveDefaults.empty("planner")
                .withTemporalFocus(TemporalFocusConfig.defaults().withSubgraphProximityWeights(Map.of("person", 2.0)));
        var defaults = io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.forTesting(focused);
        var gen = new CuriositySignalGenerator(store, null, CuriosityConfig.defaults(), null, defaults);

        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);
        store.addNode(new NodeInput("Meeting", sgId, null, "test",
            null, null, tomorrow, null, null, null, null,
            Map.of("agent-id", "planner")), TENANT); // the planner's own node: an ownerless one is nobody's

        double planner = gen.computeSignals(TENANT, "planner", Set.of()).stream()
                .filter(s -> s.category() == SignalCategory.PROXIMITY).findFirst().orElseThrow().score();
        double tenantWide = gen.computeSignals(TENANT, Set.of()).stream()
                .filter(s -> s.category() == SignalCategory.PROXIMITY).findFirst().orElseThrow().score();
        assertThat(planner / tenantWide).isCloseTo(2.0, org.assertj.core.data.Offset.offset(0.01));
        assertThat(gen.profiledAgents(TENANT)).contains("planner");
    }

    private static CaseMemoryStore stubMemoryStore(List<Memory> memories) {
        return new CaseMemoryStore() {
            @Override
            public String store(MemoryInput input)       {return "stub";}

            @Override
            public List<Memory> query(MemoryQuery query) {return memories;}

            @Override
            public int erase(EraseRequest request)       {return 0;}
        };
    }
}
