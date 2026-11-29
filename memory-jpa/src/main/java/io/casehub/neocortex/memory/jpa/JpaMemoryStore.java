package io.casehub.neocortex.memory.jpa;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryPermissions;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryRetentionPolicy;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.StoreAllResult;
import io.casehub.neocortex.memory.Subject;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.casehub.platform.api.identity.PrincipalId;
import io.micrometer.core.annotation.Timed;
import io.quarkus.arc.Arc;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
public class JpaMemoryStore implements CaseMemoryStore {

    @Override
    public Set<MemoryCapability> capabilities() {
        return Set.of(
            MemoryCapability.CHRONOLOGICAL_ORDER,
            MemoryCapability.DOMAIN_SCOPED,
            MemoryCapability.CASE_SCOPED,
            MemoryCapability.SINCE_FILTER,
            MemoryCapability.BATCH_STORE,
            MemoryCapability.FULL_TEXT_SEARCH,
            MemoryCapability.ERASE_BY_ID,
            MemoryCapability.ERASE_ENTITY,
            MemoryCapability.ERASE_DOMAIN_CASE,
            MemoryCapability.CROSS_TENANT_ERASE,
            MemoryCapability.SCAN,
            MemoryCapability.DISCOVER_TENANTS,
            MemoryCapability.PURGE,
            MemoryCapability.UPDATE_TEXT,
            MemoryCapability.SUPERSESSION
        );
    }

    @Inject CurrentPrincipal principal;
    @Inject MemoryJpaConfig config;
    @Inject EntityManager em;
    @Inject ObjectMapper objectMapper;

