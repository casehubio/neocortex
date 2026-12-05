package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognition.appraisal.NoOpAppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveSource;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.cognition.prompt.BehavioralPromptSection;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Full-pipeline integration test for the habit rendering path.
 * Verifies the accessor chain: AppraisalTickParticipant.freshInputActivations()
 * → BehavioralPromptSection → HabitReliabilityComputer through a real
 * tick() → promptSections() cycle on CognitionCore.
 *
 * Refs #1265
 */
class HabitRenderingPipelineTest {

    private static final String AGENT = "agent-habit";
    private static final String TENANT = "tenant-habit";
    private static final DriveSource NOOP_DRIVE =
            (a, t) -> new DriveIntensity(DriveAxis.CURIOSITY, 0.0, "none");

    private InMemoryMindMapStore mindMap;
    private InMemoryCapsEngine caps;
    private MoodOrchestrator mood;
    private DriveOrchestrator drives;
    private EffectiveCognitiveDefaults defaults;

    @BeforeEach
    void setUp() {
        mindMap = new InMemoryMindMapStore();
        caps = new InMemoryCapsEngine();
        mood = new MoodOrchestrator(MoodConfig.defaults());
        drives = new DriveOrchestrator(
                NOOP_DRIVE, NOOP_DRIVE, NOOP_DRIVE, NOOP_DRIVE,
                mood, new DriveComposer(), DriveConfig.defaults());
        var profile = io.casehub.neocortex.cognitive.index.CognitiveDefaults.empty(AGENT)
                .withMoodBaseline(new io.casehub.neocortex.memory.mood.MoodBaseline(0, 0, 0));
        defaults = EffectiveCognitiveDefaults.forTesting(profile);
    }

    private CognitionCore buildCore() {
        var config = CognitionConfig.none()
                .with(CognitionConfig.Subsystem.APPRAISAL)
                .with(CognitionConfig.Subsystem.BEHAVIORAL);

        var classifier = new RuleBasedSituationClassifier(caps.topology());
        var core = CognitivePipelineBuilder.create(mood, drives)
                .config(config)
                .mindMapStore(mindMap)
                .effectiveDefaults(defaults)
                .appraisal(new NoOpAppraisalStrategy(), new NoOpSalienceStrategy())
                .situationClassifier(classifier)
                .capsEngine(caps)
                .build();

        core.setHabitConfig(new HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));
        return core;
    }

    private void seedBehavioralNode() {
        var sgId = mindMap.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), TENANT);
        mindMap.addNode(NodeInput.of("freeze-physical_threat", sgId)
                .withTraits(Set.of("CapsGenerated"))
                .withProperties(Map.of(
                        "caps-node-id", "freeze",
                        "category", "conflict",
                        "strength", "0.85",
                        "agent-id", AGENT,
                        "source-count", "15",
                        "dominant-input", "physical_threat",
                        BehavioralSynthesisPhase.SITUATION_FINGERPRINT,
                        "physical_threat:0.80|powerlessness:0.55")),
                TENANT);
    }

    @Test
    void automaticFraming_whenLowArousal() {
        var core = buildCore();
        seedBehavioralNode();

        core.tick(AGENT, TENANT, null, (a, t) -> Set.of(),
                "He was attacked and felt completely powerless");

        var rendered = renderBehavioralSection(core);
        assertThat(rendered)
                .as("Full pipeline should produce automatic habit framing at low arousal")
                .isNotNull()
                .containsIgnoringCase("without thinking");
    }

    @Test
    void automaticFraming_absent_whenHighArousal() {
        var core = buildCore();
        seedBehavioralNode();

        mood.record(new MoodSignal.DirectShift(0, 1.0, 0, "shock"),
                AGENT, TENANT);
        mood.tick(AGENT, TENANT);

        core.tick(AGENT, TENANT, null, (a, t) -> Set.of(),
                "He was attacked and felt completely powerless");

        var rendered = renderBehavioralSection(core);
        if (rendered != null) {
            assertThat(rendered)
                    .as("High arousal should suppress automatic habit framing")
                    .doesNotContainIgnoringCase("without thinking");
        }
    }

    private String renderBehavioralSection(CognitionCore core) {
        var context = new CognitionRenderContext(AGENT, TENANT, null);
        for (var section : core.promptSections(AGENT, TENANT)) {
            if (section instanceof BehavioralPromptSection behavioral) {
                return behavioral.render(context);
            }
        }
        return fail("BehavioralPromptSection not found in promptSections()");
    }
}
