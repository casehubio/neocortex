package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.SupersessionStatus;
import io.casehub.platform.api.path.Path;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * State records in a CBR store: what is currently true about one identity (a profile of
 * someone, a model of someone, a strategy profile, a narrative state).
 *
 * <p>The bound follows from what a state record is for: there is one current record per
 * identity. Storing a new one supersedes the previous current record through the store's
 * lifecycle API ({@code CbrRecordLifecycle.supersede}), so default retrieval (which leaves
 * superseded records out in every store implementation) returns only the current one, and the
 * audit trail is kept. Only the {@link #KEEP_SUPERSEDED_VERSIONS} most recent superseded
 * versions per identity are kept; older ones are erased record by record.
 *
 * <p>Record identity. Every store addresses supersession and erasure by the caller-supplied
 * {@code caseId} (the store's own generated id is not exposed by retrieval). State records are
 * therefore stored with a caseId of the form {@code state/<caseType>/<identity>#v<n>}: the
 * identity is encoded in it, and {@code n} increases with each version, so the current record
 * and the superseded versions of one identity can be found by prefix, and ordered, without a
 * clock. Records stored before this convention carry no caseId; a caller-supplied predicate
 * still finds them, they are read only while the identity has no record in the new form, and
 * they cannot be superseded or erased individually.
 *
 * <p>Why not {@code CbrRetentionPolicy}/{@code purge}: a retention policy is scoped by tenant,
 * domain and case type; its count bound covers every record of a case type together (current
 * records of every identity included) and its age bound reads the store's wall clock. Neither
 * expresses "the few most recent superseded versions of this identity", so old versions are
 * erased individually with {@code erase(EraseRequest)} by caseId.
 */
public final class StateRecords {

    private static final Logger LOG = Logger.getLogger(StateRecords.class.getName());

    /**
     * Superseded versions kept per identity, newest first, for the audit trail. Design choice:
     * enough to see the last few changes of a profile; not derived from any model.
     */
    public static final int KEEP_SUPERSEDED_VERSIONS = 3;

    /** Read bound for one retrieval over a state case type (one record per identity). */
    public static final int READ_BOUND = 10_000;

    static final String SUPERSESSION_REASON = "state record replaced by a newer version";
    private static final String PREFIX = "state/";
    private static final String VERSION_MARK = "#v";

    private final CbrRecordStore store;
    private final MemoryDomain domain;
    private final String caseType;

    public StateRecords(CbrRecordStore store, MemoryDomain domain, String caseType) {
        this.store = Objects.requireNonNull(store, "store");
        this.domain = Objects.requireNonNull(domain, "domain");
        this.caseType = Objects.requireNonNull(caseType, "caseType");
    }

    /** Identity key from its parts (agent, subject, ...); parts are encoded so they cannot collide. */
    public static String identity(String... parts) {
        var sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {sb.append('/');}
            sb.append(URLEncoder.encode(Objects.requireNonNullElse(parts[i], ""), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    /**
     * Stores {@code record} as the current state of {@code identity}, supersedes the previous
     * current record(s) and erases superseded versions beyond {@link #KEEP_SUPERSEDED_VERSIONS}.
     *
     * @param entityId the store's entity id for the record (who it belongs to)
     * @return the caseId of the new current record
     */
    public String store(CbrRecord record, String identity, String entityId, String tenantId) {
        String prefix = prefix(identity);
        List<String> current = currentCaseIds(prefix, tenantId);
        List<SupersessionStatus> superseded = supersededFor(prefix, tenantId);
        long version = 0;
        for (String id : current) {version = Math.max(version, version(id));}
        for (var s : superseded) {version = Math.max(version, version(s.caseId()));}
        String caseId = prefix + (version + 1);

        store.store(record, caseType, entityId, domain, tenantId, caseId, Path.root());
        for (String previous : current) {
            if (!previous.equals(caseId)) {
                store.supersede(previous, caseId, SUPERSESSION_REASON, tenantId);
            }
        }
        retire(prefix, entityId, tenantId);
        return caseId;
    }

    /**
     * The current record of {@code identity}.
     *
     * @param queryFeatures features that narrow retrieval to the identity (the subject feature)
     * @param legacy        recognises records stored without a caseId for this identity
     */
    public Optional<CbrMatch<CbrRecord>> current(String identity, String tenantId,
                                                 Map<String, FeatureValue> queryFeatures,
                                                 Predicate<CbrMatch<CbrRecord>> legacy) {
        String prefix = prefix(identity);
        List<CbrMatch<CbrRecord>> matches = retrieve(tenantId, queryFeatures);
        Optional<CbrMatch<CbrRecord>> latest = matches.stream()
                                                      .filter(m -> m.caseId() != null && m.caseId().startsWith(prefix))
                                                      .max(Comparator.comparingLong(m -> version(m.caseId())));
        if (latest.isPresent()) {return latest;}
        return matches.stream()
                      .filter(m -> m.caseId() == null || !m.caseId().startsWith(PREFIX))
                      .filter(legacy)
                      .max(Comparator.comparing(CbrMatch::storedAt, Comparator.nullsFirst(Comparator.naturalOrder())));
    }

    /**
     * The current record of every identity whose record passes {@code filter}: one per identity.
     *
     * @param legacyIdentity identity of a record stored without a caseId
     */
    public List<CbrMatch<CbrRecord>> currentAll(String tenantId, Predicate<CbrMatch<CbrRecord>> filter,
                                                Function<CbrMatch<CbrRecord>, String> legacyIdentity) {
        var byIdentity = new LinkedHashMap<String, CbrMatch<CbrRecord>>();
        var legacyByIdentity = new LinkedHashMap<String, CbrMatch<CbrRecord>>();
        for (var m : retrieve(tenantId, Map.of())) {
            if (!filter.test(m)) {continue;}
            if (m.caseId() != null && m.caseId().startsWith(PREFIX + enc(caseType) + "/")) {
                String key = identityPrefix(m.caseId());
                byIdentity.merge(key, m, (a, b) -> version(a.caseId()) >= version(b.caseId()) ? a : b);
            } else {
                String key = prefix(legacyIdentity.apply(m));
                legacyByIdentity.merge(key, m, (a, b) -> a.storedAt() != null && b.storedAt() != null
                                                         && b.storedAt().isAfter(a.storedAt()) ? b : a);
            }
        }
        var result = new ArrayList<>(byIdentity.values());
        legacyByIdentity.forEach((k, m) -> {if (!byIdentity.containsKey(k)) {result.add(m);}});
        return List.copyOf(result);
    }

    /** Erases every version (current and superseded) of the identity the record belongs to. */
    public int eraseVersionsOf(CbrMatch<CbrRecord> match, String entityId, String tenantId) {
        if (match.caseId() == null || !match.caseId().startsWith(PREFIX)) {
            // A record without a caseId can only be erased together with the entity's others.
            return store.erase(new EraseRequest(entityId, domain, tenantId, match.caseId()));
        }
        String prefix = identityPrefix(match.caseId());
        int erased = 0;
        for (String id : currentCaseIds(prefix, tenantId)) {
            erased += store.erase(new EraseRequest(entityId, domain, tenantId, id));
        }
        for (var s : supersededFor(prefix, tenantId)) {
            erased += store.erase(new EraseRequest(entityId, domain, tenantId, s.caseId()));
        }
        return erased;
    }

    private void retire(String prefix, String entityId, String tenantId) {
        List<SupersessionStatus> superseded = new ArrayList<>(supersededFor(prefix, tenantId));
        if (superseded.size() <= KEEP_SUPERSEDED_VERSIONS) {return;}
        superseded.sort(Comparator.comparingLong((SupersessionStatus s) -> version(s.caseId())).reversed());
        for (var old : superseded.subList(KEEP_SUPERSEDED_VERSIONS, superseded.size())) {
            try {
                store.erase(new EraseRequest(entityId, domain, tenantId, old.caseId()));
            } catch (RuntimeException e) {
                LOG.log(Level.FINE, "Could not erase superseded state record " + old.caseId(), e);
            }
        }
    }

    private List<CbrMatch<CbrRecord>> retrieve(String tenantId, Map<String, FeatureValue> features) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), caseType, features, READ_BOUND)
                            .withMinSimilarity(0.0);
        return store.retrieveSimilar(query, CbrRecord.class);
    }

    private List<String> currentCaseIds(String prefix, String tenantId) {
        return store.findCaseIds(domain, caseType, Map.of(), tenantId).stream()
                    .filter(id -> id != null && id.startsWith(prefix))
                    .toList();
    }

    private List<SupersessionStatus> supersededFor(String prefix, String tenantId) {
        return store.findSupersededCases(domain, tenantId).stream()
                    .filter(s -> s.caseId() != null && s.caseId().startsWith(prefix))
                    .toList();
    }

    private String prefix(String identity) {
        return PREFIX + enc(caseType) + "/" + identity + VERSION_MARK;
    }

    private static String identityPrefix(String caseId) {
        int i = caseId.lastIndexOf(VERSION_MARK);
        return i < 0 ? caseId : caseId.substring(0, i + VERSION_MARK.length());
    }

    static long version(String caseId) {
        if (caseId == null) {return 0;}
        int i = caseId.lastIndexOf(VERSION_MARK);
        if (i < 0) {return 0;}
        try {
            return Long.parseLong(caseId.substring(i + VERSION_MARK.length()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
