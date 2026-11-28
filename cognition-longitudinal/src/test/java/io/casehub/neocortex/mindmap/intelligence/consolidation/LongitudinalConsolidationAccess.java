package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;

/** Reaches the package-private constructors so consolidation phases can run without CDI. */
public final class LongitudinalConsolidationAccess {

    private LongitudinalConsolidationAccess() {}

    /** Default scorer and classifier, threshold 0.3, up to 50 graduations a pass, corroboration 2. */
    public static ExperienceConsolidationPhase experienceConsolidation(CaseMemoryStore memory, MindMapStore mindMap) {
        return new ExperienceConsolidationPhase(memory, mindMap, new DefaultGraduationScorer(2),
                                                new DefaultGraduationClassifier(), 0.3, 50, 2);
    }
}
