package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.engagement.EngagementEvents;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.mood.AffectEvents;
import io.casehub.neocortex.memory.mood.MoodEvents;
import io.casehub.neocortex.memory.reflection.ReflectionEvents;
import io.casehub.neocortex.memory.relationship.RelationshipEvents;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeRef;
import io.casehub.neocortex.mindmap.OverlayRef;
import io.casehub.platform.api.identity.PrincipalId;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ApplicationScoped
public class CognitiveProfile {

    static final Set<MemoryDomain> DEFAULT_DOMAINS = Set.of(
            ExperienceEvents.DOMAIN,
            RelationshipEvents.DOMAIN,
            ReflectionEvents.DOMAIN,
            MoodEvents.DOMAIN,
            EngagementEvents.DOMAIN,
            AffectEvents.DOMAIN
                                                           );

    private final MindMapStore         mindMapStore;
    private final CaseMemoryStore      memoryStore;
    private final PerspectivalResolver perspectivalResolver;

    @Inject
    public CognitiveProfile(Instance<MindMapStore> mindMapStore,
                            Instance<CaseMemoryStore> memoryStore) {
        this.mindMapStore         = mindMapStore != null && mindMapStore.isResolvable() ? mindMapStore.get() : null;
        this.memoryStore          = memoryStore != null && memoryStore.isResolvable() ? memoryStore.get() : null;
        this.perspectivalResolver = this.mindMapStore != null
                                    ? new PerspectivalResolver(this.mindMapStore) : null;
    }

    public CognitiveProfile(MindMapStore mindMapStore, CaseMemoryStore memoryStore) {
        this.mindMapStore         = mindMapStore;
        this.memoryStore          = memoryStore;
        this.perspectivalResolver = mindMapStore != null
                                    ? new PerspectivalResolver(mindMapStore) : null;
    }

    public Optional<EntityKnowledge> resolve(CognitiveProfileQuery query) {
        if (mindMapStore == null) {
            return Optional.empty();
        }

        MindMapNode node = resolveNode(query);
        if (node == null) {
            return Optional.empty();
        }

        // Isolation between agents: an agent is told only about nodes it owns, nodes shared with it and
        // nodes the host marked public. A node with no owner is nobody's (AgentVisibility). Without a
        // perspective the caller is a tenant-level reader and sees the node as stored.
        String viewer = viewerAgentId(query.asSeenBy());
        if (viewer != null && !NodeOwnership.visibleTo(node, viewer)) {
            return Optional.empty();
        }

        PrincipalId asSeenBy = query.asSeenBy();
        if (asSeenBy != null && perspectivalResolver != null) {
            List<MindMapNode> resolved = perspectivalResolver.resolve(
                    List.of(node), asSeenBy, query.tenantId());
            node = resolved.getFirst();
        }

        List<String> entityIds      = new java.util.ArrayList<>(collectEntityIds(node));
        Set<NodeRef> unresolvedRefs = collectUnresolvedRefs(node);

        List<MindMapEdge> edges = query.includeEdges()
                                  ? new java.util.ArrayList<>(mindMapStore.neighbors(node.id(), query.tenantId()))
                                  : new java.util.ArrayList<>();

        if (viewer != null) {
            String resolvedId = node.id();
            edges.removeIf(e -> !otherEndVisible(e, resolvedId, viewer, query.tenantId()));
        }

        List<String> personaNodeIds = new java.util.ArrayList<>();
        for (MindMapEdge edge : mindMapStore.neighbors(node.id(), query.tenantId())) {
            if ("persona-of".equals(edge.edgeType()) && edge.targetNodeId().equals(node.id())) {
                String personaId = edge.sourceNodeId();
                if (viewer != null && !nodeVisible(personaId, viewer, query.tenantId())) {
                    continue;
                }
                if (!entityIds.contains(personaId)) {
                    entityIds.add(personaId);
                }
                personaNodeIds.add(personaId);
            }
        }

        if (query.includeEdges()) {
            for (String personaId : personaNodeIds) {
                for (MindMapEdge personaEdge : mindMapStore.neighbors(personaId, query.tenantId())) {
                    if (!"persona-of".equals(personaEdge.edgeType())
                        && (viewer == null || otherEndVisible(personaEdge, personaId, viewer, query.tenantId()))) {
                        edges.add(personaEdge);
                    }
                }
            }
        }

        Set<MemoryDomain> domains = query.domains().isEmpty()
                                    ? DEFAULT_DOMAINS : query.domains();

        Map<MemoryDomain, List<Memory>> memories = queryMemories(entityIds, domains, query, null);

        AffectTrajectory trajectory = computeTrajectory(entityIds, memories, query, null);

        return Optional.of(new EntityKnowledge(node, edges, memories, trajectory, unresolvedRefs, query.tenantId(), asSeenBy));
    }

