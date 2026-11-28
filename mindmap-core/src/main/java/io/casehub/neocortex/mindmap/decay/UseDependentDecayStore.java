package io.casehub.neocortex.mindmap.decay;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.AbstractForwardingMindMapStore;
import io.casehub.neocortex.mindmap.EdgeTypeDefinition;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeRef;
import io.casehub.neocortex.mindmap.ValidationTier;
import io.casehub.platform.api.identity.PrincipalId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-side confidence decay with use-dependent forgetting ({@link UseDependentConfidenceDecay}).
 *
 * <p>Used by both the CDI decorator ({@code ConfidenceDecayCdiDecorator} in mindmap) and the
 * plain {@code ConfidenceDecayDecorator} for non-CDI compositions, so both forget the same way.
 * The earlier plain decorator measured age from {@code decayReference} alone with one half-life
 * for every node, so re-observation and retrieval never refreshed a node and goal dormancy was a
 * function of age. Edges keep their per-type half-lives ({@link EdgeTypeDefinition#defaultDecayHalfLifeDays()}).
 */
public class UseDependentDecayStore extends AbstractForwardingMindMapStore {

    private final UseDependentConfidenceDecay decay;

    public UseDependentDecayStore(MindMapStore delegate, UseDependentConfidenceDecay decay) {
        super(delegate);
        this.decay = decay;
    }

    @Override
    public MindMapNode getNode(String nodeId, String tenantId) {
        MindMapNode node = delegate().getNode(nodeId, tenantId);
        return node == null ? null : decayed(node);
    }

    @Override
    public MindMapNode resolveNode(String nameOrAlias, String subgraphId, String tenantId) {
        MindMapNode node = delegate().resolveNode(nameOrAlias, subgraphId, tenantId);
        return node == null ? null : decayed(node);
    }

    @Override
    public List<MindMapNode> nodesIn(String subgraphId, String tenantId) {
        return delegate().nodesIn(subgraphId, tenantId).stream().map(this::decayed).toList();
    }

    @Override
    public List<MindMapNode> search(MindMapQuery query) {
        List<MindMapNode> results = delegate().search(query).stream()
                                              .map(this::decayed)
                                              .collect(Collectors.toCollection(ArrayList::new));
        if (query.minConfidence() != null) {
            results.removeIf(n -> n.confidence().value() < query.minConfidence());
        }
        return results;
    }

    @Override
    public MindMapEdge getEdge(String edgeId, String tenantId) {
        MindMapEdge edge = delegate().getEdge(edgeId, tenantId);
        return edge == null ? null : decayed(edge);
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String tenantId) {
        return neighbors(nodeId, tenantId, (PrincipalId) null);
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String tenantId, PrincipalId callerPrincipal) {
        return delegate().neighbors(nodeId, tenantId, callerPrincipal).stream().map(this::decayed).toList();
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String edgeType, String tenantId) {
        return neighbors(nodeId, edgeType, tenantId, (PrincipalId) null);
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String edgeType, String tenantId, PrincipalId callerPrincipal) {
        return delegate().neighbors(nodeId, edgeType, tenantId, callerPrincipal).stream().map(this::decayed).toList();
    }

    @Override
    public List<MindMapEdge> bridgeEdges(String subgraphId, String tenantId) {
        return bridgeEdges(subgraphId, tenantId, (PrincipalId) null);
    }

    @Override
    public List<MindMapEdge> bridgeEdges(String subgraphId, String tenantId, PrincipalId callerPrincipal) {
        return delegate().bridgeEdges(subgraphId, tenantId, callerPrincipal).stream().map(this::decayed).toList();
    }

    private MindMapNode decayed(MindMapNode node) {
        Confidence c = node.confidence();
        if (c == null) {return node;}
        double value = decay.decay(c, node.properties());
        return value == c.value() ? node : new DecayedNode(node, c.withValue(value));
    }

    private MindMapEdge decayed(MindMapEdge edge) {
        Confidence c = edge.confidence();
        if (c == null) {return edge;}
        double value = decay.decay(c, edge.properties(), halfLifeFor(edge.edgeType()));
        return value == c.value() ? edge : new DecayedEdge(edge, c.withValue(value));
    }

    private double halfLifeFor(String edgeType) {
        for (EdgeTypeDefinition def : delegate().registeredEdgeTypes()) {
            if (def.defaultDecayHalfLifeDays() != null
                && (def.canonical().equals(edgeType) || def.aliases().contains(edgeType))) {
                return def.defaultDecayHalfLifeDays();
            }
        }
        return decay.baseHalfLifeDays();
    }

    private record DecayedNode(MindMapNode delegate, Confidence decayedConfidence) implements MindMapNode {
        @Override public String id()                           {return delegate.id();}
        @Override public String name()                         {return delegate.name();}
        @Override public String subgraphId()                   {return delegate.subgraphId();}
        @Override public String subgraphType()                 {return delegate.subgraphType();}
        @Override public Confidence confidence()               {return decayedConfidence;}
        @Override public String provenance()                   {return delegate.provenance();}
        @Override public Instant createdAt()                   {return delegate.createdAt();}
        @Override public Instant updatedAt()                   {return delegate.updatedAt();}
        @Override public Instant validFrom()                   {return delegate.validFrom();}
        @Override public Instant validUntil()                  {return delegate.validUntil();}
        @Override public Set<String> traits()                  {return delegate.traits();}
        @Override public Set<NodeRef> refs()                   {return delegate.refs();}
        @Override public Double pleasure()                     {return delegate.pleasure();}
        @Override public Double arousal()                      {return delegate.arousal();}
        @Override public Double dominance()                    {return delegate.dominance();}
        @Override public Optional<String> property(String key) {return delegate.property(key);}
        @Override public Map<String, String> properties()      {return delegate.properties();}
        @Override public PrincipalId principalId()             {return delegate.principalId();}
        @Override public Set<String> sharedWith()              {return delegate.sharedWith();}
    }

    private record DecayedEdge(MindMapEdge delegate, Confidence decayedConfidence) implements MindMapEdge {
        @Override public String id()                           {return delegate.id();}
        @Override public String sourceNodeId()                 {return delegate.sourceNodeId();}
        @Override public String targetNodeId()                 {return delegate.targetNodeId();}
        @Override public String edgeType()                     {return delegate.edgeType();}
        @Override public ValidationTier tier()                 {return delegate.tier();}
        @Override public Confidence confidence()               {return decayedConfidence;}
        @Override public String provenance()                   {return delegate.provenance();}
        @Override public Instant createdAt()                   {return delegate.createdAt();}
        @Override public Instant updatedAt()                   {return delegate.updatedAt();}
        @Override public Instant validFrom()                   {return delegate.validFrom();}
        @Override public Instant validUntil()                  {return delegate.validUntil();}
        @Override public Double pleasure()                     {return delegate.pleasure();}
        @Override public Double arousal()                      {return delegate.arousal();}
        @Override public Double dominance()                    {return delegate.dominance();}
        @Override public Optional<String> property(String key) {return delegate.property(key);}
        @Override public Map<String, String> properties()      {return delegate.properties();}
    }
}
