package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.goal.CognitiveGoalConfig;
import io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator;
import io.casehub.neocortex.cognition.goal.CognitiveGoalState;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class EmergentGoalPromptSection implements CognitionPromptRenderer {

    private final GoalProposalOrchestrator  driveGoals;
    private final CognitiveGoalOrchestrator cognitiveGoals;
    private final CognitiveGoalConfig       config;

    public EmergentGoalPromptSection(GoalProposalOrchestrator driveGoals) {
        this(driveGoals, null, CognitiveGoalConfig.defaults());
    }

    public EmergentGoalPromptSection(GoalProposalOrchestrator driveGoals,
                                     @Nullable CognitiveGoalOrchestrator cognitiveGoals,
                                     CognitiveGoalConfig config) {
        this.driveGoals     = driveGoals;
        this.cognitiveGoals = cognitiveGoals;
        this.config         = config;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        String agentId  = context.agentId();
        String tenantId = context.tenantId();

        var unified = new ArrayList<UnifiedGoal>();

        if (driveGoals != null) {
            driveGoals.currentProposals(agentId, tenantId)
                      .ifPresent(proposals -> proposals.forEach(p ->
                              unified.add(UnifiedGoal.fromDrive(p, config.driveWeight()))));
        }

        // One line per want (docs/research/2026-12-13-motive-system-protocol.md sections 21 to 24). A
        // cold-start drive goal prints its drive's level. It gives way only to a drive line that prints that
        // same number for that drive (the proposal the level itself produced, in the host's words). A goal
        // the model formed or the host registered is a particular goal with its own number and is printed
        // beside it.
        var drivePrinted = new java.util.HashSet<String>();
        for (var goal : unified) {
            if (goal.driveAxis() != null) {drivePrinted.add(printedKey(goal.driveAxis(), goal.compositePriority()));}
        }

        if (cognitiveGoals != null) {
            Set<String> driveNames = (driveGoals != null)
                    ? driveGoals.registeredGoals(agentId, tenantId).stream()
                            .map(DriveGoalProposal::goalName).collect(java.util.stream.Collectors.toSet())
                    : Set.of();
            cognitiveGoals.currentState(agentId, tenantId)
                          .ifPresent(state -> state.goals().stream()
                                  .filter(ge -> !driveNames.contains(ge.goal().name()))
                                  .forEach(ge -> {
                                      DriveAxis axis = sourceDrive(ge);
                                      var level = axis != null && driveGoals != null
                                                  ? driveGoals.driveLevel(agentId, tenantId, axis)
                                                  : java.util.OptionalDouble.empty();
                                      if (level.isEmpty()) {
                                          unified.add(UnifiedGoal.fromCognitive(ge, config.driveWeight()));
                                      } else if (!drivePrinted.contains(
                                              printedKey(axis, level.getAsDouble() * config.driveWeight()))) {
                                          unified.add(UnifiedGoal.fromSeededDrive(ge, axis, level.getAsDouble(),
                                                                                  config.driveWeight()));
                                      }
                                  }));
        }

        if (unified.isEmpty()) {return null;}

        // What the agent has put off comes after what it is working on (engineering choice: an order, no number).
        unified.sort(Comparator.comparing(UnifiedGoal::putOff)
                               .thenComparing(Comparator.comparingDouble(UnifiedGoal::compositePriority).reversed()));
        return render(unified);
    }

    /** A drive and the number as it is printed for it. */
    private static String printedKey(DriveAxis axis, double priority) {
        return axis.name() + String.format(" %.2f", priority);
    }

    /** The drive a cold-start drive goal stands for ({@code source-drive}), or null for any other goal. */
    private static @Nullable DriveAxis sourceDrive(CognitiveGoalState.GoalEmotion ge) {
        String drive = ge.goal().property("source-drive").orElse(null);
        if (drive == null) {return null;}
        try {
            return DriveAxis.valueOf(drive.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String render(List<UnifiedGoal> goals) {
        var sb = new StringBuilder("Your current goals:");
        for (var goal : goals) {
            sb.append("\n- ");
            var dominant = goal.dominantEmotion();
            if (dominant != null) {
                sb.append(emotionLabel(dominant)).append(" ");
            }
            sb.append(goal.description());
            if (goal.surfacingCount() > 1) {
                sb.append(" (reminded ").append(goal.surfacingCount()).append(" times)");
            }
            sb.append(" [priority: ").append(String.format("%.2f", goal.compositePriority()));
            if (goal.driveAxis() != null) {
                sb.append(", drive: ").append(goal.driveAxis().name().toLowerCase());
            }
            sb.append("]");
            if (goal.putOff()) {sb.append(" (put off for now)");}
        }
        return sb.toString();
    }

    private static String emotionLabel(CognitiveEmotion emotion) {
        return switch (emotion.type()) {
            case FEAR -> "[CONCERNED]";
            case HOPE -> "[HOPEFUL]";
            case SATISFACTION -> "[COMPLETED]";
            case DISAPPOINTMENT -> "[MISSED]";
            case RELIEF -> "[RELIEVED]";
            case FEARS_CONFIRMED -> "[URGENT — MISSED]";
            case DISTRESS -> "[BLOCKED]";
            case PITY -> "[CONCERNED FOR OTHERS]";
            case HAPPY_FOR -> "[GLAD FOR OTHERS]";
            default -> "[" + emotion.type().name() + "]";
        };
    }

    private record UnifiedGoal(
            String description,
            double compositePriority,
            CognitiveEmotion dominantEmotion,
            DriveAxis driveAxis,
            int surfacingCount,
            boolean putOff
    ) {
        static UnifiedGoal fromDrive(DriveGoalProposal p, double driveWeight) {
            double priority = p.driveIntensity() * driveWeight;
            return new UnifiedGoal(p.goalDescription(), priority, null,
                                   p.axis(), 0, GoalProposalOrchestrator.isPutOff(p));
        }

        /**
         * A cold-start drive goal prints the drive's current level, by the formula a level-made proposal for
         * that drive uses, so the want's line moves with what happens and the number does not jump when the
         * proposal takes the line over. Engineering choice: which rendering of one number is printed.
         */
        static UnifiedGoal fromSeededDrive(CognitiveGoalState.GoalEmotion ge, DriveAxis axis,
                                           double level, double driveWeight) {
            var cognitive = fromCognitive(ge, driveWeight);
            return new UnifiedGoal(cognitive.description(), level * driveWeight, cognitive.dominantEmotion(),
                                   axis, cognitive.surfacingCount(), cognitive.putOff());
        }

        static UnifiedGoal fromCognitive(CognitiveGoalState.GoalEmotion ge, double driveWeight) {
            var goal = ge.goal();
            double mindmapPriority = goal.property("priority")
                                         .map(v -> {
                                             try {return Double.parseDouble(v);} catch (NumberFormatException e) {
                                                 return 0.5;
                                             }
                                         })
                                         .orElse(0.5);
            double priority = mindmapPriority * (1 - driveWeight);

            CognitiveEmotion dominant = ge.emotions().stream()
                                          .max(Comparator.comparingDouble(CognitiveEmotion::intensity))
                                          .orElse(null);

            int surfacingCount = goal.property("surfaced-count")
                                     .map(v -> {
                                         try {return Integer.parseInt(v);} catch (NumberFormatException e) {return 0;}
                                     })
                                     .orElse(0);

            return new UnifiedGoal(goal.name(), priority, dominant, null, surfacingCount,
                                   "true".equals(goal.property(GoalProposalOrchestrator.PUT_OFF).orElse(null)));
        }
    }
}
