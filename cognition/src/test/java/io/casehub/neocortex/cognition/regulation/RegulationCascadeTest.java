package io.casehub.neocortex.cognition.regulation;

import io.casehub.neocortex.caps.AgentCapsState;
import static org.assertj.core.api.Assertions.assertThat;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.mockito.AdditionalMatchers;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.cognition.settlement.CapsSettlementParticipant;
import io.casehub.neocortex.cognition.settlement.TickCapsSettlement;
import io.casehub.neocortex.cognition.journal.EventRef;

class RegulationCascadeTest {

    private AppraisalTickParticipant appraisalParticipant;
    private EmotionRegulationGenerationPhase generationPhase;
    private CapsEngine capsEngine;
    private CapsSettlementParticipant settlementParticipant;
    private CognitionTickContext context;
    private CognitionConfig config;

    @BeforeEach
    void setUp() {
        appraisalParticipant = mock(AppraisalTickParticipant.class);
        generationPhase = mock(EmotionRegulationGenerationPhase.class);
        capsEngine = mock(CapsEngine.class);
        context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        config = CognitionConfig.none().with("regulation", true).with("appraisal", true);
    }

    private void setupAppraisal(double intensity) {
        var emotion = new CognitiveEmotion(EmotionType.ANGER, intensity, "subject1",
                Instant.now(), EmotionSource.INTRINSIC, PadProjection.NEUTRAL);
        var appraisal = new AppraisalResult(List.of(emotion), List.of(), null);
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.of(appraisal));
    }

    private void setupCapsSettling(CapsAttractor... attractors) {
        var capsState = new AgentCapsState("a1", "t1", 1, Map.of(), Map.of());
        when(capsEngine.loadState("t1", "a1")).thenReturn(capsState);
        var settlingResult = new SettlingResult(Map.of(), 10,
                ConvergenceType.CONVERGED, 0.5, List.of(attractors));
        when(capsEngine.settle(eq(capsState), any())).thenReturn(settlingResult);
        var settlement = new TickCapsSettlement(EventRef.tick(1), Map.of(),
                Map.of(), Map.of(), List.of(attractors), 10, "CONVERGED", 0.5);
        settlementParticipant = mock(CapsSettlementParticipant.class);
        when(settlementParticipant.currentSettlement("a1", "t1")).thenReturn(Optional.of(settlement));
    }

    @Test
    void capsSettlingPinsStrategy() {
        setupAppraisal(0.65);
        setupCapsSettling(new CapsAttractor("regulation", "cognitive_change", 0.5, false, 1));

        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config, generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults(), null, null, null, null, null, null, null,
                settlementParticipant);
        participant.tick(context);

        verify(generationPhase).generate(
                eq(context), any(), any(), anyDouble(), anyDouble(), isNull(),
                eq(EmotionRegulationStrategy.COGNITIVE_CHANGE),
                isNull(), eq(EmotionType.ANGER), isNull(), isNull(), isNull(), isNull());
    }

    // Was capsAmbivalentFallsThrough: with two close strategies and no dominance margin met, the
    // choice fell through to the later layers. The CAPS layer now makes a soft choice among the
    // regulation outputs in proportion to their strength (RegulationChoice), so one of the two is
    // chosen; long-run audit finding 13.
    @Test
    void capsAmbivalentChoosesOneOfTheEngagedStrategies() {
        setupAppraisal(0.65);
        setupCapsSettling(
                new CapsAttractor("regulation", "cognitive_change", 0.40, false, 1),
                new CapsAttractor("regulation", "attentional_deployment", 0.35, false, 1));

        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config, generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults(), null, null, null, null, null, null, null,
                settlementParticipant);
        participant.tick(context);

        verify(generationPhase).generate(
                eq(context), any(), any(), anyDouble(), anyDouble(), isNull(),
                AdditionalMatchers.or(eq(EmotionRegulationStrategy.COGNITIVE_CHANGE),
                                      eq(EmotionRegulationStrategy.ATTENTIONAL_DEPLOYMENT)),
                isNull(), eq(EmotionType.ANGER), isNull(), isNull(), isNull(), isNull());
    }

    @Test
    void safetyHardGateSkipsCaps() {
        setupAppraisal(0.85);

        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config, generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults());
        participant.tick(context);

        // The network is still settled on the situation once (with and without input), because
        // the situational-personality detector reads that settle; the gate's choice stands.
        verify(capsEngine, org.mockito.Mockito.atMost(2)).settle(any(), any());
        verify(generationPhase).generate(
                eq(context), any(), any(), anyDouble(), anyDouble(), isNull(),
                eq(EmotionRegulationStrategy.ATTENTIONAL_DEPLOYMENT),
                isNull(), eq(EmotionType.ANGER), isNull(), isNull(), isNull(), isNull());
    }

    @Test
    void capsWeightUpdateAfterRegulation() {
        setupAppraisal(0.65);
        setupCapsSettling(new CapsAttractor("regulation", "cognitive_change", 0.5, false, 1));

        var regulationResult = new EmotionRegulationResult(
                EmotionRegulationStrategy.COGNITIVE_CHANGE,
                List.of("ANGER"), List.of(),
                0.65, 0.3, 0.7,
                "reappraised the situation", null, null);
        when(generationPhase.generate(
                any(CognitionTickContext.class), any(AppraisalResult.class), any(),
                anyDouble(), anyDouble(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(regulationResult);
        when(capsEngine.updateWeights(any(), any(WeightUpdateContext.class)))
                .thenReturn(new AgentCapsState("a1", "t1", 2, Map.of(), Map.of()));
        // Learning goes through the engine's atomic update; run the real default on the mock.
        when(capsEngine.updateAndSave(any(), any(), any())).thenCallRealMethod();

        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config, generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults(), null, null, null, null, null, null, null,
                settlementParticipant);
        participant.tick(context);

        verify(capsEngine).updateAndSave(eq("t1"), eq("a1"), any());
        verify(capsEngine).updateWeights(
                any(AgentCapsState.class), any(WeightUpdateContext.class));
    }

    /**
     * Cognitive-model rationale §4.4: regulation AND coping teach the output node of the strategy used, at its
     * effectiveness. A coping strategy that acts directly (not routed to regulation) has no reported
     * effectiveness; it is defined as regulation's own (prompt: regulated = peak × (1 − effectiveness)), from the
     * peak emotion before coping and the same emotion after the coping loop's re-appraisal. One learning step
     * per episode.
     */
    @Test
    void directCopingTeachesItsOwnOutputNodeAtTheReductionRelativeToPeak() {
        setupAppraisal(0.65);
        setupCapsSettling(new CapsAttractor("regulation", "cognitive_change", 0.5, false, 1));
        var peak = new CognitiveEmotion(EmotionType.ANGER, 0.65, "subject1",
                Instant.now(), EmotionSource.INTRINSIC, PadProjection.NEUTRAL);
        var after = new CognitiveEmotion(EmotionType.ANGER, 0.26, "subject1",
                Instant.now(), EmotionSource.INTRINSIC, PadProjection.NEUTRAL);
        when(appraisalParticipant.currentContext("a1", "t1"))
                .thenReturn(Optional.of(mock(io.casehub.neocortex.cognition.appraisal.AppraisalContext.class)));
        var copingState = io.casehub.neocortex.cognition.coping.CopingState.initial("original", Map.of(), List.of(peak))
                .withStrategy(new io.casehub.neocortex.cognition.coping.CopingStrategyAttempt(
                        io.casehub.neocortex.cognition.coping.CopingStrategy.PLANNING, 0, "a plan"))
                .withEmotions(List.of(after));
        var loop = mock(io.casehub.neocortex.cognition.coping.CopingMicroLoop.class);
        when(loop.execute(any(), any(), any(), any(), any(), any(), any())).thenReturn(copingState);
        when(capsEngine.updateWeights(any(), any(WeightUpdateContext.class)))
                .thenReturn(new AgentCapsState("a1", "t1", 2, Map.of(), Map.of()));
        when(capsEngine.updateAndSave(any(), any(), any())).thenCallRealMethod();

        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config.with("coping", true), generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults(), null, loop, null, null, null, null, null,
                settlementParticipant);
        participant.tick(context);

        var captured = org.mockito.ArgumentCaptor.forClass(WeightUpdateContext.class);
        verify(capsEngine, org.mockito.Mockito.times(1)).updateAndSave(eq("t1"), eq("a1"), any());
        verify(capsEngine, org.mockito.Mockito.times(1)).updateWeights(any(AgentCapsState.class), captured.capture());
        org.mockito.Mockito.verifyNoInteractions(generationPhase);
        assertThat(captured.getValue().targets()).containsOnlyKeys("planning");
        assertThat(captured.getValue().targets().get("planning")).isCloseTo((0.65 - 0.26) / 0.65,
                org.assertj.core.api.Assertions.within(1e-12));
        assertThat(captured.getValue().outcomeIntensity()).isCloseTo(0.39, org.assertj.core.api.Assertions.within(1e-12));
    }

    // --- coping's change to mood applies from the tick after the felt response ---

    private static final PadProjection ANGER_PAD = new PadProjection(-0.5, 0.6, 0.3);

    private CognitiveEmotion anger(double intensity) {
        return new CognitiveEmotion(EmotionType.ANGER, intensity, "subject1",
                Instant.now(), EmotionSource.INTRINSIC, ANGER_PAD);
    }

    private io.casehub.neocortex.cognition.mood.MoodOrchestrator moodWithTheFeltResponse() {
        var mood = new io.casehub.neocortex.cognition.mood.MoodOrchestrator(
                io.casehub.neocortex.cognition.mood.MoodConfig.defaults(),
                java.time.Clock.fixed(Instant.parse("2026-08-21T00:00:00Z"), java.time.ZoneId.of("UTC")));
        mood.record(new io.casehub.neocortex.cognition.mood.MoodSignal.DirectShift(
                ANGER_PAD.pleasure(), ANGER_PAD.arousal(), ANGER_PAD.dominance(), "felt"), "a1", "t1");
        return mood;
    }

    /** Ticks the participant on a coping episode that used {@code strategy}, with a real mood orchestrator. */
    private io.casehub.neocortex.cognition.mood.MoodOrchestrator moodAfterCopingWith(
            io.casehub.neocortex.cognition.coping.CopingStrategy strategy) {
        var felt = anger(0.65);
        when(appraisalParticipant.freshResult("a1", "t1"))
                .thenReturn(Optional.of(new AppraisalResult(List.of(felt), List.of(), null)));
        setupCapsSettling(new CapsAttractor("regulation", "cognitive_change", 0.5, false, 1));
        when(appraisalParticipant.currentContext("a1", "t1"))
                .thenReturn(Optional.of(mock(io.casehub.neocortex.cognition.appraisal.AppraisalContext.class)));
        var copingState = io.casehub.neocortex.cognition.coping.CopingState.initial("original", Map.of(), List.of(felt))
                .withStrategy(new io.casehub.neocortex.cognition.coping.CopingStrategyAttempt(strategy, 0, "an attempt"))
                .withEmotions(List.of(anger(0.26)));
        var loop = mock(io.casehub.neocortex.cognition.coping.CopingMicroLoop.class);
        when(loop.execute(any(), any(), any(), any(), any(), any(), any())).thenReturn(copingState);
        when(capsEngine.updateWeights(any(), any(WeightUpdateContext.class)))
                .thenReturn(new AgentCapsState("a1", "t1", 2, Map.of(), Map.of()));
        when(capsEngine.updateAndSave(any(), any(), any())).thenCallRealMethod();
        if (strategy.isRegulationRouted()) {
            var regulated = new EmotionRegulationResult(strategy.regulationStrategy().orElseThrow(),
                    List.of("ANGER"), List.of(), 0.65, 0.26, 0.6, "seen another way", null, null);
            when(generationPhase.generateForCoping(any(), any(), any(), anyDouble(), anyDouble(), any(), any(), any()))
                    .thenReturn(regulated);
        }
        var mood = moodWithTheFeltResponse();
        var participant = new EmotionRegulationTickParticipant(
                appraisalParticipant, config.with("coping", true), generationPhase, null, null, null, null,
                capsEngine, RegulationCascadeConfig.defaults(), null, loop, null, null, null, null, mood,
                settlementParticipant);
        participant.tick(context);
        return mood;
    }

    private void assertTheCopingShiftArrivesATickAfterTheFeltResponse(
            io.casehub.neocortex.cognition.mood.MoodOrchestrator mood) {
        var feltOnly = ((io.casehub.neocortex.cognition.mood.MoodTick.Updated) moodWithTheFeltResponse().tick("a1", "t1"))
                .moodState();
        var first = ((io.casehub.neocortex.cognition.mood.MoodTick.Updated) mood.tick("a1", "t1")).moodState();
        assertThat(first.pleasure()).as("pleasure on the tick of the felt response: the felt response alone")
                .isEqualTo(feltOnly.pleasure());
        assertThat(first.arousal()).as("arousal on the tick of the felt response: the felt response alone")
                .isEqualTo(feltOnly.arousal());
        var second = mood.tick("a1", "t1");
        assertThat(second).as("the following tick applies coping's change")
                .isInstanceOf(io.casehub.neocortex.cognition.mood.MoodTick.Updated.class);
        var after = ((io.casehub.neocortex.cognition.mood.MoodTick.Updated) second).moodState();
        assertThat(after.pleasure()).as("coping eased the anger, so pleasure recovers on the following tick")
                .isGreaterThan(first.pleasure());
        assertThat(after.arousal()).as("and arousal comes down on the following tick").isLessThan(first.arousal());
    }

    @Test
    void directCopingChangesMoodFromTheTickAfterTheFeltResponse() {
        var mood = moodAfterCopingWith(io.casehub.neocortex.cognition.coping.CopingStrategy.PLANNING);
        org.mockito.Mockito.verifyNoInteractions(generationPhase);
        assertTheCopingShiftArrivesATickAfterTheFeltResponse(mood);
    }

    @Test
    void copingRoutedThroughRegulationChangesMoodFromTheTickAfterTheFeltResponse() {
        var mood = moodAfterCopingWith(io.casehub.neocortex.cognition.coping.CopingStrategy.POSITIVE_REINTERPRETATION);
        verify(generationPhase).generateForCoping(any(), any(), any(), anyDouble(), anyDouble(), any(), any(), any());
        assertTheCopingShiftArrivesATickAfterTheFeltResponse(mood);
    }
}
