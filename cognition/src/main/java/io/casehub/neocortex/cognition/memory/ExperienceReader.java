package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;

import java.time.Duration;

/**
 * Something that reads an agent's experience memories, described by how far back it reads. Memory
 * hygiene retires an experience only when no reader registered with it can still read it: older than
 * every reader's {@link #window}, outside every reader's {@link #newest} count, and not
 * {@link #stillNeeds needed} by any reader for another reason (a cursor not yet past it, a pending
 * graduation it is evidence for). A reader that only searches by similarity over whatever is kept
 * declares nothing and does not hold memories back.
 */
public interface ExperienceReader {

    /** For the record: which component this is. */
    String name();

    /** How far back by age this reader reads the agent's experiences; zero when it reads no time window. */
    default Duration window(String agentId, String tenantId) {
        return Duration.ZERO;
    }

    /** How many of the agent's most recent experiences this reader reads; zero when none. */
    default int newest() {
        return 0;
    }

    /** Whether this reader may still read {@code memory} whatever its age (not yet read, pending evidence). */
    default boolean stillNeeds(Memory memory, String tenantId) {
        return false;
    }

    /**
     * {@link #stillNeeds} for one hygiene pass over {@code tenantId}: readers whose test reads saved
     * progress load it once here.
     */
    default java.util.function.Predicate<Memory> needsForPass(String tenantId) {
        return m -> stillNeeds(m, tenantId);
    }
}
