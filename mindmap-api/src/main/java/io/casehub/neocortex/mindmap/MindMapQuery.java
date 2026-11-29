package io.casehub.neocortex.mindmap;

import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.platform.api.identity.PrincipalId;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record MindMapQuery(
        String tenantId,
        String subgraphId,
        String type,
        String text,
        String edgeType,
        Set<String> traits,
        Double minConfidence,
        ConfidenceOrigin confidenceOrigin,
        boolean includeSuperseded,
        Instant validAfter, Instant validBefore, Instant updatedAfter, int limit,
        PrincipalId callerPrincipal,
        Map<String, String> propertyFilters,
        Set<String> requiredProperties
) {

    public MindMapQuery {
        Objects.requireNonNull(tenantId, "tenantId");
        if (limit <= 0) {throw new IllegalArgumentException("limit must be positive");}
        traits             = traits == null ? null : Set.copyOf(traits);
        propertyFilters    = propertyFilters == null ? null : Map.copyOf(propertyFilters);
        requiredProperties = requiredProperties == null ? null : Set.copyOf(requiredProperties);
    }

    public static MindMapQuery of(String tenantId, int limit) {
        return new MindMapQuery(tenantId, null, null, null, null, null,
                                null, null, false, null, null, null, limit, null, null, null);
    }

    public MindMapQuery withSubgraphId(String subgraphId) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withType(String type) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withText(String text) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withEdgeType(String edgeType) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withTraits(Set<String> traits) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withMinConfidence(Double minConfidence) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withConfidenceOrigin(ConfidenceOrigin confidenceOrigin) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withIncludeSuperseded(boolean includeSuperseded) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withValidAfter(Instant validAfter) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withValidBefore(Instant validBefore) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withUpdatedAfter(Instant updatedAfter) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withCallerPrincipal(PrincipalId callerPrincipal) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withPropertyFilter(String key, String value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        var filters = propertyFilters == null ? new java.util.LinkedHashMap<String, String>() : new java.util.LinkedHashMap<>(propertyFilters);
        filters.put(key, value);
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, filters, requiredProperties);
    }

    public MindMapQuery withPropertyFilters(Map<String, String> propertyFilters) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }

    public MindMapQuery withRequiredProperty(String key) {
        Objects.requireNonNull(key, "key");
        var keys = requiredProperties == null ? new java.util.LinkedHashSet<String>() : new java.util.LinkedHashSet<>(requiredProperties);
        keys.add(key);
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, keys);
    }

    public MindMapQuery withRequiredProperties(Set<String> requiredProperties) {
        return new MindMapQuery(tenantId, subgraphId, type, text, edgeType, traits,
                                minConfidence, confidenceOrigin, includeSuperseded,
                                validAfter, validBefore, updatedAfter, limit, callerPrincipal, propertyFilters, requiredProperties);
    }
}
