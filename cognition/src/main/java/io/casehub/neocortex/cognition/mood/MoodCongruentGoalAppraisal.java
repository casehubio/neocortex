package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.AppraisalContext;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import io.casehub.neocortex.mindmap.GoalAppraisal;
import io.casehub.neocortex.mindmap.MindMapNode;

import java.util.List;

/**
 * Goal appraisal whose fear-onset threshold and urgency weight move with the mood's displacement from the agent's
 * resting baseline.
 *
 * <p><b>Not wired</b> (B5, 2026-12-12). No main code constructs it; the capability manifest reports it as
 * {@code mood-congruent-goal-appraisal: off}. Reasons:
 * <ul>
 *   <li>That mood infuses judgement is a published model (affect infusion, Forgas 1995, abstract seen); the mapping
 *       used here (arousal lowers the fear threshold and raises urgency, pleasure raises the threshold) and its
 *       factors are design choices with no confirmed source.</li>
 *   <li>Mood already reaches appraisal through the appraisal prompt's mood line; a second, mechanical path would count
 *       mood twice in one process.</li>
 *   <li>Agency's goal-orchestrator producer passes the agent's CURRENT mood as {@code moodBaseline}, so under agency
 *       the displacement is always zero and this class is inert.</li>
 * </ul>
 * Closed-loop experiment ({@code MoodCongruentGoalAppraisalLoopTest}, neutral baseline, one standing goal, steady
 * state): bounded for every case; gain per cycle 0.009–0.105 (worst: urgency 0.9, feasibility 0.8, surfaced); the
 * fixed point moves the goal bias by at most 0.03 (urgency 0.9, feasibility 0.2, surfaced: pleasure −0.295 → −0.324,
 * arousal 0.281 → 0.308).
 *
 * <p><b>Provenance:</b> first principles — why the class stays unwired. The argument: (1) the agent's mood is
 * already given to the appraisal that produces its emotions (the appraisal prompt's mood line), so mood already
 * acts on appraisal; (2) this class would make mood act on appraisal a second time, by moving the fear threshold
 * and the urgency weight; (3) a factor that enters one process by two paths acts twice in it. So wiring the class
 * would make mood act twice in one process, and it stays unwired until one path is chosen. No source decides this:
 * that mood infuses judgement in the congruent direction is a published model (Forgas 1995, <i>Psychol. Bull.</i>
 * 117(1), 39–66, abstract seen), and none of the sources seen says where in a pipeline mood must act
 * ({@code docs/research/2026-12-13-decision-literature.md}, Q6). The class is kept: it is unfinished wiring, not
 * dead code. The mapping and its factors ({@link MoodCongruenceConfig}) are not relabelled by this paragraph; the
 * list above says what they are.
 */
public class MoodCongruentGoalAppraisal implements GoalAppraisal {

    private final GoalAppraisal delegate;
    private final MoodOrchestrator moodOrchestrator;
    private final MoodCongruenceConfig config;

    public MoodCongruentGoalAppraisal(GoalAppraisal delegate,
                                       MoodOrchestrator moodOrchestrator,
                                       MoodCongruenceConfig config) {
        this.delegate = delegate;
        this.moodOrchestrator = moodOrchestrator;
        this.config = config;
    }

    @Override
    public List<CognitiveEmotion> appraise(MindMapNode goal, AppraisalContext context) {
        var mood = moodOrchestrator.currentMood(context.agentId(), context.tenantId());
        if (mood.isEmpty()) {
            return delegate.appraise(goal, context);
        }

        var modulated = modulateWeights(context.weights(), mood.get(), context.moodBaseline());
        var modCtx = new AppraisalContext(
                context.tenantId(), context.agentId(), context.moodBaseline(),
                context.surfacingCount(), context.lastProgressAt(), context.lastSurfacedAt(),
                context.relationshipScores(), modulated);
        return delegate.appraise(goal, modCtx);
    }

    AppraisalWeights modulateWeights(AppraisalWeights weights, MoodState mood, PadProjection baseline) {
        double arousalDisp = mood.arousal() - baseline.arousal();
        double pleasureDisp = mood.pleasure() - baseline.pleasure();

        double fearMult = 1.0
                - config.arousalCongruenceFactor() * arousalDisp
                + config.pleasureCongruenceFactor() * pleasureDisp;
        fearMult = Math.clamp(fearMult, config.minThresholdMultiplier(), config.maxThresholdMultiplier());

        double urgencyMult = 1.0 + config.arousalCongruenceFactor() * arousalDisp * 0.5;
        urgencyMult = Math.clamp(urgencyMult, 0.5, 2.0);

        return new AppraisalWeights(
                weights.urgencyWeight() * urgencyMult,
                weights.relationshipWeight(),
                weights.fearOnsetThreshold() * fearMult,
                weights.selfStandardsStrictness(),
                weights.otherStandardsStrictness(),
                weights.negativeReactivity(),
                weights.positiveReactivity());
    }
}
