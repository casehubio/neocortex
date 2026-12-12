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

        // Each goal's appraisal is pooled on its own, as the appraisal bridges pool one appraisal's ramp split
        // (EmotionCentre.pooled); emotions of different goals are separate responses and are not pooled
        // together. The centre is the intensity-weighted mean EmotionCentre takes (A7). CognitiveEmotion requires a
        // PAD, so there is no null PAD to guard against.
        var emotions = new java.util.ArrayList<CognitiveEmotion>();
        for (var ge : stateOpt.get().goals()) {emotions.addAll(EmotionCentre.pooled(ge.emotions()));}

        if (emotions.isEmpty()) {
            // Nothing was appraised this tick. A goal on its surfacing cooldown still stands, and so does the
            // pull of its last appraisal (a standing bias lasts as long as its condition, as the anticipation
            // and dissonance biases do); the pull ends when no goal stands. Clearing it on every cooldown tick
            // made it flicker on and off (plain defect).
            if (!goalOrchestrator.hasStandingGoals(agentId, tenantId)) {
                moodOrchestrator.clearStandingBias("goal-emotions", agentId, tenantId);
            }
            return;
        }

        // Intensity-weighted centre over the pooled lists (EmotionCentre.of would pool across goals again).
        double total = 0.0, weightedPleasure = 0.0, weightedArousal = 0.0, weightedDominance = 0.0;
        for (var e : emotions) {
            if (!(e.intensity() > 0)) {continue;}
            total += e.intensity();
            weightedPleasure += e.intensity() * e.pad().pleasure();
            weightedArousal += e.intensity() * e.pad().arousal();
            weightedDominance += e.intensity() * e.pad().dominance();
        }
        if (total <= 0) {
            moodOrchestrator.clearStandingBias("goal-emotions", agentId, tenantId);
            return;
        }
        weightedPleasure /= total;
        weightedArousal /= total;
        weightedDominance /= total;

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
