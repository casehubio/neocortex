package io.casehub.neocortex.mindmap;

import io.casehub.neocortex.cognitive.CognitiveEmotion;

import java.util.List;

/**
 * Receives the emotions an {@link ActionAppraisal} returned for one appraised action, so that they reach the
 * agent who appraised it ({@link ActionContext#apprasingAgentId()}: the agent whose recorded outcome was
 * appraised, for its own action and for another agent's action alike).
 *
 * <p>{@code ActionAppraisalObserver} (mindmap-intelligence) calls it once for each appraisal that returned at
 * least one emotion, and never for an empty result, so with the default no-op appraisal it is never called.
 * The cognition module supplies the implementation that takes the emotions to mood; it is an interface here
 * because mindmap-intelligence cannot depend on cognition, and a plain interface (not a CDI event) so that a
 * host that assembles the pipeline in code can pass one to the observer's constructor.
 */
@FunctionalInterface
public interface ActionEmotionSink {

    /**
     * @param context  the appraised action; {@code apprasingAgentId} is the agent the emotions belong to
     * @param emotions what the appraisal returned for it: never empty
     */
    void onActionEmotions(ActionContext context, List<CognitiveEmotion> emotions);
}
