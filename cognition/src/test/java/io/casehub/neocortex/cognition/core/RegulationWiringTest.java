package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.CognitiveResourcePoolConfig;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.ManagedSession;
import io.casehub.platform.agent.session.SessionPipeline;
import io.smallrye.mutiny.Multi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that {@link CognitivePipelineBuilder} wires the shared {@link CognitiveResourcePool}
 * (and the mood/drive orchestrators) into the regulation participant it builds.
 */
class RegulationWiringTest {

    private static final String AGENT  = "agent1";
    private static final String TENANT = "tenant1";

    private static final String REGULATION_JSON = """
            {
                "strategy": "RESPONSE_MODULATION",
                "targetEmotions": ["anger"],
                "targetDrives": [],
                "peakOriginalIntensity": 0.9,
                "regulatedIntensity": 0.4,
                "effectiveness": 0.6,
                "narrative": "You hold it in"
            }
            """;

    private MoodOrchestrator  mood;
    private DriveOrchestrator drives;
    private DefaultCognitiveResourcePool pool;
    private CognitionCore core;

    @BeforeEach
    void setUp() {
        mood = new MoodOrchestrator(MoodConfig.defaults());
        drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(AGENT, TENANT)).thenReturn(Optional.of(
                new DriveProfile(AGENT, TENANT, Map.of(), 0.0, DriveAxis.CURIOSITY, Instant.now())));

        var poolDefaults = CognitiveDefaults.empty(AGENT)
                                            .withCognitiveResourcePoolConfig(CognitiveResourcePoolConfig.defaults());
        pool = new DefaultCognitiveResourcePool(EffectiveCognitiveDefaults.forTesting(poolDefaults));

        var session = mock(ManagedSession.class);
        when(session.query(any())).thenReturn(Multi.createFrom().item(new AgentEvent.TextDelta(REGULATION_JSON)));
        var sessionPipeline = mock(SessionPipeline.class);
        when(sessionPipeline.openSession(any(), any(AgentSessionInit.class))).thenReturn(session);

