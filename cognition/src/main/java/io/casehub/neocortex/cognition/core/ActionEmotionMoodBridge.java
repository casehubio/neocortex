package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.mindmap.ActionContext;
import io.casehub.neocortex.mindmap.ActionEmotionSink;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.util.List;
import java.util.Map;

/**
 * Takes the emotions a host's {@code ActionAppraisal} returned for an agent's recorded outcome to that agent's
 * mood. {@code ActionAppraisalObserver} (mindmap-intelligence) calls it once for each appraisal that returned
 * an emotion; with the default {@code NoOpActionAppraisal} it is never called.
 *
 * <p>What it does not do yet (unfinished wiring, listed in the capability manifest as {@code action-emotions}):
 * the emotions are not added to the felt emotions the prompt shows, and they are not regulated. They reach
 * mood only. It does not read the pipeline's subsystem switches either: in a pipeline whose mood is switched
 * off nothing ticks the signals it records, and they wait in the mood orchestrator.
 *
 * <p>On the factory path it is the default {@code ActionEmotionSink} bean
 * ({@code CognitionOrchestratorDefaults}), which the observer bean resolves. A host that assembles the
 * pipeline in code constructs it over the mood orchestrator it gave the builder and passes it to the
 * {@code ActionAppraisalObserver} it constructs.
 *
 * <p><b>Provenance:</b> engineering choice — wiring, not a new rule about minds: the mapping from emotions to a
 * mood signal is the one the appraisal of an observed event uses, called here unchanged, and no constant is
 * added. Whether an emotion about one's own or another's action should move mood as an emotion about an
 * observed event does has no source recorded here; it is what the host opts into by supplying an
 * {@code ActionAppraisal}.
 */
public final class ActionEmotionMoodBridge implements ActionEmotionSink {

    /** The cause of the mood signal, distinct from {@code appraisal-emotions} (an observed event's appraisal). */
    public static final String SOURCE = "action-emotions";
    /** The trace hop of the push, distinct from {@code mood.push} (an observed event's appraisal). */
    public static final String HOP = "mood.push.action";

    private final MoodOrchestrator mood;
    private final SignalTracer tracer;

    /**
     * @param mood    the mood orchestrator the pipeline ticks (the one passed to the builder, or the bean)
     * @param journal the pipeline's journal, or null for none
     */
    public ActionEmotionMoodBridge(MoodOrchestrator mood, @Nullable CognitiveJournal journal, Clock clock) {
        this.mood = java.util.Objects.requireNonNull(mood, "mood");
        var j = journal != null ? journal : CognitiveJournal.NOOP;
        this.tracer = new SignalTracer(() -> j, clock);
    }

    /**
     * Records the emotions as one mood signal for {@code context.apprasingAgentId()}, by the mapping the
     * appraisal of an observed event uses ({@link CognitionCore#pushEmotionsOnMood}: their intensity-weighted
     * centre as a {@code DirectShift}), under the cause {@link #SOURCE}. The agent's next mood tick applies
     * it; until then it waits among the mood orchestrator's pending signals, which the save point holds.
     * Traced as {@link #HOP} at the event {@code action:<turnId>}.
     */
    @Override
    public void onActionEmotions(ActionContext context, List<CognitiveEmotion> emotions) {
        if (emotions == null || emotions.isEmpty()) {return;}
        String agentId = context.apprasingAgentId(), tenantId = context.tenantId();
        var scope = tracer.enter(agentId, tenantId, EventRef.event("action:" + context.turnId()));
        try {
            CognitionCore.pushEmotionsOnMood(mood, emotions, agentId, tenantId, SOURCE, HOP,
                    Map.of("acting", context.actingAgentId()));
        } finally {
            SignalTracer.leave(scope);
        }
    }
}
