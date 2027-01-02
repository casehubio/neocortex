package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.memory.NarrativeClassification;
import io.casehub.neocortex.cognition.memory.NarrativeClassifier;
import io.casehub.neocortex.memory.Memory;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@DefaultBean
@ApplicationScoped
public class DefaultNarrativeClassifier implements NarrativeClassifier {

    @Override
    public NarrativeClassification classify(Memory memory, List<Memory> context) {
        return NarrativeClassification.EMPTY;
    }
}