        // Anger with its own PAD projection (was PadProjection.NEUTRAL). Regulation now moves
        // mood by the change it makes to the appraisal's mood signal, so an emotion that carried
        // no PAD has nothing for regulation to take back.
        var angry = new CognitiveEmotion(EmotionType.ANGER, 0.9, "subject1",
                                         Instant.now(), EmotionSource.INTRINSIC,
                                         io.casehub.neocortex.cognitive.AlmaPadTable.project(EmotionType.ANGER, 0.9));
        AppraisalStrategy strongNegative = ctx -> new AppraisalResult(List.of(angry), List.of(), null);

        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
                return KnowledgeGapSummary.empty();
            }
        };

        core = CognitivePipelineBuilder.create(mood, drives)
                                       .memoryHygiene(noOpHygiene)
                                       .config(CognitionConfig.none().with("appraisal", true).with("regulation", true))
                                       .sessionPipeline(sessionPipeline)
                                       .appraisal(strongNegative, new NoOpSalienceStrategy())
                                       .cognitiveResourcePool(pool)
                                       .build();
    }

    @Test
    void regulationParticipantSharesTheBuilderPoolAndDepletesIt() {
        assertThat(core.regulationParticipant()).isNotNull();
        assertThat(pool.currentDepletion(AGENT, TENANT)).isZero();

        core.tick(AGENT, TENANT, null, (a, t) -> Set.of(), "someone insulted me", null, null);

        assertThat(core.regulationParticipant().currentResult(AGENT, TENANT)).isPresent();
        assertThat(pool.currentDepletion(AGENT, TENANT)).isGreaterThan(0.0);
    }

    @Test
    void successfulRegulationShiftsMood() {
        // Anger was regulated from 0.9 to 0.4. Regulation changes the emotion itself, so mood
        // must move back toward where it was, on the plain regulation path as well as coping.
        core.tick(AGENT, TENANT, null, (a, t) -> Set.of(), "someone insulted me", null, null);

        assertThat(core.regulationParticipant().currentResult(AGENT, TENANT)).isPresent();
        var angerRelief = io.casehub.neocortex.cognitive.AlmaPadTable.project(EmotionType.ANGER, 0.4 - 0.9);
        mood.tick(AGENT, TENANT);
        assertThat(mood.currentMood(AGENT, TENANT)).isPresent();
        assertThat(Math.signum(mood.currentMood(AGENT, TENANT).get().pleasure()))
                .isEqualTo(Math.signum(angerRelief.pleasure()));
    }

    private static final String COPING_JSON = """
            {
              "strategy": "PLANNING",
              "narrative": "I can manage this; I will take control of what I say next.",
              "goalOperations": [],
              "driveModulations": [],
              "attentionDirectives": []
            }
            """;

    @Test
    void copingIsConstructedAndRunsWhenEnabled() {
        var session = mock(ManagedSession.class);
        when(session.query(any())).thenReturn(Multi.createFrom().item(new AgentEvent.TextDelta(COPING_JSON)));
        var sessionPipeline = mock(SessionPipeline.class);
        when(sessionPipeline.openSession(any(), any(AgentSessionInit.class))).thenReturn(session);

        var angry = new CognitiveEmotion(EmotionType.ANGER, 0.7, "subject1",
                                         Instant.now(), EmotionSource.INTRINSIC, PadProjection.NEUTRAL);
        // Below the overwhelm gate (0.75): strong enough to cope with, not so strong that the
        // agent can only look away.
        AppraisalStrategy strongNegative = ctx -> new AppraisalResult(List.of(angry), List.of(), null);
        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
                return KnowledgeGapSummary.empty();
            }
        };
        var copingMood = new MoodOrchestrator(MoodConfig.defaults());
        var copingCore = CognitivePipelineBuilder.create(copingMood, drives)
                .memoryHygiene(noOpHygiene)
                .config(CognitionConfig.none().with("appraisal", true).with("regulation", true).with("coping", true))
                .sessionPipeline(sessionPipeline)
                .appraisal(strongNegative, new NoOpSalienceStrategy())
                .cognitiveResourcePool(pool)
                .build();

        assertThat(copingCore.enabledButUnwired()).doesNotContain("coping");

        copingCore.tick(AGENT, TENANT, null, (a, t) -> Set.of(), "someone insulted me", null, null);

        var coping = copingCore.regulationParticipant().currentCopingState(AGENT, TENANT);
        assertThat(coping).as("the coping loop must have run").isPresent();
        assertThat(coping.get().strategiesAttempted()).isNotEmpty();
        assertThat(copingCore.appraisalParticipant().currentRegulatedNarrative(AGENT, TENANT))
                .as("the re-interpretation reaches the felt-state wording")
                .isPresent();
    }

    @Test
    void anEmotionBelowTheCopingThresholdIsStillRegulatedWhenCopingIsOn() {
        var session = mock(ManagedSession.class);
        when(session.query(any())).thenReturn(Multi.createFrom().item(new AgentEvent.TextDelta(REGULATION_JSON)));
        var sessionPipeline = mock(SessionPipeline.class);
        when(sessionPipeline.openSession(any(), any(AgentSessionInit.class))).thenReturn(session);

        var annoyed = new CognitiveEmotion(EmotionType.ANGER, 0.58, "subject1",
                                           Instant.now(), EmotionSource.INTRINSIC, PadProjection.NEUTRAL);
        AppraisalStrategy moderate = ctx -> new AppraisalResult(List.of(annoyed), List.of(), null);
        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
                return KnowledgeGapSummary.empty();
            }
        };
        var withCoping = CognitivePipelineBuilder.create(new MoodOrchestrator(MoodConfig.defaults()), drives)
                .memoryHygiene(noOpHygiene)
                .config(CognitionConfig.none().with("appraisal", true).with("regulation", true).with("coping", true))
                .sessionPipeline(sessionPipeline)
                .appraisal(moderate, new NoOpSalienceStrategy())
                .build();

        withCoping.tick(AGENT, TENANT, null, (a, t) -> Set.of(), "someone was rude", null, null);

        assertThat(withCoping.regulationParticipant().currentCopingState(AGENT, TENANT)).isEmpty();
        assertThat(withCoping.regulationParticipant().currentResult(AGENT, TENANT))
                .as("turning coping on must not switch regulation off for moderate emotions")
                .isPresent();
    }
}
