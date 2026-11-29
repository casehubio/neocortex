package io.casehub.neocortex.cognition.regulation;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;

import java.util.List;

public class EmotionRegulationGoalParticipant implements CognitionTickParticipant {

    static final String PARTICIPANT = "emotion-regulation";

    private final EmotionRegulationTickParticipant regulationParticipant;
    private final GoalProposalOrchestrator goalOrchestrator;

    public EmotionRegulationGoalParticipant(EmotionRegulationTickParticipant regulationParticipant,
                                             GoalProposalOrchestrator goalOrchestrator) {
        this.regulationParticipant = regulationParticipant;
        this.goalOrchestrator = goalOrchestrator;
    }

    @Override
    public void tick(CognitionTickContext context) {
        // A goal formed by regulating an emotion lasts as long as that regulation is current:
        // regulation is of an emotion, and ends when the emotion is no longer felt or a later
        // event is appraised without it (EmotionRegulationTickParticipant.currentResult, on the
        // pipeline clock). It is not a standing goal (longitudinal audit, FINDING 24).
        var result = regulationParticipant.currentResult(context.agentId(), context.tenantId());
        if (result.isEmpty()) {
            goalOrchestrator.clearParticipantGoals(PARTICIPANT, context.agentId(), context.tenantId());
            return;
        }

        var reg = result.get();
        if (reg.isEnvironmentalStrategy()) {
            if (reg.regulationAxis() == null || reg.environmentalDirective() == null) {
                goalOrchestrator.clearParticipantGoals(PARTICIPANT, context.agentId(), context.tenantId());
                return;
            }
            var proposal = new DriveGoalProposal(
                    reg.regulationAxis(),
                    "regulation-" + reg.strategy().name().toLowerCase().replace('_', '-'),
                    reg.environmentalDirective(),
                    "Emotion regulation: " + reg.narrative(),
                    reg.regulatedIntensity());
            goalOrchestrator.registerParticipantGoals(PARTICIPANT, context.agentId(), context.tenantId(), List.of(proposal));
        } else if (reg.isSocialStrategy()) {
            var    axis        = reg.regulationAxis() != null ? reg.regulationAxis() : DriveAxis.AFFILIATION;
            String goalName    = "social-regulation-" + reg.strategy().name().toLowerCase().replace('_', '-');
            // Plain description of what the agent wants; the regulation narrative is already the
            // felt-state wording of the appraisal section, and an enum name is not prompt text.
            String description = socialDescription(reg.strategy(), reg.targetAgentId());
            var proposal = new DriveGoalProposal(
                    axis, goalName, description,
                    "Social regulation: " + description,
                    reg.regulatedIntensity());
            goalOrchestrator.registerParticipantGoals(PARTICIPANT, context.agentId(), context.tenantId(), List.of(proposal));
        } else {
            goalOrchestrator.clearParticipantGoals(PARTICIPANT, context.agentId(), context.tenantId());
        }
    }

    static String socialDescription(io.casehub.neocortex.cognition.regulation.EmotionRegulationStrategy strategy,
                                    @org.jspecify.annotations.Nullable String target) {
        String who = target != null ? target : "someone";
        return switch (strategy) {
            case SOCIAL_SUPPORT_SEEKING -> "wanting comfort or advice from " + who;
            case SOCIAL_SHARING -> "wanting to talk over what happened with " + who;
            case SOCIAL_WITHDRAWAL -> "wanting time away from " + (target != null ? target : "others");
            case CO_REGULATION -> "wanting to calm down together with " + who;
            case DELIBERATE_PROVOCATION -> "wanting to get a rise out of " + who;
            default -> "wanting company";
        };
    }
}
