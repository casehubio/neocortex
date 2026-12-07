package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SyntheticGraphWriterTest {

    private static final String TENANT = "tenant-1";
    private static final MoodBaseline NEUTRAL = new MoodBaseline(0, 0, 0);

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "agent-1"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void writesFormativeMemories() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var unit = unitWith("rejection", "relationship", "cautious_approach", 0.5,
                "I tend to hold back.", "Trust must be earned.");
        var config = GenerationConfig.defaults();

        var result = SyntheticGraphWriter.write("agent-1", TENANT,
                List.of(unit), mindMap, memory, NEUTRAL, config, Map.of());

        assertThat(result.memoriesCreated()).isEqualTo(1);
        var memories = memory.query(MemoryQuery.forSubject(
                Subject.of("agent", "agent-1"),
                new MemoryDomain("experience"), TENANT).withLimit(100));
        assertThat(memories).hasSize(1);
        assertThat(memories.getFirst().text()).contains("I tend to hold back");
    }

    @Test
    void writesCognitiveNodes() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var unit = unitWith("rejection", "relationship", "cautious_approach", 0.5,
                "I tend to hold back.", "Trust must be earned.");
        var config = GenerationConfig.defaults();

        SyntheticGraphWriter.write("agent-1", TENANT,
                List.of(unit), mindMap, memory, NEUTRAL, config, Map.of());

        var nodes = mindMap.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.COGNITIVE));
        assertThat(nodes).hasSize(1);
        assertThat(nodes.getFirst().name()).contains("Trust must be earned");
        assertThat(nodes.getFirst().provenance()).isEqualTo("cognitive-seeding");
        assertThat(nodes.getFirst().properties().get("cognitiveKind")).isEqualTo("synthetic-seed");
    }

    @Test
    void writesBehaviouralNodesAboveThreshold() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var strongUnit = unitWith("rejection", "relationship", "cautious_approach", 0.5,
                "Memory text.", "Belief text.");
        var weakUnit = unitWith("mastery", "achievement", "approach", 0.1,
                "Weak memory.", "Weak belief.");
        var config = GenerationConfig.defaults();

        SyntheticGraphWriter.write("agent-1", TENANT,
                List.of(strongUnit, weakUnit), mindMap, memory, NEUTRAL, config, Map.of());

        var behavioural = mindMap.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.BEHAVIORAL));
        assertThat(behavioural).hasSize(1);
        assertThat(behavioural.getFirst().properties().get("caps-node-id")).isEqualTo("cautious_approach");
        assertThat(behavioural.getFirst().traits()).contains("CapsGenerated");
        assertThat(behavioural.getFirst().traits()).doesNotContain("prompt-eligible");
    }

    @Test
    void writesAffectTrajectory() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var unit = unitWith("rejection", "relationship", "cautious_approach", 0.5,
                "Memory text.", "Belief text.");
        var config = GenerationConfig.defaults();

        var result = SyntheticGraphWriter.write("agent-1", TENANT,
                List.of(unit), mindMap, memory, NEUTRAL, config, Map.of());

        assertThat(result.affectPointsCreated()).isBetween(5, 7);
        var moods = memory.query(MemoryQuery.forSubject(
                Subject.of("agent", "agent-1"),
                new MemoryDomain("mood"), TENANT).withLimit(100));
        assertThat(moods).hasSizeBetween(5, 7);
    }

    @Test
    void skipsAffectTrajectoryWhenDisabled() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        var unit = unitWith("rejection", "relationship", "cautious_approach", 0.5,
                "Memory text.", "Belief text.");
        var config = new GenerationConfig(0.15, 0.3, 24, false, true);

        var result = SyntheticGraphWriter.write("agent-1", TENANT,
                List.of(unit), mindMap, memory, NEUTRAL, config, Map.of());

        assertThat(result.affectPointsCreated()).isEqualTo(0);
    }

    private static SeedContentUnit unitWith(String situationId, String category,
                                            String attractor, double strength,
                                            String memoryText, String beliefText) {
        return new SeedContentUnit(situationId, category, attractor, strength,
                Map.of(), -0.3, 0.2, -0.1, "approach", category,
                memoryText, beliefText);
    }
}
