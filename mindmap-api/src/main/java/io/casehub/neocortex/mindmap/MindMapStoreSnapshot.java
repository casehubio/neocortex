package io.casehub.neocortex.mindmap;

import io.casehub.neocortex.cognitive.Confidence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a MindMap store holds for one tenant, as plain values: the save-point form of a store
 * (see {@code io.casehub.neocortex.cognitive.world.Snapshottable}). Backend-neutral: any store can
 * write and read it. Lists are ordered by id, sets are sorted lists, maps are sorted by key, so
 * two stores with the same content give equal snapshots.
 *
 * <p>It holds superseded nodes and their supersession state, the tenant's aliases, the edge
 * types registered with the store (store-wide, not per tenant) and the position of the store's
 * id sequence when it uses one.
 *
 * @param idPosition how many ids the store's {@code SequenceIdSource} had handed out, or null when
 *                   the store mints random ids
 */
public record MindMapStoreSnapshot(String tenantId, Long idPosition,
                                   List<Subgraph> subgraphs, List<Node> nodes, List<Edge> edges,
                                   Map<String, String> aliases, List<EdgeType> edgeTypes) {

    public MindMapStoreSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        subgraphs = List.copyOf(subgraphs);
        nodes = List.copyOf(nodes);
        edges = List.copyOf(edges);
        aliases = sorted(aliases);
        edgeTypes = List.copyOf(edgeTypes);
    }

    /** An unmodifiable copy sorted by key (iteration order is part of the snapshot's stable form). */
    static <V> Map<String, V> sorted(Map<String, V> map) {
        return java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(Map.copyOf(map)));
    }

    public record Subgraph(String id, String name, String type, String rootNodeId, Instant createdAt) {}

    /**
     * @param principalId the owning principal in {@code PrincipalId.value()} form, or null
     * @param traits      sorted
     * @param refs        sorted by scheme, id, qualifier
     * @param sharedWith  sorted
     * @param properties  sorted by key
     */
    public record Node(String id, String name, String subgraphId, String subgraphType,
                       Confidence confidence, String provenance, Instant createdAt, Instant updatedAt,
                       Instant validFrom, Instant validUntil, List<String> traits, List<NodeRef> refs,
                       Double pleasure, Double arousal, Double dominance, Map<String, String> properties,
                       String principalId, List<String> sharedWith,
                       Instant supersededAt, String supersedingId, String supersessionReason, Instant reinstatedAt) {
        public Node {
            traits = List.copyOf(traits);
            refs = List.copyOf(refs);
            properties = sorted(properties);
            sharedWith = List.copyOf(sharedWith);
        }
    }

    public record Edge(String id, String sourceNodeId, String targetNodeId, String edgeType, ValidationTier tier,
                       Confidence confidence, String provenance, Instant createdAt, Instant updatedAt,
                       Instant validFrom, Instant validUntil, Double pleasure, Double arousal, Double dominance,
                       Map<String, String> properties) {
        public Edge {
            properties = sorted(properties);
        }
    }

    /** A registered edge type; {@code aliases} sorted. */
    public record EdgeType(String canonical, List<String> aliases, Double defaultDecayHalfLifeDays) {
        public EdgeType {
            aliases = List.copyOf(aliases);
        }
    }
}
