package io.casehub.neocortex.cognition.regulation;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmotionRegulationGoalParticipantTest {

    private EmotionRegulationTickParticipant regulationParticipant;
    private GoalProposalOrchestrator goalOrchestrator;
    private CognitionTickContext context;

    @BeforeEach
    void setUp() {
        regulationParticipant = mock(EmotionRegulationTickParticipant.class);
        goalOrchestrator = mock(GoalProposalOrchestrator.class);
        context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
    }

    @Test
    void registersGoalForSituationSelection() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.SITUATION_SELECTION,
                List.of("anxiety"), List.of(),
                0.9, 0.5, 0.7,
                "You decide to leave", DriveAxis.AFFILIATION,
                "Avoid being alone with Muttley");
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(goalOrchestrator).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), captor.capture());

        @SuppressWarnings("unchecked")
        List<DriveGoalProposal> goals = captor.getValue();
        assertThat(goals).hasSize(1);
        assertThat(goals.getFirst().axis()).isEqualTo(DriveAxis.AFFILIATION);
        assertThat(goals.getFirst().goalDescription()).contains("Avoid being alone with Muttley");
    }

    @Test
    void registersGoalForSituationModification() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.SITUATION_MODIFICATION,
                List.of("frustration"), List.of("competence"),
                0.75, 0.5, 0.5,
                "You try to change the situation", DriveAxis.COMPETENCE,
                "Redirect the conversation");
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        verify(goalOrchestrator).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), any());
    }

    // An intrapersonal strategy forms no goal, and ends one an earlier strategy formed.
    @Test
    void doesNotRegisterGoalForInternalStrategy() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.RESPONSE_MODULATION,
                List.of("anger"), List.of("gloating"),
                0.85, 0.4, 0.6,
                "You hold back the triumph", null, null);
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        verify(goalOrchestrator, never()).registerParticipantGoals(any(), any(), any(), any());
        verify(goalOrchestrator).clearParticipantGoals("emotion-regulation", "a1", "t1");
    }

    // FINDING 24: a goal formed by regulating an emotion ends when that emotion is no longer felt
    // (no current regulation), on the pipeline clock, instead of staying for the rest of the run.
    @Test
    void doesNothingWhenNoRegulationResult() {
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.empty());

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        verify(goalOrchestrator, never()).registerParticipantGoals(any(), any(), any(), any());
        verify(goalOrchestrator).clearParticipantGoals("emotion-regulation", "a1", "t1");
    }

    // FINDING 24: the goal text is a plain description of what the agent wants, not the
    // regulation narrative (already in the appraisal section) and not an internal enum name.
    @Test
    void socialGoalDescriptionsArePlainDescriptions() {
        for (var strategy : EmotionRegulationStrategy.values()) {
            var result = new EmotionRegulationResult(strategy, List.of("ANGER"), List.of(),
                    0.8, 0.4, 0.5, "regulated by " + strategy.name(), DriveAxis.AFFILIATION, null, "sam");
            if (!result.isSocialStrategy()) {continue;}
            var orch = mock(GoalProposalOrchestrator.class);
            when(regulationParticipant.currentResult("a1", "t1")).thenReturn(Optional.of(result));
            new EmotionRegulationGoalParticipant(regulationParticipant, orch).tick(context);
            var captor = ArgumentCaptor.forClass(List.class);
            verify(orch).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), captor.capture());
            @SuppressWarnings("unchecked")
            List<DriveGoalProposal> goals = captor.getValue();
            String text = goals.getFirst().goalDescription();
            assertThat(text).as(strategy.name()).doesNotContain(strategy.name()).doesNotContain("regulated by")
                            .doesNotContain("[").contains("sam");
            assertThat(goals.getFirst().formationReason()).as(strategy.name()).doesNotContain(strategy.name());
            assertThat(io.casehub.neocortex.cognition.prompt.PromptFraming.instructionsIn(text)).as(text).isEmpty();
        }
    }

    @Test
    void socialStrategy_producesGoalWithAppendSemantics() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.SOCIAL_SUPPORT_SEEKING,
                List.of("ANXIETY"), List.of(),
                0.8, 0.4, 0.6,
                "You seek comfort from Penelope",
                DriveAxis.AFFILIATION, null, "penelope-pitstop");
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(goalOrchestrator).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), captor.capture());

        @SuppressWarnings("unchecked")
        List<DriveGoalProposal> goals = captor.getValue();
        assertThat(goals).hasSize(1);
        assertThat(goals.getFirst().goalName()).contains("social-regulation");
        assertThat(goals.getFirst().goalDescription()).contains("penelope-pitstop");
    }

    @Test
    void coRegulation_producesGoalWithTarget() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.CO_REGULATION,
                List.of("EMPATHY"), List.of(),
                0.7, 0.3, 0.7,
                "You comfort Dick Dastardly",
                DriveAxis.AFFILIATION, null, "dick-dastardly");
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(goalOrchestrator).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), captor.capture());

        @SuppressWarnings("unchecked")
        List<DriveGoalProposal> goals = captor.getValue();
        assertThat(goals).hasSize(1);
        assertThat(goals.getFirst().goalName()).contains("co-regulation");
    }

    @Test
    void environmentalStrategy_stillUsesRegisterGoals() {
        var result = new EmotionRegulationResult(
                EmotionRegulationStrategy.SITUATION_SELECTION,
                List.of("ANXIETY"), List.of(),
                0.9, 0.5, 0.7,
                "You leave the room",
                DriveAxis.AUTONOMY, "Avoid the library", null);
        when(regulationParticipant.currentResult("a1", "t1"))
                .thenReturn(Optional.of(result));

        var participant = new EmotionRegulationGoalParticipant(regulationParticipant, goalOrchestrator);
        participant.tick(context);

        verify(goalOrchestrator).registerParticipantGoals(eq("emotion-regulation"), eq("a1"), eq("t1"), any());
    }

}
