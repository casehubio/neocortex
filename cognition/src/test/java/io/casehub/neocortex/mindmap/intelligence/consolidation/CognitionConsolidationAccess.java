package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;

/** Reaches the package-private constructor so experience consolidation can run in cognition tests without CDI. */
public final class CognitionConsolidationAccess {

    private CognitionConsolidationAccess() {}

    /** Default scorer and classifier, threshold 0.3, up to 50 graduations a pass, corroboration 2. */
    public static ExperienceConsolidationPhase experienceConsolidation(CaseMemoryStore memory, MindMapStore mindMap) {
        return new ExperienceConsolidationPhase(memory, mindMap, new DefaultGraduationScorer(2),
                                                new DefaultGraduationClassifier(), 0.3, 50, 2);
    }

    /** The drive-description phase over a store only (no profile, no domain activation, no mental models). */
    public static DriveDescriptionGenerationPhase driveDescription(MindMapStore mindMap) {
        return new DriveDescriptionGenerationPhase(mindMap);
    }
}
