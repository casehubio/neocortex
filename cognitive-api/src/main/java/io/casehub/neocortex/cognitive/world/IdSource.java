package io.casehub.neocortex.cognitive.world;

import java.util.UUID;

/**
 * Where a store or pipeline component takes the ids it gives to what it creates.
 *
 * <p>Every component that mints ids on the simulation path (the in-memory stores, the core's
 * engagement turn ids, consolidation intents) takes one. Without one it keeps its production
 * behaviour: random UUIDs, or {@code MonotonicId} for memory ids. A host that wants a run to be
 * replayable exactly gives each component a {@link SequenceIdSource}; the ids it then hands out
 * depend only on how many it has handed out before, and the position is part of a world save
 * point.
 */
@FunctionalInterface
public interface IdSource {

    /** The next id. Never null; never repeats within one source. */
    String next();

    /** Random UUIDs: the production default of the stores that mint UUID ids. */
    static IdSource randomUuid() {
        return () -> UUID.randomUUID().toString();
    }

    /** A deterministic sequence {@code prefix-000000000001}, {@code prefix-000000000002}, ... */
    static SequenceIdSource sequence(String prefix) {
        return new SequenceIdSource(prefix);
    }

    /** The position of {@code source} if it is a sequence, else null (a random source has none). */
    static Long positionOf(IdSource source) {
        return source instanceof SequenceIdSource s ? s.position() : null;
    }

    /** Moves {@code source} to {@code position} if it is a sequence and a position was saved. */
    static void seek(IdSource source, Long position) {
        if (position != null && source instanceof SequenceIdSource s) {
            s.seek(position);
        }
    }

    /**
     * As {@link #seek(IdSource, Long)}, but never to before an id that is still in use: a store
     * restoring one tenant moves its sequence to the saved position or past the highest id the
     * store's other tenants still hold, whichever is later, so no id is handed out twice. With
     * one tenant per store (a simulated world) this is exactly the saved position.
     */
    static void seek(IdSource source, Long position, Iterable<String> idsStillHeld) {
        if (position == null || !(source instanceof SequenceIdSource s)) {return;}
        long floor = position;
        for (String id : idsStillHeld) {floor = Math.max(floor, s.sequenceNumber(id));}
        s.seek(floor);
    }
}