    private boolean requestContextActive() {
        var c = Arc.container();
        return c == null || c.requestContext().isActive();
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "store"})
    @Override
    @Transactional(TxType.REQUIRED)
    public String store(MemoryInput input) {
        MemoryPermissions.assertTenant(input.tenantId(), principal, requestContextActive());

        MemoryEntry entry = new MemoryEntry();
        entry.memoryId   = io.casehub.neocortex.memory.MonotonicId.generate();
        entry.tenantId   = input.tenantId();
        entry.entityId   = input.subject().id();
        entry.domain     = input.domain().name();
        entry.caseId     = input.caseId();
        entry.text       = input.text();
        entry.attributes = serializeAttributes(input.attributes());
        entry.createdAt  = Instant.now();
        entry.confidence = input.confidence() != null ? input.confidence().value() : null;
        entry.pleasure   = input.pleasure();
        entry.arousal    = input.arousal();
        entry.dominance  = input.dominance();
        entry.subjectType = input.subject().type();
        entry.principalId = input.principalId() != null ? input.principalId().value() : null;
        entry.sharedWith  = serializeSharedWith(input.sharedWith());

        em.persist(entry);
        return entry.memoryId;
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "storeAll"})
    @Override
    @Transactional(TxType.REQUIRED)
    public StoreAllResult storeAll(List<MemoryInput> inputs) {
        if (inputs.isEmpty()) return StoreAllResult.empty();
        var entries = inputs.stream().map(input -> {
            MemoryPermissions.assertTenant(input.tenantId(), principal, requestContextActive());
            MemoryEntry e = new MemoryEntry();
            e.memoryId   = io.casehub.neocortex.memory.MonotonicId.generate();
            e.tenantId   = input.tenantId();
            e.entityId   = input.subject().id();
            e.domain     = input.domain().name();
            e.caseId     = input.caseId();
            e.text       = input.text();
            e.attributes = serializeAttributes(input.attributes());
            e.createdAt  = Instant.now();
            e.confidence = input.confidence() != null ? input.confidence().value() : null;
            e.pleasure   = input.pleasure();
            e.arousal    = input.arousal();
            e.dominance  = input.dominance();
            e.subjectType = input.subject().type();
            e.principalId = input.principalId() != null ? input.principalId().value() : null;
            e.sharedWith  = serializeSharedWith(input.sharedWith());
            return e;
        }).toList();
        entries.forEach(em::persist);
        return new StoreAllResult(entries.stream().map(e -> e.memoryId).toList(), List.of());
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "query"})
    @Override
    @Transactional(TxType.REQUIRED)
    public List<Memory> query(MemoryQuery query) {
        MemoryPermissions.assertTenant(query.tenantId(), principal, requestContextActive());

        if (config.fts().enabled()
                && query.order() == MemoryOrder.RELEVANCE
                && query.question() != null) {
            return queryFts(query);
        }
        return queryChronological(query);
    }

    private List<Memory> queryChronological(MemoryQuery query) {
        var jpql = new StringBuilder(
            "FROM MemoryEntry WHERE tenantId = :tenantId AND entityId IN (:entityIds) AND domain = :domain");
        if (!query.includeSuperseded()) jpql.append(" AND supersededAt IS NULL");
        if (query.caseId() != null) jpql.append(" AND caseId = :caseId");
        if (query.since()  != null) jpql.append(" AND createdAt >= :since");
        if (query.callerPrincipalId() != null) jpql.append(" AND (principalId IS NULL OR principalId = :callerPid OR sharedWith LIKE :sharedPattern)");
        jpql.append(" ORDER BY createdAt DESC");

        var jq = em.createQuery(jpql.toString(), MemoryEntry.class)
            .setParameter("tenantId",  query.tenantId())
            .setParameter("entityIds", query.subjects().stream().map(Subject::id).toList())
            .setParameter("domain",    query.domain().name())
            .setMaxResults(query.limit());

        if (query.caseId() != null) jq.setParameter("caseId", query.caseId());
        if (query.since()  != null) jq.setParameter("since",  query.since());
        if (query.callerPrincipalId() != null) {
            jq.setParameter("callerPid", query.callerPrincipalId().value());
            jq.setParameter("sharedPattern", "%\"" + query.callerPrincipalId().value() + "\"%");
        }

        return jq.getResultList().stream().map(this::toMemory).toList();
    }

    @SuppressWarnings("unchecked")
    private List<Memory> queryFts(MemoryQuery query) {
        var sql = new StringBuilder("""
            SELECT * FROM memory_entry
            WHERE tenant_id = :tenantId AND entity_id IN (:entityIds) AND domain = :domain
              AND to_tsvector(CAST(:lang AS regconfig), text)
                  @@ websearch_to_tsquery(CAST(:lang AS regconfig), :question)
            """);
        if (!query.includeSuperseded()) sql.append("  AND superseded_at IS NULL\n");
        if (query.caseId() != null) sql.append("  AND case_id = :caseId\n");
        if (query.since()  != null) sql.append("  AND created_at >= :since\n");
        if (query.callerPrincipalId() != null) sql.append("  AND (principal_id IS NULL OR principal_id = :callerPid OR shared_with LIKE :sharedPattern)\n");
        sql.append("""
            ORDER BY ts_rank(
                to_tsvector(CAST(:lang AS regconfig), text),
                websearch_to_tsquery(CAST(:lang AS regconfig), :question)
            ) DESC
            """);

        var nq = em.createNativeQuery(sql.toString(), MemoryEntry.class)
            .setParameter("tenantId",  query.tenantId())
            .setParameter("entityIds", query.subjects().stream().map(Subject::id).toList())
            .setParameter("domain",    query.domain().name())
            .setParameter("lang",      config.fts().language())
            .setParameter("question",  query.question())
            .setMaxResults(query.limit());

        if (query.caseId() != null) nq.setParameter("caseId", query.caseId());
        if (query.since()  != null) nq.setParameter("since",  query.since());
        if (query.callerPrincipalId() != null) {
            nq.setParameter("callerPid", query.callerPrincipalId().value());
            nq.setParameter("sharedPattern", "%\"" + query.callerPrincipalId().value() + "\"%");
        }

        return ((List<MemoryEntry>) nq.getResultList()).stream().map(this::toMemory).toList();
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "erase"})
    @Override
    @Transactional(TxType.REQUIRED)
    public int erase(EraseRequest request) {
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());

        var jpql = new StringBuilder(
            "DELETE FROM MemoryEntry WHERE tenantId = :tenantId AND entityId = :entityId AND domain = :domain");
        if (request.caseId() != null) jpql.append(" AND caseId = :caseId");

        var q = em.createQuery(jpql.toString())
            .setParameter("tenantId", request.tenantId())
            .setParameter("entityId", request.subject().id())
            .setParameter("domain",   request.domain().name());
        if (request.caseId() != null) q.setParameter("caseId", request.caseId());

        final int count = q.executeUpdate();
        em.clear();
        return count;
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "eraseById"})
    @Override
    @Transactional(TxType.REQUIRED)
    public void eraseById(String memoryId, Subject subject, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        em.createQuery(
                  "DELETE FROM MemoryEntry WHERE memoryId = :id AND entityId = :entityId AND tenantId = :tenantId")
          .setParameter("id", memoryId)
          .setParameter("entityId", subject.id())
          .setParameter("tenantId", tenantId)
          .executeUpdate();
        em.clear();
    }

    @Deprecated(forRemoval = true)
    @Override
    @Transactional(TxType.REQUIRED)
    public void eraseById(String memoryId, String entityId, String tenantId) {
        eraseById(memoryId, Subject.of("unknown", entityId), tenantId);
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "eraseSubject"})
    @Override
    @Transactional(TxType.REQUIRED)
    public int eraseSubject(Subject subject, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        final int count = em.createQuery(
                                    "DELETE FROM MemoryEntry WHERE tenantId = :tenantId AND entityId = :entityId")
                            .setParameter("tenantId", tenantId)
                            .setParameter("entityId", subject.id())
                            .executeUpdate();
        em.clear();
        return count;
    }

    @Deprecated(forRemoval = true)
    @Override
    @Transactional(TxType.REQUIRED)
    public int eraseEntity(String entityId, String tenantId) {
        return eraseSubject(Subject.of("unknown", entityId), tenantId);
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "eraseSubjectAcrossTenants"})
    @Override
    @Transactional(TxType.REQUIRED)
    public int eraseSubjectAcrossTenants(Subject subject, Set<String> tenantIds) {
        MemoryPermissions.assertCrossTenantAdmin(principal);
        if (tenantIds.isEmpty()) {return 0;}
        int count = em.createQuery(
                              "DELETE FROM MemoryEntry WHERE entityId = :entityId AND tenantId IN :tenantIds")
                      .setParameter("entityId", subject.id())
                      .setParameter("tenantIds", List.copyOf(tenantIds))
                      .executeUpdate();
        em.clear();
        return count;
    }

    @Deprecated(forRemoval = true)
    @Override
    @Transactional(TxType.REQUIRED)
    public int eraseEntityAcrossTenants(String entityId, Set<String> tenantIds) {
        return eraseSubjectAcrossTenants(Subject.of("unknown", entityId), tenantIds);
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "scan"})
    @Override
    @Transactional(TxType.REQUIRED)
    public List<Memory> scan(MemoryScanRequest request) {
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());

        var sql = new StringBuilder("SELECT * FROM memory_entry WHERE tenant_id = :tenantId");
        if (request.domain() != null) sql.append(" AND domain = :domain");
        if (!request.includeSuperseded()) sql.append(" AND superseded_at IS NULL");
        if (request.attributeKey() != null) {
            // Detect dialect: FTS enabled → PostgreSQL, disabled → H2
            boolean isPostgres = config.fts().enabled();
            if (isPostgres) {
                sql.append(" AND attributes::jsonb->>:attrKey = :attrValue");
            } else {
                // H2: use LIKE pattern matching for JSON
                sql.append(" AND attributes LIKE :attrPattern ESCAPE '\\'");
            }
        }
        if (request.callerPrincipalId() != null) {
            // Same visibility rule as query(): unowned, own, or shared with the caller.
            sql.append(" AND (principal_id IS NULL OR principal_id = :callerPid OR shared_with LIKE :sharedPattern)");
        }
        boolean newestFirst = request.newestFirst();
        if (request.afterMemoryId() != null) sql.append(newestFirst ? " AND memory_id < :cursor" : " AND memory_id > :cursor");
        sql.append(newestFirst ? " ORDER BY memory_id DESC" : " ORDER BY memory_id ASC");

        @SuppressWarnings("unchecked")
        var nq = em.createNativeQuery(sql.toString(), MemoryEntry.class)
            .setParameter("tenantId", request.tenantId())
            .setMaxResults(request.limit());

        if (request.domain() != null) nq.setParameter("domain", request.domain());
        if (request.attributeKey() != null) {
            boolean isPostgres = config.fts().enabled();
            if (isPostgres) {
                nq.setParameter("attrKey", request.attributeKey());
                nq.setParameter("attrValue", request.attributeValue());
            } else {
                // H2: pattern like %"key":"value"% with escaped SQL wildcards
                String escapedKey = request.attributeKey().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String escapedValue = request.attributeValue().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%\"" + escapedKey + "\":\"" + escapedValue + "\"%";
                nq.setParameter("attrPattern", pattern);
            }
        }
        if (request.callerPrincipalId() != null) {
            nq.setParameter("callerPid", request.callerPrincipalId().value());
            nq.setParameter("sharedPattern", "%\"" + request.callerPrincipalId().value() + "\"%");
        }
        if (request.afterMemoryId() != null) nq.setParameter("cursor", request.afterMemoryId());

        return ((List<MemoryEntry>) nq.getResultList()).stream().map(this::toMemory).toList();
    }

    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "discoverTenants"})
    @Override
    @Transactional(TxType.REQUIRED)
    public Set<String> discoverTenants(String attributeKey, String attributeValue) {
        if ((attributeKey == null) != (attributeValue == null)) {
            throw new IllegalArgumentException(
                "attributeKey and attributeValue must both be null or both be non-null");
        }
        MemoryPermissions.assertCrossTenantAdmin(principal);

        boolean isH2 = !config.fts().enabled();
        StringBuilder sql = new StringBuilder("SELECT DISTINCT m.tenant_id FROM memory_entry m WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (attributeKey != null) {
            if (isH2) {
                String escapedKey = attributeKey.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String escapedValue = attributeValue.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%\"" + escapedKey + "\":\"" + escapedValue + "\"%";
                sql.append(" AND m.attributes LIKE :attrPattern ESCAPE '\\'");
                params.put("attrPattern", pattern);
            } else {
                sql.append(" AND m.attributes::jsonb->>:attrKey = :attrValue");
                params.put("attrKey", attributeKey);
                params.put("attrValue", attributeValue);
            }
        }

        var query = em.createNativeQuery(sql.toString());
        params.forEach(query::setParameter);

        @SuppressWarnings("unchecked")
        List<String> results = query.getResultList();
        return Set.copyOf(results);
    }


    @Timed(value = "casehub.memory.jpa", histogram = true, extraTags = {"operation", "purge"})
    @Override
    @Transactional(TxType.REQUIRED)
    public int purge(MemoryRetentionPolicy policy) {
        StringBuilder       jpql   = new StringBuilder("DELETE FROM MemoryEntry e WHERE e.tenantId = :t AND e.domain = :d");
        Map<String, Object> params = new HashMap<>();
        params.put("t", policy.tenantId());
        params.put("d", policy.domain().name());

        if (policy.maxAgeDays() != null && policy.minConfidence() != null) {
            jpql.append(" AND e.createdAt < :cutoff AND e.confidence IS NOT NULL AND e.confidence < :minImp");
            params.put("cutoff", Instant.now().minus(java.time.Duration.ofDays(policy.maxAgeDays())));
            params.put("minImp", policy.minConfidence());
        } else if (policy.maxAgeDays() != null) {
            jpql.append(" AND e.createdAt < :cutoff");
            params.put("cutoff", Instant.now().minus(java.time.Duration.ofDays(policy.maxAgeDays())));
        } else if (policy.minConfidence() != null) {
            jpql.append(" AND e.confidence IS NOT NULL AND e.confidence < :minImp");
            params.put("minImp", policy.minConfidence());
        }

        var query = em.createQuery(jpql.toString());
        params.forEach(query::setParameter);
        return query.executeUpdate();
    }

    private Memory toMemory(MemoryEntry e) {
        return new Memory(
                e.memoryId,
                Subject.of(e.subjectType != null ? e.subjectType : "unknown", e.entityId),
                new MemoryDomain(e.domain),
                e.tenantId,
                e.caseId,
                e.text,
                deserializeAttributes(e.attributes),
                e.createdAt,
            e.confidence != null ? Confidence.unknown(e.confidence) : null, e.pleasure, e.arousal, e.dominance,
                e.principalId != null ? PrincipalId.parse(e.principalId) : null, deserializeSharedWith(e.sharedWith));
    }

    private String serializeAttributes(Map<String, String> attrs) {
        try {
            return objectMapper.writeValueAsString(attrs);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize attributes", e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> deserializeAttributes(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize attributes: " + json, e);
        }
    }

    private String serializeSharedWith(Set<String> sharedWith) {
        if (sharedWith == null || sharedWith.isEmpty()) {return null;}
        try {
            return objectMapper.writeValueAsString(sharedWith);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize sharedWith", e);
        }
    }

    private Set<String> deserializeSharedWith(String json) {
        if (json == null || json.isBlank()) {return Set.of();}
        try {
            @SuppressWarnings("unchecked")
            var list = objectMapper.readValue(json, java.util.List.class);
            return Set.copyOf(list);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize sharedWith: " + json, e);
        }
    }


    @Transactional(TxType.REQUIRED)
    @Override
    public void updateText(String memoryId, String newText, String tenantId) {
        if (newText == null || newText.isBlank()) {
            throw new IllegalArgumentException("newText must not be null or blank");
        }
        int rows = em.createQuery("UPDATE MemoryEntry m SET m.text = :text WHERE m.memoryId = :id AND m.tenantId = :tenant")
                     .setParameter("text", newText)
                     .setParameter("id", memoryId)
                     .setParameter("tenant", tenantId)
                     .executeUpdate();
        if (rows == 0) {
            throw new IllegalArgumentException("Memory not found: " + memoryId);
        }
    }

    // --- supersession --- times from the JVM clock (Instant.now()), as createdAt; not the database clock.

    @Transactional(TxType.REQUIRED)
    @Override
    public boolean supersede(String memoryId, String supersedingMemoryId, String reason, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        var e = findEntry(memoryId, tenantId);
        if (e == null || e.supersededAt != null) {return false;}
        e.supersededAt = Instant.now();
        e.supersedingMemoryId = supersedingMemoryId;
        e.supersessionReason = reason;
        return true;
    }

    @Transactional(TxType.REQUIRED)
    @Override
    public boolean reinstate(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        var e = findEntry(memoryId, tenantId);
        if (e == null || e.supersededAt == null) {return false;}
        e.supersededAt = null;
        e.supersedingMemoryId = null;
        e.supersessionReason = null;
        e.reinstatedAt = Instant.now();
        return true;
    }

    @Transactional(TxType.REQUIRED)
    @Override
    public io.casehub.neocortex.memory.MemorySupersessionStatus getSupersessionStatus(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        var e = findEntry(memoryId, tenantId);
        return e == null ? io.casehub.neocortex.memory.MemorySupersessionStatus.NOT_SUPERSEDED : toStatus(e);
    }

    @Transactional(TxType.REQUIRED)
    @Override
    public List<io.casehub.neocortex.memory.MemorySupersessionStatus> findSupersededMemories(MemoryDomain domain, String tenantId) {
        java.util.Objects.requireNonNull(domain, "domain required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        return em.createQuery("FROM MemoryEntry m WHERE m.tenantId = :tenant AND m.domain = :domain"
                              + " AND m.supersededAt IS NOT NULL ORDER BY m.memoryId ASC", MemoryEntry.class)
                 .setParameter("tenant", tenantId)
                 .setParameter("domain", domain.name())
                 .getResultList().stream().map(e -> toStatus(e)).toList();
    }

    private MemoryEntry findEntry(String memoryId, String tenantId) {
        var found = em.createQuery("FROM MemoryEntry m WHERE m.memoryId = :id AND m.tenantId = :tenant", MemoryEntry.class)
                      .setParameter("id", memoryId)
                      .setParameter("tenant", tenantId)
                      .getResultList();
        return found.isEmpty() ? null : found.getFirst();
    }

    private static io.casehub.neocortex.memory.MemorySupersessionStatus toStatus(MemoryEntry e) {
        return new io.casehub.neocortex.memory.MemorySupersessionStatus(e.memoryId, e.supersededAt != null,
                e.supersededAt, e.supersedingMemoryId, e.supersessionReason, e.reinstatedAt);
    }
}