    /**
     * How each of {@code agents} sees an entity, from each agent's <b>own</b> overlay and records. This reads
     * every listed agent's private view: it is for a tenant-level reader (a diagnostic, a director), never
     * for building one agent's prompt. For that use {@link #compare(CognitiveProfileQuery, Set, PrincipalId)}.
     */
    public Map<PrincipalId, EntityKnowledge> compare(
            CognitiveProfileQuery query, Set<PrincipalId> agents) {
        return compare(query, agents, null);
    }

    /**
     * As {@link #compare(CognitiveProfileQuery, Set)}, restricted to what {@code viewer} may see. Another
     * agent's overlay is used only when it is shared with the viewer or marked public, and another agent's
     * memories and affect records only when shared with the viewer or marked public; the viewer's own
     * entry uses its own records. With nothing visible the other agents all get the shared node and no
     * records, so the comparison shows no difference between them.
     */
    public Map<PrincipalId, EntityKnowledge> compare(
            CognitiveProfileQuery query, Set<PrincipalId> agents, PrincipalId viewer) {
        if (mindMapStore == null || agents.isEmpty()) {
            return Map.of();
        }

        String viewerId = viewerAgentId(viewer);
        MindMapNode sharedNode = resolveNode(query, viewerId);
        if (sharedNode == null) {
            return Map.of();
        }
        if (viewerId != null && !NodeOwnership.visibleTo(sharedNode, viewerId)) {
            return Map.of();
        }

        // Read observer by observer: one observer's volume of overlays cannot hide another's.
        List<MindMapNode> allOverlays = new java.util.ArrayList<>();
        if (perspectivalResolver != null) {
            for (PrincipalId agent : agents) {
                allOverlays.addAll(perspectivalResolver.loadOverlaysOf(
                        query.tenantId(), PerspectivalResolver.observerKey(agent)));
            }
        }

        Map<String, MindMapNode> overlaysByAgent = new HashMap<>();
        for (MindMapNode overlay : allOverlays) {
            String agentId = OverlayRef.observerOf(overlay);
            if (agentId != null && viewerId != null && !agentId.equals(viewerId)
                && !NodeOwnership.isPublic(overlay)
                && !overlay.sharedWith().contains(io.casehub.neocortex.cognitive.AgentVisibility.principalOf(viewerId))) {
                continue;
            }
            if (agentId != null) {
                OverlayRef.sharedNodeId(overlay).ifPresent(sid -> {
                    if (sid.equals(sharedNode.id())) {
                        overlaysByAgent.put(agentId, overlay);
                    }
                });
            }
        }

        Set<MemoryDomain> domains = query.domains().isEmpty()
                                    ? DEFAULT_DOMAINS : query.domains();

        Map<PrincipalId, EntityKnowledge> result = new LinkedHashMap<>();
        for (PrincipalId agent : agents) {
            String observerKey = PerspectivalResolver.observerKey(agent);
            MindMapNode agentNode = overlaysByAgent.containsKey(observerKey)
                                    ? PerspectivalMerge.merge(sharedNode, overlaysByAgent.get(observerKey))
                                    : sharedNode;

            List<String> entityIds      = collectEntityIds(agentNode);
            Set<NodeRef> unresolvedRefs = collectUnresolvedRefs(agentNode);

            List<MindMapEdge> edges = query.includeEdges()
                                      ? mindMapStore.neighbors(agentNode.id(), query.tenantId())
                                      : List.of();

            CognitiveProfileQuery           agentQuery = query.withAsSeenBy(agent);
            // With a viewer, only records the viewer itself may see count toward another agent's entry.
            String                          alsoVisibleTo = viewerId != null && !agent.equals(viewer) ? viewerId : null;
            Map<MemoryDomain, List<Memory>> memories   = queryMemories(entityIds, domains, agentQuery, alsoVisibleTo);
            AffectTrajectory                trajectory = computeTrajectory(entityIds, memories, agentQuery, alsoVisibleTo);

            result.put(agent, new EntityKnowledge(
                    agentNode, edges, memories, trajectory, unresolvedRefs,
                    query.tenantId(), agent));
        }
        return result;
    }


    /** The bare agent id when the perspective is an agent's, else null (no agent rule applies). */
    private static String viewerAgentId(PrincipalId principal) {
        if (principal == null) return null;
        String value = principal.value();
        return value.startsWith("agent:") ? value.substring("agent:".length()) : null;
    }

