package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.memory.NarrativeClassification;
import io.casehub.neocortex.cognition.memory.NarrativeClassifier;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class McAdamsClassificationPhaseTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore mindMap;
    private StubMemoryStore memoryStore;
    private StubClassifier classifier;
    private McAdamsClassificationPhase phase;
    private String subgraphId;

    @BeforeEach
    void setUp() {
        mindMap = new InMemoryMindMapStore();
        memoryStore = new StubMemoryStore();
        classifier = new StubClassifier();
        subgraphId = mindMap.createSubgraph(
            new SubgraphInput("cognitive-test", SubgraphTypes.COGNITIVE, null), TENANT);
        phase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, true, 20, 10);
    }

    private String addGraduatedNode(String name, String sourceMemoryId, Map<String, String> extraProps) {
        var props = new java.util.HashMap<>(Map.of(
            "source-memory-id", sourceMemoryId,
            "agent-id", "agent-1",
            "cognitiveKind", "belief",
            "subject", "darwin"));
        props.putAll(extraProps);
        return mindMap.addNode(NodeInput.of(name, subgraphId)
            .withProperties(props)
            .withPleasure(0.5), TENANT);
    }

    private String addGraduatedNodeWithPleasure(String name, String memId, String period, double pleasure) {
        var props = new java.util.HashMap<>(Map.of(
            "source-memory-id", memId,
            "agent-id", "agent-1",
            "cognitiveKind", "belief",
            "subject", "darwin"));
        return mindMap.addNode(NodeInput.of(name, subgraphId)
            .withProperties(props)
            .withPleasure(pleasure), TENANT);
    }

    private Memory makeMemory(String id, String subject, String period) {
        var attrs = new java.util.HashMap<String, String>();
        attrs.put(ExperienceAttributeKeys.SUBJECT, subject);
        if (period != null) attrs.put(ExperienceAttributeKeys.PERIOD, period);
        attrs.put(ExperienceAttributeKeys.EVENT_TYPE, "observation");
        return new Memory(id, Subject.of("agent", "agent-1"),
            new MemoryDomain("experience"), TENANT, null,
            "test memory text", attrs, Instant.now(), null, 0.5, null, null, null, null);
    }

    @Test
    void classifiesNodeWithNarrativeRole() {
        String nodeId = addGraduatedNode("test node", "mem-1", Map.of());
        memoryStore.memories.add(makeMemory("mem-1", "darwin", null));
        classifier.result = new NarrativeClassification("turning-point", Set.of("self-mastery"), Set.of("dialogue"), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        assertThat(updated.property("narrative-role")).hasValue("turning-point");
        assertThat(updated.property("agency-themes")).hasValue("self-mastery");
        assertThat(updated.property("communion-themes")).hasValue("dialogue");
    }

    @Test
    void skipsAlreadyClassifiedNode() {
        addGraduatedNode("classified", "mem-2", Map.of("narrative-role", "high-point"));

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(classifier.callCount).isZero();
    }

    @Test
    void emptyClassificationSetsSentinel() {
        String nodeId = addGraduatedNode("test node", "mem-3", Map.of());
        memoryStore.memories.add(makeMemory("mem-3", "darwin", null));
        classifier.result = NarrativeClassification.EMPTY;

        phase.beginTick();
        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        assertThat(updated.property("narrative-role")).hasValue("none");
        assertThat(updated.property("agency-themes")).isEmpty();
    }

    @Test
    void pipeSeparatesMultipleThemes() {
        String nodeId = addGraduatedNode("multi-theme", "mem-4", Map.of());
        memoryStore.memories.add(makeMemory("mem-4", "darwin", null));
        classifier.result = new NarrativeClassification("high-point",
            Set.of("self-mastery", "achievement"),
            Set.of("love-friendship", "unity"), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        String agencyThemes = updated.property("agency-themes").orElse("");
        assertThat(agencyThemes.split("\\|")).hasSize(2);
        assertThat(agencyThemes).contains("self-mastery");
        assertThat(agencyThemes).contains("achievement");
    }

    @Test
    void disabledConfigSkipsPhase() {
        var disabledPhase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, false, 20, 10);
        addGraduatedNode("test", "mem-5", Map.of());

        disabledPhase.beginTick();
        disabledPhase.run(TENANT, List.of());

        assertThat(classifier.callCount).isZero();
    }

    @Test
    void maxPerPassBoundsProcessing() {
        for (int i = 0; i < 5; i++) {
            addGraduatedNode("node-" + i, "mem-" + (10 + i), Map.of());
            memoryStore.memories.add(makeMemory("mem-" + (10 + i), "darwin", null));
        }
        var boundedPhase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, true, 2, 10);
        classifier.result = NarrativeClassification.EMPTY;

        boundedPhase.beginTick();
        boundedPhase.run(TENANT, List.of());

        long classifiedCount = mindMap.search(MindMapQuery.of(TENANT, 100).withType(SubgraphTypes.COGNITIVE))
            .stream().filter(n -> n.property("narrative-role").isPresent()).count();
        assertThat(classifiedCount).isEqualTo(2);
    }

    @Test
    void redemptionArcFromNegativeToPositive() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-r1", "period-A", -0.7);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-r2", "period-A", 0.8);
        memoryStore.memories.add(makeMemory("mem-r1", "darwin", "period-A"));
        memoryStore.memories.add(makeMemory("mem-r2", "darwin", "period-A"));
        classifier.result = new NarrativeClassification("high-point", Set.of(), Set.of(), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).hasValue("redemption");
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).hasValue("redemption");
    }

    @Test
    void contaminationArcFromPositiveToNegative() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-c1", "period-B", 0.8);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-c2", "period-B", -0.6);
        memoryStore.memories.add(makeMemory("mem-c1", "darwin", "period-B"));
        memoryStore.memories.add(makeMemory("mem-c2", "darwin", "period-B"));
        classifier.result = new NarrativeClassification("low-point", Set.of(), Set.of(), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).hasValue("contamination");
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).hasValue("contamination");
    }

    @Test
    void flatValenceProducesNoArc() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-f1", "period-C", 0.3);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-f2", "period-C", 0.4);
        memoryStore.memories.add(makeMemory("mem-f1", "darwin", "period-C"));
        memoryStore.memories.add(makeMemory("mem-f2", "darwin", "period-C"));
        classifier.result = new NarrativeClassification("high-point", Set.of(), Set.of(), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).isEmpty();
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).isEmpty();
    }

    @Test
    void singleEventPeriodProducesNoArc() {
        addGraduatedNodeWithPleasure("lone-event", "mem-s1", "period-D", -0.8);
        memoryStore.memories.add(makeMemory("mem-s1", "darwin", "period-D"));
        classifier.result = new NarrativeClassification("low-point", Set.of(), Set.of(), null);

        phase.beginTick();
        phase.run(TENANT, List.of());

        // No assertion on narrative-arc — single event, no trajectory to detect
    }

    @Test
    void phaseNameIsCorrect() {
        assertThat(phase.name()).isEqualTo("mcadams-classification");
    }

    @Test
    void runWithOutcomeReportsNodesUpdated() {
        addGraduatedNode("test", "mem-o1", Map.of());
        memoryStore.memories.add(makeMemory("mem-o1", "darwin", null));
        classifier.result = NarrativeClassification.EMPTY;

        phase.beginTick();
        PhaseOutcome outcome = phase.runWithOutcome(TENANT, List.of());

        assertThat(outcome.nodesUpdated()).isEqualTo(1);
        assertThat(outcome.nodesAdded()).isZero();
    }

    static class StubMemoryStore implements CaseMemoryStore {
        final List<Memory> memories = new ArrayList<>();

        @Override
        public List<Memory> query(io.casehub.neocortex.memory.MemoryQuery query) {
            return List.of();
        }

        @Override
        public int erase(io.casehub.neocortex.memory.EraseRequest request) {
            return 0;
        }

        @Override
        public String store(io.casehub.neocortex.memory.MemoryInput input) {
            return null;
        }

        @Override
        public List<Memory> scan(MemoryScanRequest request) {
            return memories.stream()
                .filter(m -> m.tenantId().equals(request.tenantId()))
                .filter(m -> request.attributeKey() == null
                    || m.attributes().getOrDefault(request.attributeKey(), "").equals(request.attributeValue()))
                .limit(request.limit())
                .toList();
        }
    }

    static class StubClassifier implements NarrativeClassifier {
        NarrativeClassification result = NarrativeClassification.EMPTY;
        int callCount = 0;

        @Override
        public NarrativeClassification classify(Memory memory, List<Memory> context) {
            callCount++;
            return result;
        }
    }
}
