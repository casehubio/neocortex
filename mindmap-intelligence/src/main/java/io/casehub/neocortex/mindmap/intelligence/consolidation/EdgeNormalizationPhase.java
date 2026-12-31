package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@ApplicationScoped
@Priority(165)
public class EdgeNormalizationPhase implements ConsolidationPhase {

    private static final Logger LOG = Logger.getLogger(
            EdgeNormalizationPhase.class.getName());

    static final Set<String> SYMMETRIC_EDGE_TYPES = Set.of(
            "married-to", "affair-with", "sibling-of"
    );

    static final Map<String, String> TYPE_NORMALIZATION = Map.of(
            "depicts-concept", "embodies",
            "causes-to", "resulted-in",
            "pursued", "pursues",
            "depicts", "embodies",
            "conflicts-with", "opposes",
            "enabled-by", "enables",
            "exemplified-by", "exemplifies",
            "practiced", "embodies"
    );

    private final MindMapStore store;

    @Inject
    public EdgeNormalizationPhase(MindMapStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return "edge-normalization";
    }

    @Override
    public ConsolidationCapability capability() {
        return ConsolidationCapability.empty();
    }

    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        runWithOutcome(tenantId, subgraphPriority);
    }

    @Override
    public PhaseOutcome runWithOutcome(String tenantId, List<String> subgraphPriority) {
        PhaseOutcome outcome = PhaseOutcome.ZERO;
        for (String sgId : orderedSubgraphs(tenantId, subgraphPriority)) {
            outcome = outcome.plus(normalizeSubgraph(sgId, tenantId));
        }
        return outcome;
    }

    private PhaseOutcome normalizeSubgraph(String sgId, String tenantId) {
        Set<MindMapEdge> edges = collectAllEdges(sgId, tenantId);
        int retyped = normalizeEdgeTypes(edges, tenantId);
        edges = collectAllEdges(sgId, tenantId);
        int inverted = fixInvertedParentOf(edges, tenantId);
        edges = collectAllEdges(sgId, tenantId);
        int deduped = deduplicateEdges(edges, tenantId);
        return new PhaseOutcome(0, 0, retyped + inverted, 0, deduped);
    }

    private int normalizeEdgeTypes(Set<MindMapEdge> edges, String tenantId) {
        int retyped = 0;
        for (MindMapEdge edge : edges) {
            String canonical = TYPE_NORMALIZATION.get(edge.edgeType());
            if (canonical != null) {
                store.removeEdge(edge.id(), tenantId);
                store.addEdge(EdgeInput.of(edge.sourceNodeId(), edge.targetNodeId(), canonical)
                        .withConfidence(edge.confidence())
                        .withProvenance(edge.provenance()), tenantId);
                retyped++;
            }
        }
        return retyped;
    }

    private int fixInvertedParentOf(Set<MindMapEdge> edges, String tenantId) {
        int fixed = 0;
        for (MindMapEdge edge : edges) {
            if (!"parent-of".equals(edge.edgeType())) continue;
            MindMapNode target = store.getNode(edge.targetNodeId(), tenantId);
            if (target == null) continue;
            String name = target.name().toLowerCase();
            if (name.contains("mother") || name.contains("father") || name.contains("parent")) {
                store.removeEdge(edge.id(), tenantId);
                store.addEdge(EdgeInput.of(edge.targetNodeId(), edge.sourceNodeId(), "parent-of")
                        .withConfidence(edge.confidence())
                        .withProvenance(edge.provenance()), tenantId);
                fixed++;
            }
        }
        return fixed;
    }

    private int deduplicateEdges(Set<MindMapEdge> edges, String tenantId) {
        int removed = 0;
        Set<String> seen = new HashSet<>();
        for (MindMapEdge edge : edges) {
            String key = edgeDeduplicationKey(edge);
            if (!seen.add(key)) {
                store.removeEdge(edge.id(), tenantId);
                removed++;
            }
        }
        return removed;
    }

    private String edgeDeduplicationKey(MindMapEdge edge) {
        String src = edge.sourceNodeId();
        String tgt = edge.targetNodeId();
        String type = edge.edgeType();
        if (SYMMETRIC_EDGE_TYPES.contains(type)) {
            return (src.compareTo(tgt) < 0 ? src + "|" + tgt : tgt + "|" + src) + "|" + type;
        }
        return src + "|" + tgt + "|" + type;
    }

    Set<MindMapEdge> collectAllEdges(String subgraphId, String tenantId) {
        Map<String, MindMapEdge> edges = new LinkedHashMap<>();
        for (MindMapNode node : store.nodesIn(subgraphId, tenantId)) {
            for (MindMapEdge edge : store.neighbors(node.id(), tenantId)) {
                edges.putIfAbsent(edge.id(), edge);
            }
        }
        return new LinkedHashSet<>(edges.values());
    }

    private List<String> orderedSubgraphs(String tenantId, List<String> priority) {
        List<String> all = store.listSubgraphs(tenantId).stream()
                .map(MindMapSubgraph::id)
                .collect(Collectors.toCollection(ArrayList::new));
        List<String> ordered = new ArrayList<>();
        for (String sgId : priority) {
            if (all.remove(sgId)) ordered.add(sgId);
        }
        ordered.addAll(all);
        return ordered;
    }
}
