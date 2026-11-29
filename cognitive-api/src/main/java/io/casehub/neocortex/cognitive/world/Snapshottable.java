package io.casehub.neocortex.cognitive.world;

/**
 * A stateful part of a simulated world that can save and restore what it holds for one tenant.
 *
 * <p>Implemented by the in-memory stores ({@code InMemoryMindMapStore}, {@code InMemoryMemoryStore},
 * {@code InMemoryCbrRecordStore}, {@code InMemoryCapsEngine}) and by trackers that hold state
 * between ticks. A world save point is the snapshots of all of them plus every agent's
 * {@code AgentSnapshot}, taken at one moment.
 *
 * <p>Contract:
 * <ul>
 *   <li>{@link #snapshot(String)} returns plain values (records, strings, numbers, instants, enums,
 *       collections of those, and the API value types they already hold) with no structure
 *       shared with the live component: later changes to the component do not show in a
 *       snapshot already taken, and changes to a snapshot do not reach the component.</li>
 *   <li>Collections in the snapshot are in a stable order (by id or by key), so two
 *       components with the same content give equal snapshots.</li>
 *   <li>{@link #restore(Object)} replaces what the component holds for the snapshot's tenant
 *       with the snapshot's content; nothing is merged, other tenants are untouched. It
 *       validates before it changes anything, so a snapshot it rejects leaves the component
 *       as it was.</li>
 *   <li>Restoring into a newly built component and continuing behaves exactly as the component
 *       the snapshot was taken from would have, given the same clock and inputs. That includes
 *       the position of the component's {@link IdSource} when it is a {@link SequenceIdSource}.</li>
 * </ul>
 *
 * <p>Durable backends (SQLite, JPA, Qdrant) persist themselves and do not implement this; the host
 * backs up their database at the same moment it takes the save point.
 *
 * @param <S> the snapshot type; a record that Jackson can write and read
 */
public interface Snapshottable<S> {

    /** The snapshot type, for reading a saved snapshot back from JSON. */
    Class<S> snapshotType();

    /** What the component holds for {@code tenantId}, as plain values. */
    S snapshot(String tenantId);

    /** Replaces what the component holds for the snapshot's tenant with the snapshot's content. */
    void restore(S snapshot);
}
