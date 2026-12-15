package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CognitiveGraphGeneratorTest {

    private static final String TENANT = "test-tenant";

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "agent-1"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void fullPipelineProducesPopulatedStores() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(principal);
        var caps = new InMemoryCapsEngine();
        var axes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var defaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("agent-1", axes, null, List.of()));

        var request = new GenerationRequest("agent-1", TENANT, defaults, axes,
                mindMap, memory, caps, null, GenerationConfig.defaults());

        var generator = new CognitiveGraphGenerator();
        var result = generator.generate(request);

        assertThat(result.memoriesCreated()).isGreaterThan(0);
        assertThat(result.cognitiveNodesCreated()).isGreaterThan(0);
        assertThat(result.driveSeedsCreated()).isGreaterThan(0);
        assertThat(result.situationsSettled()).isNotEmpty();
        assertThat(result.llmTextGenerated()).isFalse();

        var capsState = caps.loadState(TENANT, "agent-1");
        assertThat(capsState).isNotNull();

        // Verify GOAL nodes were created
        var goals = mindMap.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.GOAL));
        assertThat(goals).isNotEmpty();
        assertThat(goals.getFirst().properties().get("source-drive")).isNotBlank();
        assertThat(goals.getFirst().provenance()).isEqualTo("cognitive-seeding");
    }

    /**
     * A disposition word does not reach a seeded drive goal: it already moves the drive's level every tick
     * (docs/research/2026-12-13-motive-system-protocol.md sections 17 to 19). Every character gets the same
     * four drive goals, with no number written on them.
     */
    @Test
    void seededDriveGoalsAreTheSameForEveryDisposition() {
        // social orient, rule following, risk appetite, autonomy, conflict mode
        var high = seededDriveGoals(new DispositionAxes("collaborative", "flexible", "bold", "autonomous", "compromising"));
        var low  = seededDriveGoals(new DispositionAxes("independent", "strict", "conservative", "directed", "avoiding"));

        assertThat(high.keySet()).containsExactlyInAnyOrder("affiliation", "autonomy", "competence", "curiosity");
        assertThat(low.keySet()).isEqualTo(high.keySet());
        for (String drive : high.keySet()) {
            assertThat(low.get(drive).name()).as(drive + " text").isEqualTo(high.get(drive).name());
            assertThat(low.get(drive).confidence().value()).as(drive + " confidence")
                    .isEqualTo(high.get(drive).confidence().value());
            assertThat(high.get(drive).properties()).as(drive + " carries no number").doesNotContainKey("priority");
            assertThat(low.get(drive).properties()).as(drive + " carries no number").doesNotContainKey("priority");
        }
    }

    private java.util.Map<String, io.casehub.neocortex.mindmap.MindMapNode> seededDriveGoals(DispositionAxes axes) {
        var mindMap = new InMemoryMindMapStore();
        var defaults = CognitiveDerivationEngine.derive(DescriptorView.of("agent-1", axes, null, List.of()));
        new CognitiveGraphGenerator().generate(new GenerationRequest("agent-1", TENANT, defaults, axes,
                mindMap, new InMemoryMemoryStore(principal), new InMemoryCapsEngine(), null, GenerationConfig.defaults()));
        var byDrive = new java.util.TreeMap<String, io.casehub.neocortex.mindmap.MindMapNode>();
        for (var goal : mindMap.search(MindMapQuery.of(TENANT, 100).withType(SubgraphTypes.GOAL))) {
            String drive = goal.properties().get("source-drive");
            if (drive != null) {byDrive.put(drive, goal);}
        }
        return byDrive;
    }

    @Test
    void idempotent() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(principal);
        var caps = new InMemoryCapsEngine();
        var axes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var defaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("agent-1", axes, null, List.of()));

        var request = new GenerationRequest("agent-1", TENANT, defaults, axes,
                mindMap, memory, caps, null, GenerationConfig.defaults());

        var generator = new CognitiveGraphGenerator();
        var first = generator.generate(request);
        var second = generator.generate(request);

        assertThat(first.memoriesCreated()).isGreaterThan(0);
        assertThat(second.memoriesCreated()).isEqualTo(0);
    }

    @Test
    void contrastingProfilesProduceDifferentGraphs() {
        var generator = new CognitiveGraphGenerator();

        var boldPrincipal = new CurrentPrincipal() {
            @Override public String actorId() { return "bold-agent"; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };
        var cautPrincipal = new CurrentPrincipal() {
            @Override public String actorId() { return "caut-agent"; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };

        var boldMindMap = new InMemoryMindMapStore();
        var boldMemory = new InMemoryMemoryStore(boldPrincipal);
        var boldCaps = new InMemoryCapsEngine();
        var boldAxes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var boldDefaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("bold-agent", boldAxes, null, List.of()));
        generator.generate(new GenerationRequest("bold-agent", TENANT, boldDefaults, boldAxes,
                boldMindMap, boldMemory, boldCaps, null, GenerationConfig.defaults()));

        var cautMindMap = new InMemoryMindMapStore();
        var cautMemory = new InMemoryMemoryStore(cautPrincipal);
        var cautCaps = new InMemoryCapsEngine();
        var cautAxes = new DispositionAxes("conservative", "independent", "directed", "strict", "competing");
        var cautDefaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("caut-agent", cautAxes, null, List.of()));
        generator.generate(new GenerationRequest("caut-agent", TENANT, cautDefaults, cautAxes,
                cautMindMap, cautMemory, cautCaps, null, GenerationConfig.defaults()));

        var boldBehavioural = boldMindMap.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.BEHAVIORAL));
        var cautBehavioural = cautMindMap.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.BEHAVIORAL));

        var boldAttractors = boldBehavioural.stream()
                .map(n -> n.properties().get("caps-node-id")).sorted().toList();
        var cautAttractors = cautBehavioural.stream()
                .map(n -> n.properties().get("caps-node-id")).sorted().toList();
        assertThat(boldAttractors).isNotEqualTo(cautAttractors);
    }

    @Test
    void generateCreatesAffinityGoalsWhenProfilePresent() {
        var mindMap = new InMemoryMindMapStore();
        var memory  = new InMemoryMemoryStore(principal);
        var caps    = new InMemoryCapsEngine();
        var axes    = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var affinityProfile = new io.casehub.neocortex.cognitive.index.AffinityProfile(List.of(
                new io.casehub.neocortex.cognitive.index.SeededAffinity("strategic-analysis", null, 0.8, null),
                new io.casehub.neocortex.cognitive.index.SeededAffinity("innovation", null, 0.7, "Find unconventional approaches")),
                                                                                       null);
        var derived = CognitiveDerivationEngine.derive(
                DescriptorView.of("agent-1", axes, null, List.of()));
        var bd = derived.behavioralDefaults();
        var defaults = derived.withBehavioralDefaults(new io.casehub.neocortex.cognitive.index.BehavioralDefaults(
                bd.curiosity(), bd.temporalFocus(), bd.socialCognition(),
                bd.cbrStrategy(), bd.habitDefaults(), affinityProfile, bd.beliefResistanceFactor()));
        var request = new GenerationRequest("agent-1", TENANT, defaults, axes,
                                            mindMap, memory, caps, null, GenerationConfig.defaults());
        var generator = new CognitiveGraphGenerator();
        var result    = generator.generate(request);
        assertThat(result.affinityGoalsCreated()).isEqualTo(2);
    }

    @Test
    void generateSkipsAffinityGoalsWhenNoSeededAffinities() {
        var mindMap = new InMemoryMindMapStore();
        var memory  = new InMemoryMemoryStore(principal);
        var caps    = new InMemoryCapsEngine();
        var axes    = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var defaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("agent-1", axes, null, List.of()));
        var request = new GenerationRequest("agent-1", TENANT, defaults, axes,
                                            mindMap, memory, caps, null, GenerationConfig.defaults());
        var generator = new CognitiveGraphGenerator();
        var result    = generator.generate(request);
        assertThat(result.affinityGoalsCreated()).isEqualTo(0);
    }
}
