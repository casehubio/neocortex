package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ExperienceConsolidationPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalRecognitionPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.SubThoughtConsolidationPhase;

import java.time.Duration;
import java.util.Objects;
import java.util.function.BiFunction;

/** The readers of experience memories in the pipeline, by how far back each reads. */
public final class ExperienceReaders {

    private ExperienceReaders() {}

    /** A reader of the agent's {@code n} most recent experiences. */
    public static ExperienceReader newest(String name, int n) {
        Objects.requireNonNull(name, "name");
        return new ExperienceReader() {
            @Override public String name() {return name;}
            @Override public int newest() {return Math.max(0, n);}
        };
    }

    /** A reader of the agent's experiences within {@code window} of now. */
    public static ExperienceReader window(String name, Duration window) {
        return window(name, (agentId, tenantId) -> window);
    }

    /** A reader whose window depends on the agent (a derived, personality-dependent window). */
    public static ExperienceReader window(String name, BiFunction<String, String, Duration> window) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(window, "window");
        return new ExperienceReader() {
            @Override public String name() {return name;}
            @Override public Duration window(String agentId, String tenantId) {
                var w = window.apply(agentId, tenantId);
                return w == null || w.isNegative() ? Duration.ZERO : w;
            }
        };
    }

    /**
     * Experience consolidation (graduation into the knowledge graph): needs every experience it has
     * not read yet, every pending one, and every one that is corroborating evidence for a pending one
     * ({@link ExperienceConsolidationPhase.Progress#stillNeeds}). Before its first pass it needs all of
     * them, so nothing is retired from an agent whose experiences are never consolidated.
     */
    public static ExperienceReader graduation(MindMapStore store) {
        Objects.requireNonNull(store, "store");
        return new ExperienceReader() {
            @Override public String name() {return "experience-consolidation";}
            @Override public boolean stillNeeds(Memory memory, String tenantId) {
                return ExperienceConsolidationPhase.progress(store, tenantId).stillNeeds(memory);
            }
            @Override public java.util.function.Predicate<Memory> needsForPass(String tenantId) {
                return ExperienceConsolidationPhase.progress(store, tenantId)::stillNeeds;
            }
        };
    }

    /** Sub-thought consolidation: needs every experience beyond its cursor. */
    public static ExperienceReader subThoughtConsolidation(MindMapStore store) {
        return cursorReader("sub-thought-consolidation", tenantId -> SubThoughtConsolidationPhase.cursor(store, tenantId));
    }

    /** Goal recognition: needs every experience beyond its cursor. */
    public static ExperienceReader goalRecognition(MindMapStore store) {
        return cursorReader("goal-recognition", tenantId -> GoalRecognitionPhase.cursor(store, tenantId));
    }

    private static ExperienceReader cursorReader(String name, java.util.function.Function<String, String> cursor) {
        return new ExperienceReader() {
            @Override public String name() {return name;}
            @Override public boolean stillNeeds(Memory memory, String tenantId) {
                return needsForPass(tenantId).test(memory);
            }
            @Override public java.util.function.Predicate<Memory> needsForPass(String tenantId) {
                String c = cursor.apply(tenantId);
                return m -> c == null || m.memoryId().compareTo(c) > 0;
            }
        };
    }
}