    private boolean nodeVisible(String nodeId, String viewer, String tenantId) {
        try {
            MindMapNode n = mindMapStore.getNode(nodeId, tenantId);
            return n != null && NodeOwnership.visibleTo(n, viewer);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean otherEndVisible(MindMapEdge edge, String thisNodeId, String viewer, String tenantId) {
        String other = edge.sourceNodeId().equals(thisNodeId) ? edge.targetNodeId() : edge.sourceNodeId();
        return nodeVisible(other, viewer, tenantId);
    }

    /**
     * The store's own rule lets a record with no owner through to every caller. For an agent's view a
     * memory counts only when the agent owns it, it is shared with the agent, or it carries the public
     * marker; {@code alsoVisibleTo} narrows it further to what a second agent may see as well.
     */
    private static List<Memory> visibleMemories(List<Memory> memories, PrincipalId asSeenBy, String alsoVisibleTo) {
        String viewer = viewerAgentId(asSeenBy);
        if (viewer == null) return memories;
        return memories.stream()
                       .filter(m -> memoryVisible(m, viewer))
                       .filter(m -> alsoVisibleTo == null || memoryVisible(m, alsoVisibleTo))
                       .toList();
    }

    private static boolean memoryVisible(Memory m, String agentId) {
        return io.casehub.neocortex.cognitive.AgentVisibility.memoryVisibleTo(
                agentId, m.principalId() != null ? m.principalId().value() : null, m.sharedWith(), m.attributes());
    }

    private MindMapNode resolveNode(CognitiveProfileQuery query) {
        return resolveNode(query, viewerAgentId(query.asSeenBy()));
    }

    /**
     * Resolves the queried node. With a viewer, a name is resolved among the nodes that agent may see
     * (its own before a public one): two agents may each hold a node of the same name, and the store's
     * own name lookup would return whichever was stored first.
     */
    private MindMapNode resolveNode(CognitiveProfileQuery query, String viewer) {
        try {
            if (query.nodeId() != null) {
                return mindMapStore.getNode(query.nodeId(), query.tenantId());
            }
            MindMapStore lookup = viewer != null
                    ? io.casehub.neocortex.mindmap.AgentScopedMindMapStore.forAgent(mindMapStore, viewer)
                    : mindMapStore;
            return lookup.resolveNode(query.entityName(), query.subgraphId(), query.tenantId());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private List<String> collectEntityIds(MindMapNode node) {
        Set<String> ids = new LinkedHashSet<>();
        ids.add(node.id());
        ids.add(node.name());
        for (NodeRef ref : node.refs()) {
            if ("memory".equals(ref.scheme())) {
                ids.add(ref.id());
            }
        }
        return List.copyOf(ids);
    }

    private Set<NodeRef> collectUnresolvedRefs(MindMapNode node) {
        Set<NodeRef> unresolved = new LinkedHashSet<>();
        for (NodeRef ref : node.refs()) {
            if (!"memory".equals(ref.scheme())) {
                unresolved.add(ref);
            }
        }
        return unresolved;
    }

    private Map<MemoryDomain, List<Memory>> queryMemories(
            List<String> entityIds, Set<MemoryDomain> domains,
            CognitiveProfileQuery query, String alsoVisibleTo) {
        if (memoryStore == null) {
            return Map.of();
        }
        Map<MemoryDomain, List<Memory>> result = new LinkedHashMap<>();
        for (MemoryDomain domain : domains) {
            var memQuery = MemoryQuery.forSubjects(
                                              entityIds.stream().map(id -> io.casehub.neocortex.memory.Subject.of("unknown", id)).toList(),
                                              domain, query.tenantId())
                                      .withLimit(query.memoryLimit())
                                      .withOrder(MemoryOrder.CHRONOLOGICAL);

            if (query.asSeenBy() != null) {
                memQuery = memQuery.withCallerPrincipalId(query.asSeenBy());
            }

            List<Memory> memories = visibleMemories(memoryStore.query(memQuery), query.asSeenBy(), alsoVisibleTo);
            if (!memories.isEmpty()) {
                result.put(domain, memories);
            }
        }
        return result;
    }

    private AffectTrajectory computeTrajectory(
            List<String> entityIds,
            Map<MemoryDomain, List<Memory>> memories,
            CognitiveProfileQuery query, String alsoVisibleTo) {
        if (memoryStore == null) {
            return null;
        }

        List<Memory> affectMemories = memories.get(AffectEvents.DOMAIN);
        if (affectMemories == null) {
            var memQuery = MemoryQuery.forSubjects(
                                              entityIds.stream().map(id -> io.casehub.neocortex.memory.Subject.of("unknown", id)).toList(),
                                              AffectEvents.DOMAIN, query.tenantId())
                                      .withLimit(query.memoryLimit())
                                      .withOrder(MemoryOrder.CHRONOLOGICAL);

            if (query.asSeenBy() != null) {
                memQuery = memQuery.withCallerPrincipalId(query.asSeenBy());
            }

            affectMemories = visibleMemories(memoryStore.query(memQuery), query.asSeenBy(), alsoVisibleTo);
        }

        if (affectMemories.isEmpty()) {
            return null;
        }
        return AffectTrajectoryAnalyzer.analyze(affectMemories);
    }
}
