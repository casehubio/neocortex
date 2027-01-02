package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;

import java.util.List;

// Provenance: published model — McAdams (1993, 2001, 2006) narrative identity taxonomy
@FunctionalInterface
public interface NarrativeClassifier {
    NarrativeClassification classify(Memory memory, List<Memory> context);
}
