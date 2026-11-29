package io.casehub.neocortex.memory.sqlite;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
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
import io.casehub.neocortex.sqlite.SqliteDataSourceFactory;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.casehub.platform.api.identity.PrincipalId;
import io.micrometer.core.annotation.Timed;
import io.quarkus.arc.Arc;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Alternative
@Priority(1)
@ApplicationScoped
public class SqliteMemoryStore implements CaseMemoryStore {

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

    @ConfigProperty(name = "casehub.memory.sqlite.path")
    String path;

    @ConfigProperty(name = "casehub.memory.sqlite.pool.max-size", defaultValue = "5")
    int maxPoolSize;

    @ConfigProperty(name = "casehub.memory.sqlite.busy-timeout-ms", defaultValue = "5000")
    int busyTimeoutMs;

    @ConfigProperty(name = "casehub.memory.sqlite.fts.enabled", defaultValue = "true")
    boolean ftsEnabled;

    @Inject CurrentPrincipal principal;
    @Inject ObjectMapper objectMapper;

    private HikariDataSource dataSource;

    private boolean requestContextActive() {
        var c = Arc.container();
        return c == null || c.requestContext().isActive();
    }

    @PostConstruct
    void init() {
        dataSource = SqliteDataSourceFactory.create(path, maxPoolSize, busyTimeoutMs, 64000);
        SqliteDataSourceFactory.migrate(dataSource, "classpath:db/memory-sqlite/migration");
    }

