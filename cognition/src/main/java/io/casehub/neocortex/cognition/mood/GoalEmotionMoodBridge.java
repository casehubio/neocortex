package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;

public class GoalEmotionMoodBridge implements CognitionTickParticipant {

    private final CognitiveGoalOrchestrator goalOrchestrator;
    private final MoodOrchestrator moodOrchestrator;

    public GoalEmotionMoodBridge(CognitiveGoalOrchestrator goalOrchestrator,
                                  MoodOrchestrator moodOrchestrator) {
        this.goalOrchestrator = goalOrchestrator;
        this.moodOrchestrator = moodOrchestrator;
    }

    @Override
    public void tick(CognitionTickContext context) {
        var agentId  = context.agentId();
        var tenantId = context.tenantId();

        var stateOpt = goalOrchestrator.currentState(agentId, tenantId);
        if (stateOpt.isEmpty()) {return;}

        var emotions = stateOpt.get().goals().stream()
                               .flatMap(ge -> ge.emotions().stream())
                               .toList();

        if (emotions.isEmpty()) {
            // No goal carries an emotion any more: the pull they exerted ends with them.
            moodOrchestrator.clearStandingBias("goal-emotions", agentId, tenantId);
            return;
        }

        double totalIntensity = emotions.stream()
                                        .mapToDouble(CognitiveEmotion::intensity)
                                        .sum();

        if (totalIntensity <= 0) {
            moodOrchestrator.clearStandingBias("goal-emotions", agentId, tenantId);
            return;
        }

        double weightedPleasure = emotions.stream()
                                          .mapToDouble(e -> e.intensity() * e.pad().pleasure())
                                          .sum() / totalIntensity;
        double weightedArousal = emotions.stream()
                                         .mapToDouble(e -> e.intensity() * e.pad().arousal())
                                         .sum() / totalIntensity;
        double weightedDominance = emotions.stream()
                                           .mapToDouble(e -> e.intensity() * e.pad().dominance())
                                           .sum() / totalIntensity;

        var bias = new io.casehub.neocortex.memory.mood.MoodState(
                agentId, tenantId, null,
                clamp(weightedPleasure), clamp(weightedArousal), clamp(weightedDominance),
                "goal-emotions", null, java.util.Set.of(), java.util.Map.of());
        if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
            var values = new java.util.TreeMap<String, Double>(io.casehub.neocortex.cognition.core.SignalTracer.emotions(emotions));
            values.put("p", bias.pleasure());
            values.put("a", bias.arousal());
            values.put("d", bias.dominance());
            io.casehub.neocortex.cognition.core.SignalTracer.hop(tenantId, agentId, "goal-emotion", values);
        }
        moodOrchestrator.setGoalBias(agentId, tenantId, bias);
    }

    private static double clamp(double value) {
        return Math.max(-2.0, Math.min(2.0, value));
    }
}
