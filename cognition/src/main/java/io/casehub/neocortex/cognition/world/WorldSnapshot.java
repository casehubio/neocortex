package io.casehub.neocortex.cognition.world;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.snapshot.AgentSnapshot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * One save point for a whole simulated world of one tenant: every agent's {@link AgentSnapshot},
 * the content of every store and tracker that implements
 * {@link io.casehub.neocortex.cognitive.world.Snapshottable}, the core's counters and the clock
 * reading. Take it with {@link CognitiveWorld#capture()}, hand it back with
 * {@link CognitiveWorld#restore(WorldSnapshot)} to the same world or to one built afresh.
 *
 * <p><b>Shape.</b> {@link #components} maps a component name ({@code mindmap}, {@code memory},
 * {@code cbr}, {@code caps}, ...) to that component's snapshot as JSON, written by
 * {@link WorldJson}; the snapshot types are records in the API modules
 * ({@code MindMapStoreSnapshot}, {@code MemoryStoreSnapshot}, {@code CbrStoreSnapshot},
 * {@code CapsEngineSnapshot}) or in the tracker's class. Holding them as JSON keeps the save point
 * detached from every live component and readable by a newer world that adds components.
 * {@link #agents} are deep copies, ordered by agent id. {@link #notCaptured} names each component
 * the world was given that cannot save itself (durable backends: SQLite, JPA, Qdrant), with the
 * reason; the host backs those up itself, at the same moment.
 *
 * <p><b>Format.</b> {@link #formatVersion} is {@link #FORMAT_VERSION} for save points written by this
 * code; restoring one with a newer version is refused with a message naming both versions.
 */
public record WorldSnapshot(int formatVersion, String tenantId, Instant takenAt,
                            CoreCounters core,
                            List<AgentSnapshot> agents,
                            Map<String, JsonNode> components,
                            List<String> notCaptured) {

    /** The format this code writes and the newest it can restore. */
    public static final int FORMAT_VERSION = 1;

    public WorldSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(takenAt, "takenAt");
        Objects.requireNonNull(core, "core");
        if (formatVersion < 1) {
            throw new IllegalArgumentException("formatVersion must be at least 1, got " + formatVersion);
        }
        agents = List.copyOf(agents);
        var sorted = new TreeMap<String, JsonNode>();
        // Normalised through text, so a save point read back from JSON equals the one written
        // (a tree built from values holds longs where a parsed tree holds ints).
        components.forEach((k, v) -> sorted.put(k, WorldJson.normalised(v)));
        components = Collections.unmodifiableMap(sorted);
        notCaptured = List.copyOf(notCaptured);
    }

    /** The component states, as copies: changing what this returns does not change the save point. */
    @Override
    public Map<String, JsonNode> components() {
        var copy = new TreeMap<String, JsonNode>();
        components.forEach((k, v) -> copy.put(k, v.deepCopy()));
        return Collections.unmodifiableMap(copy);
    }

    /** The component's state as JSON, or null when the save point has none by that name. */
    public @Nullable JsonNode component(String name) {
        var node = components.get(name);
        return node != null ? node.deepCopy() : null;
    }

    /**
     * The core's own counters: how many ticks it has run (tick event references count from it)
     * and the position of its id source when that is a sequence.
     */
    public record CoreCounters(int ticks, @Nullable Long idPosition) {}
}