    @PreDestroy
    void shutdown() {
        if (dataSource != null) dataSource.close();
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "store"})
    @Override
    public String store(MemoryInput input) {
        MemoryPermissions.assertTenant(input.tenantId(), principal, requestContextActive());
        String memoryId = io.casehub.neocortex.memory.MonotonicId.generate();
        String createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString();
        String sql = "INSERT INTO memory_entry (memory_id, tenant_id, entity_id, domain, case_id, text, attributes, created_at, confidence, pleasure, arousal, dominance, subject_type, principal_id, shared_with) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memoryId);
            ps.setString(2, input.tenantId());
            ps.setString(3, input.subject().id());
            ps.setString(4, input.domain().name());
            ps.setString(5, input.caseId());
            ps.setString(6, input.text());
            ps.setString(7, toJson(input.attributes()));
            ps.setString(8, createdAt);
            if (input.confidence() != null) { ps.setDouble(9, input.confidence().value()); } else { ps.setNull(9, java.sql.Types.REAL); }
            if (input.pleasure() != null) { ps.setDouble(10, input.pleasure()); } else { ps.setNull(10, java.sql.Types.REAL); }
            if (input.arousal() != null) { ps.setDouble(11, input.arousal()); } else { ps.setNull(11, java.sql.Types.REAL); }
            if (input.dominance() != null) { ps.setDouble(12, input.dominance()); } else { ps.setNull(12, java.sql.Types.REAL); }
            ps.setString(13, input.subject().type());
            ps.setString(14, input.principalId() != null ? input.principalId().value() : null);
            ps.setString(15, input.sharedWith().isEmpty() ? null : toJsonArray(input.sharedWith()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("store() failed", e);
        }
        return memoryId;
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "storeAll"})
    @Override
    public StoreAllResult storeAll(List<MemoryInput> inputs) {
        if (inputs.isEmpty()) return StoreAllResult.empty();
        inputs.forEach(i -> MemoryPermissions.assertTenant(i.tenantId(), principal, requestContextActive()));
        String sql = "INSERT INTO memory_entry (memory_id, tenant_id, entity_id, domain, case_id, text, attributes, created_at, confidence, pleasure, arousal, dominance, subject_type, principal_id, shared_with) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        List<String> ids = new ArrayList<>(inputs.size());
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (MemoryInput input : inputs) {
                    MemoryPermissions.assertTenant(input.tenantId(), principal, requestContextActive());
                    String memoryId = io.casehub.neocortex.memory.MonotonicId.generate();
                    String createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString();
                    ps.setString(1, memoryId);
                    ps.setString(2, input.tenantId());
                    ps.setString(3, input.subject().id());
                    ps.setString(4, input.domain().name());
                    ps.setString(5, input.caseId());
                    ps.setString(6, input.text());
                    ps.setString(7, toJson(input.attributes()));
                    ps.setString(8, createdAt);
                    if (input.confidence() != null) { ps.setDouble(9, input.confidence().value()); } else { ps.setNull(9, java.sql.Types.REAL); }
                    if (input.pleasure() != null) { ps.setDouble(10, input.pleasure()); } else { ps.setNull(10, java.sql.Types.REAL); }
                    if (input.arousal() != null) { ps.setDouble(11, input.arousal()); } else { ps.setNull(11, java.sql.Types.REAL); }
                    if (input.dominance() != null) { ps.setDouble(12, input.dominance()); } else { ps.setNull(12, java.sql.Types.REAL); }
                    ps.setString(13, input.subject().type());
                    ps.setString(14, input.principalId() != null ? input.principalId().value() : null);
                    ps.setString(15, input.sharedWith().isEmpty() ? null : toJsonArray(input.sharedWith()));
                    ps.executeUpdate();
                    ids.add(memoryId);
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e instanceof RuntimeException re ? re : new IllegalStateException(e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("storeAll() failed", e);
        }
        return new StoreAllResult(ids, List.of());
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "query"})
    @Override
    public List<Memory> query(MemoryQuery query) {
        MemoryPermissions.assertTenant(query.tenantId(), principal, requestContextActive());
        if (ftsEnabled && query.order() == MemoryOrder.RELEVANCE && query.question() != null) {
            return queryFts(query);
        }
        return queryChronological(query);
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "erase"})
    @Override
    public int erase(EraseRequest request) {
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());
        final StringBuilder sql = new StringBuilder(
            "DELETE FROM memory_entry WHERE tenant_id = ? AND entity_id = ? AND domain = ?");
        if (request.caseId() != null) sql.append(" AND case_id = ?");
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, request.tenantId());
            ps.setString(idx++, request.subject().id());
            ps.setString(idx++, request.domain().name());
            if (request.caseId() != null) ps.setString(idx, request.caseId());
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("erase() failed", e);
        }
    }

    @Override
    public void eraseById(String memoryId, Subject subject, String tenantId) {
        eraseById(memoryId, subject.id(), tenantId);
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "eraseById"})
    @Deprecated(forRemoval = true)
    @Override
    public void eraseById(String memoryId, String entityId, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM memory_entry WHERE memory_id = ? AND entity_id = ? AND tenant_id = ?")) {
            ps.setString(1, memoryId);
            ps.setString(2, entityId);
            ps.setString(3, tenantId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("eraseById() failed", e);
        }
    }

    @Override
    public int eraseSubject(Subject subject, String tenantId) {
        return eraseEntity(subject.id(), tenantId);
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "eraseEntity"})
    @Deprecated(forRemoval = true)
    @Override
    public int eraseEntity(String entityId, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM memory_entry WHERE tenant_id = ? AND entity_id = ?")) {
            ps.setString(1, tenantId);
            ps.setString(2, entityId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("eraseEntity() failed", e);
        }
    }

    private static final int SQLITE_IN_CHUNK = 500;

    @Override
    public int eraseSubjectAcrossTenants(Subject subject, Set<String> tenantIds) {
        return eraseEntityAcrossTenants(subject.id(), tenantIds);
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "eraseEntityAcrossTenants"})
    @Deprecated(forRemoval = true)
    @Override
    public int eraseEntityAcrossTenants(String entityId, Set<String> tenantIds) {
        MemoryPermissions.assertCrossTenantAdmin(principal);
        if (tenantIds.isEmpty()) {return 0;}
        var tenantList = new ArrayList<>(tenantIds);
        int total      = 0;
        for (int offset = 0; offset < tenantList.size(); offset += SQLITE_IN_CHUNK) {
            var chunk = tenantList.subList(offset, Math.min(offset + SQLITE_IN_CHUNK, tenantList.size()));
            total += deleteChunk(entityId, chunk);
        }
        return total;
    }

    private int deleteChunk(String entityId, List<String> tenantChunk) {
        String placeholders = tenantChunk.stream().map(t -> "?").collect(Collectors.joining(", "));
        String sql = "DELETE FROM memory_entry WHERE entity_id = ? AND tenant_id IN (" + placeholders + ")";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, entityId);
            int idx = 2;
            for (String t : tenantChunk) ps.setString(idx++, t);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("eraseEntityAcrossTenants() failed", e);
        }
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "scan"})
    @Override
    public List<Memory> scan(MemoryScanRequest request) {
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());

        var sql = new StringBuilder("SELECT * FROM memory_entry WHERE tenant_id = ?");
        if (request.domain() != null) sql.append(" AND domain = ?");
        if (!request.includeSuperseded()) sql.append(" AND superseded_at IS NULL");
        if (request.attributeKey() != null) {
            sql.append(" AND json_extract(attributes, ?) = ?");
        }
        if (request.callerPrincipalId() != null) {
            // Same visibility rule as query(): unowned, own, or shared with the caller.
            sql.append(" AND (principal_id IS NULL OR principal_id = ? OR EXISTS (SELECT 1 FROM json_each(shared_with) WHERE value = ?))");
        }
        boolean newestFirst = request.newestFirst();
        if (request.afterMemoryId() != null) sql.append(newestFirst ? " AND memory_id < ?" : " AND memory_id > ?");
        sql.append(newestFirst ? " ORDER BY memory_id DESC LIMIT ?" : " ORDER BY memory_id ASC LIMIT ?");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, request.tenantId());
            if (request.domain() != null) ps.setString(idx++, request.domain());
            if (request.attributeKey() != null) {
                String jsonPath = "$.\"" + request.attributeKey() + "\"";
                ps.setString(idx++, jsonPath);
                ps.setString(idx++, request.attributeValue());
            }
            if (request.callerPrincipalId() != null) {
                ps.setString(idx++, request.callerPrincipalId().value());
                ps.setString(idx++, request.callerPrincipalId().value());
            }
            if (request.afterMemoryId() != null) ps.setString(idx++, request.afterMemoryId());
            ps.setInt(idx, request.limit());

            var results = new ArrayList<Memory>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) results.add(toMemory(rs));
            }
            return List.copyOf(results);
        } catch (SQLException e) {
            throw new IllegalStateException("scan() failed", e);
        }
    }

    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "discoverTenants"})
    @Override
    public Set<String> discoverTenants(String attributeKey, String attributeValue) {
        if ((attributeKey == null) != (attributeValue == null)) {
            throw new IllegalArgumentException(
                "attributeKey and attributeValue must both be null or both be non-null");
        }
        MemoryPermissions.assertCrossTenantAdmin(principal);

        StringBuilder sql = new StringBuilder("SELECT DISTINCT tenant_id FROM memory_entry WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (attributeKey != null) {
            sql.append(" AND json_extract(attributes, ?) = ?");
            params.add("$.\"" + attributeKey + "\"");
            params.add(attributeValue);
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            Set<String> tenants = new LinkedHashSet<>();
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    tenants.add(rs.getString(1));
                }
            }
            return Set.copyOf(tenants);
        } catch (SQLException e) {
            throw new RuntimeException("discoverTenants failed", e);
        }
    }

    // --- supersession ---
    // Times come from the JVM clock (Instant.now()), as created_at does; this store takes no Clock.

    @Override
    public boolean supersede(String memoryId, String supersedingMemoryId, String reason, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        String sql = "UPDATE memory_entry SET superseded_at = ?, superseding_memory_id = ?, supersession_reason = ?"
                     + " WHERE memory_id = ? AND tenant_id = ? AND superseded_at IS NULL";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Instant.now().truncatedTo(ChronoUnit.MILLIS).toString());
            ps.setString(2, supersedingMemoryId);
            ps.setString(3, reason);
            ps.setString(4, memoryId);
            ps.setString(5, tenantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("supersede() failed", e);
        }
    }

    @Override
    public boolean reinstate(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        String sql = "UPDATE memory_entry SET superseded_at = NULL, superseding_memory_id = NULL,"
                     + " supersession_reason = NULL, reinstated_at = ?"
                     + " WHERE memory_id = ? AND tenant_id = ? AND superseded_at IS NOT NULL";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Instant.now().truncatedTo(ChronoUnit.MILLIS).toString());
            ps.setString(2, memoryId);
            ps.setString(3, tenantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("reinstate() failed", e);
        }
    }

    @Override
    public io.casehub.neocortex.memory.MemorySupersessionStatus getSupersessionStatus(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        String sql = "SELECT memory_id, superseded_at, superseding_memory_id, supersession_reason, reinstated_at"
                     + " FROM memory_entry WHERE memory_id = ? AND tenant_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memoryId);
            ps.setString(2, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {return io.casehub.neocortex.memory.MemorySupersessionStatus.NOT_SUPERSEDED;}
                return toStatus(rs);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("getSupersessionStatus() failed", e);
        }
    }

    @Override
    public List<io.casehub.neocortex.memory.MemorySupersessionStatus> findSupersededMemories(MemoryDomain domain, String tenantId) {
        java.util.Objects.requireNonNull(domain, "domain required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        String sql = "SELECT memory_id, superseded_at, superseding_memory_id, supersession_reason, reinstated_at"
                     + " FROM memory_entry WHERE tenant_id = ? AND domain = ? AND superseded_at IS NOT NULL"
                     + " ORDER BY memory_id ASC";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            ps.setString(2, domain.name());
            var out = new ArrayList<io.casehub.neocortex.memory.MemorySupersessionStatus>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(toStatus(rs));
            }
            return List.copyOf(out);
        } catch (SQLException e) {
            throw new IllegalStateException("findSupersededMemories() failed", e);
        }
    }

    private static io.casehub.neocortex.memory.MemorySupersessionStatus toStatus(ResultSet rs) throws SQLException {
        String at = rs.getString("superseded_at");
        String re = rs.getString("reinstated_at");
        return new io.casehub.neocortex.memory.MemorySupersessionStatus(
                rs.getString("memory_id"), at != null, at != null ? Instant.parse(at) : null,
                rs.getString("superseding_memory_id"), rs.getString("supersession_reason"),
                re != null ? Instant.parse(re) : null);
    }

    // --- private helpers ---

    private List<Memory> queryChronological(MemoryQuery query) {
        StringBuilder sql = new StringBuilder(
            "SELECT * FROM memory_entry WHERE tenant_id = ? AND entity_id IN (")
            .append(placeholders(query.subjects().size()))
            .append(") AND domain = ?");
        if (!query.includeSuperseded()) sql.append(" AND superseded_at IS NULL");
        if (query.caseId() != null) sql.append(" AND case_id = ?");
        if (query.since()  != null) sql.append(" AND created_at >= ?");
        if (query.callerPrincipalId() != null) sql.append(" AND (principal_id IS NULL OR principal_id = ? OR EXISTS (SELECT 1 FROM json_each(shared_with) WHERE value = ?))");
        sql.append(" ORDER BY created_at DESC, rowid DESC LIMIT ?");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, query.tenantId());
            for (Subject s : query.subjects()) ps.setString(idx++, s.id());
            ps.setString(idx++, query.domain().name());
            if (query.caseId() != null) ps.setString(idx++, query.caseId());
            if (query.since()  != null) ps.setString(idx++, query.since().truncatedTo(ChronoUnit.MILLIS).toString());
            if (query.callerPrincipalId() != null) { ps.setString(idx++, query.callerPrincipalId().value()); ps.setString(idx++, query.callerPrincipalId().value()); }
            ps.setInt(idx, query.limit());

            List<Memory> results = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) results.add(toMemory(rs));
            }
            return results;
        } catch (SQLException e) {
            throw new IllegalStateException("query() failed", e);
        }
    }

    private static final String FTS_OPERATOR_CHARS = "[\"*^:()+\\-]";

    private String sanitiseForFts(String question) {
        return question.replaceAll(FTS_OPERATOR_CHARS, " ").trim().replaceAll("\\s+", " ");
    }

    private List<Memory> queryFts(MemoryQuery query) {
        String sanitised = sanitiseForFts(query.question());
        if (sanitised.isBlank()) {
            return queryChronological(query);
        }

        StringBuilder sql = new StringBuilder(
            "SELECT m.* FROM memory_entry m JOIN memory_fts ON memory_fts.rowid = m.rowid WHERE m.tenant_id = ? AND m.entity_id IN (")
            .append(placeholders(query.subjects().size()))
            .append(") AND m.domain = ? AND memory_fts MATCH ?");
        if (!query.includeSuperseded()) sql.append(" AND m.superseded_at IS NULL");
        if (query.caseId() != null) sql.append(" AND m.case_id = ?");
        if (query.since()  != null) sql.append(" AND m.created_at >= ?");
        if (query.callerPrincipalId() != null) sql.append(" AND (m.principal_id IS NULL OR m.principal_id = ? OR EXISTS (SELECT 1 FROM json_each(m.shared_with) WHERE value = ?))");
        sql.append(" ORDER BY rank LIMIT ?");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            ps.setString(idx++, query.tenantId());
            for (Subject s : query.subjects()) ps.setString(idx++, s.id());
            ps.setString(idx++, query.domain().name());
            ps.setString(idx++, sanitised);
            if (query.caseId() != null) ps.setString(idx++, query.caseId());
            if (query.since()  != null) ps.setString(idx++, query.since().truncatedTo(ChronoUnit.MILLIS).toString());
            if (query.callerPrincipalId() != null) { ps.setString(idx++, query.callerPrincipalId().value()); ps.setString(idx++, query.callerPrincipalId().value()); }
            ps.setInt(idx, query.limit());

            List<Memory> results = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) results.add(toMemory(rs));
            }
            return results;
        } catch (SQLException e) {
            throw new IllegalStateException("queryFts() failed", e);
        }
    }

    private String toJson(Map<String, String> attrs) {
        try {
            return objectMapper.writeValueAsString(attrs);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize attributes", e);
        }
    }

    private Map<String, String> fromJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize attributes: " + json, e);
        }
    }


    @Timed(value = "casehub.memory.sqlite", histogram = true, extraTags = {"operation", "purge"})
    @Override
    public int purge(MemoryRetentionPolicy policy) {
        StringBuilder sql    = new StringBuilder("DELETE FROM memory_entry WHERE tenant_id = ? AND domain = ?");
        List<Object>  params = new java.util.ArrayList<>();
        params.add(policy.tenantId());
        params.add(policy.domain().name());

        if (policy.maxAgeDays() != null && policy.minConfidence() != null) {
            sql.append(" AND created_at < ? AND confidence IS NOT NULL AND confidence < ?");
            params.add(Instant.now().minus(java.time.Duration.ofDays(policy.maxAgeDays())).truncatedTo(ChronoUnit.MILLIS).toString());
            params.add(policy.minConfidence());
        } else if (policy.maxAgeDays() != null) {
            sql.append(" AND created_at < ?");
            params.add(Instant.now().minus(java.time.Duration.ofDays(policy.maxAgeDays())).truncatedTo(ChronoUnit.MILLIS).toString());
        } else if (policy.minConfidence() != null) {
            sql.append(" AND confidence IS NOT NULL AND confidence < ?");
            params.add(policy.minConfidence());
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                if (p instanceof String s) {ps.setString(i + 1, s);} else if (p instanceof Double d) {
                    ps.setDouble(i + 1, d);
                }
            }
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("purge() failed", e);
        }
    }

    @Override
    public void updateText(String memoryId, String newText, String tenantId) {
        if (newText == null || newText.isBlank()) {
            throw new IllegalArgumentException("newText must not be null or blank");
        }
        String sql = "UPDATE memory_entry SET text = ? WHERE memory_id = ? AND tenant_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newText);
            ps.setString(2, memoryId);
            ps.setString(3, tenantId);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new IllegalArgumentException("Memory not found: " + memoryId);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("updateText() failed", e);
        }
    }


    private Memory toMemory(ResultSet rs) throws SQLException {
        return new Memory(
                rs.getString("memory_id"),
                Subject.of(rs.getString("subject_type"), rs.getString("entity_id")),
                new MemoryDomain(rs.getString("domain")),
                rs.getString("tenant_id"),
                rs.getString("case_id"),
                rs.getString("text"),
                fromJson(rs.getString("attributes")),
                Instant.parse(rs.getString("created_at")),
            rs.getObject("confidence") != null ? Confidence.unknown(rs.getDouble("confidence")) : null,
            rs.getObject("pleasure") != null ? rs.getDouble("pleasure") : null,
            rs.getObject("arousal") != null ? rs.getDouble("arousal") : null,
            rs.getObject("dominance") != null ? rs.getDouble("dominance") : null,
            rs.getString("principal_id") != null ? PrincipalId.parse(rs.getString("principal_id")) : null,
            parseSharedWith(rs.getString("shared_with")));
    }

    private String toJsonArray(Set<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize set", e);
        }
    }

    private Set<String> parseSharedWith(String json) {
        if (json == null || json.isBlank()) return Set.of();
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return Set.copyOf(list);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize shared_with: " + json, e);
        }
    }

    private String placeholders(int count) {
        return ",?".repeat(count).substring(1);
    }
}
