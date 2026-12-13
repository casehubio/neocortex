package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.ContinuumPosition;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationCompleted;
import io.casehub.neocortex.mindmap.intelligence.consolidation.RecurringThoughtPhase;

import java.util.Map;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;

public class CognitionTestAccess {

    /** How far mood must move from the last mood written to history before it is written again. */
    public static double moodHistoryStep() {
        return CognitionCore.MOOD_HISTORY_STEP;
    }

    public static void pushConsolidationArtifacts(
            ConsolidationMediator mediator, ConsolidationCompleted event) {
        mediator.onConsolidation(event);
    }

    public static void setAppraisalParticipant(CognitionCore core,
                                               AppraisalTickParticipant participant) {
        try {
            var field = CognitionCore.class.getDeclaredField("appraisalParticipant");
            field.setAccessible(true);
            field.set(core, participant);
        } catch (Exception e) {
            throw new RuntimeException("Cannot set appraisalParticipant", e);
        }
    }


    @SuppressWarnings("unchecked")
    public static Map<String, ContinuumPosition> lastContinuumMap(CognitionCore core) {
        return core.lastContinuumMap();
    }

    public static RecurringThoughtPhase createRecurringThoughtPhase(
            CaseMemoryStore memStore, MindMapStore mindMapStore, EffectiveCognitiveDefaults registry) {
        try {
            var ctor = RecurringThoughtPhase.class.getDeclaredConstructor(
                CaseMemoryStore.class, MindMapStore.class, EffectiveCognitiveDefaults.class);
            ctor.setAccessible(true);
            return ctor.newInstance(memStore, mindMapStore, registry);
        } catch (Exception e) {
            throw new RuntimeException("Cannot create RecurringThoughtPhase", e);
        }
    }
}
