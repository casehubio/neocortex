package io.casehub.neocortex.memory.cbr.tracking;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRetrievalTrace;
import io.casehub.neocortex.memory.cbr.CbrRetrievalTracker;
import io.casehub.neocortex.memory.cbr.ScoredCbrCase;
import io.quarkus.scheduler.Scheduled;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.flywaydb.core.Flyway;
import org.jboss.logging.Logger;
import org.sqlite.SQLiteConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
public class SqliteCbrRetrievalTracker implements CbrRetrievalTracker {

    private static final Logger LOG = Logger.getLogger(SqliteCbrRetrievalTracker.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<CbrRetrievalTrace.TracedCase>> TRACED_LIST_TYPE =
            new TypeReference<>() {};

    private HikariDataSource dataSource;
    private int retentionDays;

    @Inject
    SqliteCbrRetrievalTracker(CbrTrackingConfig config) {
        this(config.sqlite().path(), config.sqlite().poolMaxSize(), config.sqlite().busyTimeoutMs());
        this.retentionDays = config.retentionDays();
    }

    SqliteCbrRetrievalTracker(String path, int poolSize, int busyTimeoutMs) {
        this.retentionDays = 90;
        initDataSource(path, poolSize, busyTimeoutMs);
    }

    private void initDataSource(String path, int poolSize, int busyTimeoutMs) {
        boolean isMemory = ":memory:".equals(path) || path == null || path.isBlank();
        int effectivePoolSize = isMemory ? 1 : poolSize;

        SQLiteConfig sqLiteConfig = new SQLiteConfig();
        if (!isMemory) {
            sqLiteConfig.setJournalMode(SQLiteConfig.JournalMode.WAL);
        }
        sqLiteConfig.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        sqLiteConfig.setBusyTimeout(busyTimeoutMs);

        org.sqlite.SQLiteDataSource sqLiteDataSource = new org.sqlite.SQLiteDataSource(sqLiteConfig);
        sqLiteDataSource.setUrl("jdbc:sqlite:" + (isMemory ? ":memory:" : path));

        HikariConfig hikari = new HikariConfig();
        hikari.setDataSource(sqLiteDataSource);
        hikari.setMaximumPoolSize(effectivePoolSize);
        hikari.setMinimumIdle(1);

        dataSource = new HikariDataSource(hikari);
    }

    @PostConstruct
    void init() {
        if (dataSource == null) return;
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/cbr-tracking/migration")
                .load()
                .migrate();
    }

    @PreDestroy
    void shutdown() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @Override
    public String record(CbrQuery query, List<ScoredCbrCase<?>> results) {
        String traceId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        List<CbrRetrievalTrace.TracedCase> traced = results.stream()
                .map(s -> new CbrRetrievalTrace.TracedCase(
                        s.caseId(), s.score(), s.reranked(),
                        s.featureSimilarities(), s.cbrCase().confidence()))
                .toList();

        String resultsJson;
        String queryJson;
        try {
            resultsJson = MAPPER.writeValueAsString(traced);
            queryJson = MAPPER.writeValueAsString(Map.of(
                    "caseType", query.caseType(),
                    "tenantId", query.tenantId(),
                    "domain", query.domain().name(),
                    "retrievalMode", query.retrievalMode().name(),
                    "topK", query.topK(),
                    "minSimilarity", query.minSimilarity()));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize trace", e);
        }

        String sql = "INSERT INTO cbr_retrieval_traces (trace_id, case_type, tenant_id, domain, query_json, results_json, timestamp) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, traceId);
            ps.setString(2, query.caseType());
            ps.setString(3, query.tenantId());
            ps.setString(4, query.domain().name());
            ps.setString(5, queryJson);
            ps.setString(6, resultsJson);
            ps.setString(7, now.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to record CBR retrieval trace", e);
        }

        return traceId;
    }

    @Override
    public List<CbrRetrievalTrace> findTraces(String caseType, String tenantId,
                                               MemoryDomain domain,
                                               Instant since, Instant until) {
        String sql = "SELECT trace_id, query_json, results_json, timestamp FROM cbr_retrieval_traces WHERE case_type = ? AND tenant_id = ? AND domain = ? AND timestamp >= ? AND timestamp < ? ORDER BY timestamp";
        List<CbrRetrievalTrace> traces = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, caseType);
            ps.setString(2, tenantId);
            ps.setString(3, domain.name());
            ps.setString(4, since.toString());
            ps.setString(5, until.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String traceId = rs.getString("trace_id");
                    String resultsJson = rs.getString("results_json");
                    String timestamp = rs.getString("timestamp");

                    List<CbrRetrievalTrace.TracedCase> results = MAPPER.readValue(resultsJson, TRACED_LIST_TYPE);
                    CbrQuery query = CbrQuery.of(tenantId, domain, caseType, Map.of(), 1);
                    traces.add(new CbrRetrievalTrace(traceId, query, results, Instant.parse(timestamp)));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to find CBR retrieval traces", e);
        }
        return traces;
    }

    @Override
    public int purgeOlderThan(Instant cutoff) {
        String sql = "DELETE FROM cbr_retrieval_traces WHERE timestamp < ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cutoff.toString());
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to purge CBR retrieval traces", e);
        }
    }

    @Scheduled(every = "24h")
    void purgeExpired() {
        try {
            int purged = purgeOlderThan(Instant.now().minus(retentionDays, ChronoUnit.DAYS));
            if (purged > 0) {
                LOG.infof("Purged %d expired CBR retrieval traces (retention: %d days)", purged, retentionDays);
            }
        } catch (Exception e) {
            LOG.warn("Failed to purge expired CBR retrieval traces", e);
        }
    }
}
