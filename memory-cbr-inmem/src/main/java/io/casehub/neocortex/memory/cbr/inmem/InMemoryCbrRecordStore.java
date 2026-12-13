package io.casehub.neocortex.memory.cbr.inmem;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordSummary;
import io.casehub.neocortex.memory.cbr.CbrRecordSchema;
import io.casehub.neocortex.memory.cbr.CbrRecordValidator;
import io.casehub.neocortex.memory.cbr.CbrFilter;
import io.casehub.neocortex.memory.cbr.CbrOutcome;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.CbrRetentionPolicy;
import io.casehub.neocortex.memory.cbr.CbrScanRequest;
import io.casehub.neocortex.memory.cbr.CbrScanResult;
import io.casehub.neocortex.memory.cbr.CbrSimilarityScorer;
import io.casehub.neocortex.memory.cbr.FeatureField;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.LbKeogh;
import io.casehub.neocortex.memory.cbr.RetrievalMode;
import io.casehub.neocortex.memory.cbr.SimilaritySpec;
import io.casehub.neocortex.memory.cbr.SupersessionStatus;
import io.casehub.neocortex.memory.cbr.WarpingConstraint;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Alternative
@Priority(2)
@ApplicationScoped
public class InMemoryCbrRecordStore implements CbrRecordStore,
        io.casehub.neocortex.cognitive.world.Snapshottable<io.casehub.neocortex.memory.cbr.CbrStoreSnapshot> {

    private final Map<String, CbrRecordSchema> schemas = new java.util.concurrent.ConcurrentSkipListMap<>();
    private final List<StoredCase>             cases   = new CopyOnWriteArrayList<>();
    private volatile java.time.Clock clock;
    private volatile io.casehub.neocortex.cognitive.world.IdSource ids;

    /** On the system clock, with random UUID ids. */
    public InMemoryCbrRecordStore() {
        this(java.time.Clock.systemUTC(), io.casehub.neocortex.cognitive.world.IdSource.randomUuid());
    }

    /**
     * With {@code clock} for every time the store stamps (stored, superseded, reinstated, purge cut-off)
     * and {@code ids} for its internal case ids.
     */
    public InMemoryCbrRecordStore(java.time.Clock clock, io.casehub.neocortex.cognitive.world.IdSource ids) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    public void setClock(java.time.Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void setIdSource(io.casehub.neocortex.cognitive.world.IdSource ids) {
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    @Override
    public void registerSchema(CbrRecordSchema schema) {
        schemas.put(schema.caseType(), schema);
    }

    public void clearCases() {
        cases.clear();
    }


    @Override
    public String store(CbrRecord cbrRecord, String caseType, String entityId, MemoryDomain domain,
                        String tenantId, String caseId, io.casehub.platform.api.path.Path scope) {
        CbrRecordSchema schema = schemas.get(caseType);
        if (schema != null) {
            CbrRecordValidator.validateStoreFeatures(cbrRecord.features(), schema);
        }
        java.util.Objects.requireNonNull(scope, "scope required");
        String id = ids.next();
        cases.add(new StoredCase(id, cbrRecord, caseType, entityId, domain, tenantId, caseId, clock.instant(), null, null, null, null, scope, null));
        return id;
    }

    @Override
    public String store(CbrRecord cbrRecord, String caseType, io.casehub.neocortex.memory.Subject subject, MemoryDomain domain,
                        String tenantId, String caseId, io.casehub.platform.api.path.Path scope,
                        io.casehub.platform.api.identity.PrincipalId principalId, java.util.Set<String> sharedWith) {
        return store(cbrRecord, caseType, subject.id(), domain, tenantId, caseId, scope);
    }

    /** One pass: every match is scored, the producer rule applied, then {@code topK}. */
    @Override
    public <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilarProducedBy(
            CbrQuery query, Class<C> caseClass, String producerAgentId) {
        java.util.Objects.requireNonNull(producerAgentId, "producerAgentId");
        return retrieveSimilar(query.withTopK(Integer.MAX_VALUE), caseClass).stream()
                .filter(m -> producerAgentId.equals(m.cbrRecord().producerAgentId()))
                .limit(query.topK())
                .toList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilar(CbrQuery query, Class<C> caseClass) {
        if (query.retrievalMode() == RetrievalMode.SEMANTIC_ONLY) {
            return List.of();
        }
        if (query.retrievalMode() == RetrievalMode.HYBRID && query.problem() != null) {
            java.util.logging.Logger.getLogger(getClass().getName())
                                    .warning("HYBRID mode degraded to FEATURE_ONLY — no EmbeddingModel available");
        }

        String queryCaseType = switch (query.caseTypeScope()) {
            case io.casehub.neocortex.memory.cbr.CaseTypeScope.Specific s -> s.caseType();
            case io.casehub.neocortex.memory.cbr.CaseTypeScope.AllInDomain a -> null;
        };

        CbrRecordSchema querySchema = queryCaseType != null ? schemas.get(queryCaseType) : null;

        if (queryCaseType != null && querySchema != null) {
            CbrRecordValidator.validateQueryFeatures(query.features(), querySchema);
        }
        if (!query.filters().isEmpty() && queryCaseType != null) {
            if (querySchema == null) {
                throw new IllegalStateException(
                        "Cannot apply structural filters: no schema registered for caseType '"
                        + queryCaseType + "'");
            }
            CbrRecordValidator.validateFilters(query.filters(), querySchema);
        }

        List<CbrMatch<C>> candidates = new ArrayList<>();
        for (StoredCase stored : cases) {
            if (!stored.tenantId().equals(query.tenantId())) {continue;}
            if (!stored.domain().equals(query.domain())) {continue;}
            if (queryCaseType != null && !stored.caseType().equals(queryCaseType)) {continue;}
            if (!isVisibleAtScope(stored.scope(), query.scope())) {continue;}
            if (query.notBefore() != null && stored.storedAt().isBefore(query.notBefore())) {continue;}
            if (stored.supersededAt() != null) {continue;}
            if (!caseClass.isInstance(stored.cbrRecord())) {continue;}

            CbrRecordSchema candidateSchema = queryCaseType != null
                                               ? querySchema
                                               : schemas.get(stored.caseType());

            if (!query.filters().isEmpty()) {
                if (candidateSchema == null) {continue;}
                if (!matchesFilters(stored.cbrRecord(), query.filters(), candidateSchema)) {continue;}
            }

            List<FeatureField.TimeSeries> dtwBandFields = candidateSchema == null ? List.of()
                                                                                  : candidateSchema.fields().stream()
                                                                                                   .filter(f -> f instanceof FeatureField.TimeSeries ts
                                                                                                                && ts.similaritySpec() instanceof SimilaritySpec.DtwSpec ds
                                                                                                                && ds.constraint() instanceof WarpingConstraint.SakoeChibaBand)
                                                                                                   .map(f -> (FeatureField.TimeSeries) f)
                                                                                                   .toList();

            double abandonCost = Double.POSITIVE_INFINITY;
            if (!dtwBandFields.isEmpty() && candidates.size() >= query.topK()) {
                double kthScore = candidates.get(query.topK() - 1).score();
                if (kthScore > 0) {
                    boolean pruned = false;
                    for (FeatureField.TimeSeries ts : dtwBandFields) {
                        int          windowSize = ((WarpingConstraint.SakoeChibaBand) ((SimilaritySpec.DtwSpec) ts.similaritySpec()).constraint()).windowSize();
                        FeatureValue queryTs    = query.features().get(ts.name());
                        FeatureValue caseTs     = stored.cbrRecord().features().get(ts.name());
                        if (queryTs instanceof FeatureValue.StructListVal qObs
                            && caseTs instanceof FeatureValue.StructListVal cObs) {
                            int maxLen = Math.max(qObs.items().size(), cObs.items().size());
                            abandonCost = (1.0 / kthScore - 1.0) * maxLen;
                            LbKeogh.Envelope env = LbKeogh.computeEnvelope(cObs.items(), ts, windowSize);
                            if (LbKeogh.lowerBound(qObs.items(), env, ts) > abandonCost) {
                                pruned = true;
                                break;
                            }
                        }
                    }
                    if (pruned) {continue;}
                }
            }

            CbrSimilarityScorer.SimilarityBreakdown breakdown = CbrSimilarityScorer.scoreDetailed(
                    query.features(), stored.cbrRecord().features(), query.weights(), candidateSchema, Map.of(),
                    abandonCost);

            double score = breakdown.score();
            if (score >= query.minSimilarity()) {
                candidates.add(new CbrMatch<>((C) stored.cbrRecord(), stored.caseId(), stored.caseType(),
                                              score, false, breakdown.featureSimilarities(), stored.storedAt(), stored.scope(), null));
                candidates.sort((a, b) -> Double.compare(b.score(), a.score()));
            }
        }

        List<CbrMatch<C>> results = candidates.size() <= query.topK()
                                         ? candidates
                                         : candidates.subList(0, query.topK());
        return Collections.unmodifiableList(new ArrayList<>(results));}

    @Override
    public int erase(EraseRequest request) {
        int before = cases.size();
        cases.removeIf(sc ->
                               sc.subjectId().equals(request.subject().id())
                               && sc.domain().equals(request.domain())
                               && sc.tenantId().equals(request.tenantId())
                               && (request.caseId() == null || request.caseId().equals(sc.caseId())));
        return before - cases.size();
    }

    @Override
    public int eraseEntity(String entityId, String tenantId) {
        int before = cases.size();
        cases.removeIf(sc ->
                               sc.subjectId().equals(entityId) && sc.tenantId().equals(tenantId));
        return before - cases.size();
    }

    @Override
    public int eraseSubject(io.casehub.neocortex.memory.Subject subject, String tenantId) {
        return eraseEntity(subject.id(), tenantId);
    }


    @Override
    public int eraseByScope(io.casehub.platform.api.path.Path scope, String tenantId) {
        java.util.Objects.requireNonNull(scope, "scope required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        int before = cases.size();
        cases.removeIf(sc -> sc.tenantId().equals(tenantId)
                             && (sc.scope().equals(scope) || scope.isAncestorOf(sc.scope())));
        return before - cases.size();
    }


    @Override
    public void recordOutcome(String caseId, CbrOutcome outcome, String tenantId) {
        recordOutcome(caseId, outcome, tenantId, null);
    }

    @Override
    public void recordOutcome(String caseId, CbrOutcome outcome, String tenantId, Double learningRateOverride) {
        for (int i = 0; i < cases.size(); i++) {
            StoredCase stored = cases.get(i);
            if (caseId.equals(stored.caseId()) && tenantId.equals(stored.tenantId())) {
                if (stored.lastOutcomeAt() != null
                    && !outcome.observedAt().isAfter(stored.lastOutcomeAt())) {
                    return;
                }
                double lr;
                if (learningRateOverride != null) {
                    lr = learningRateOverride;
                } else {
                    CbrRecordSchema schema = schemas.get(stored.caseType());
                    lr = (schema != null && schema.learningRate() != null)
                                ? schema.learningRate() : CbrOutcome.DEFAULT_LEARNING_RATE;
                }
                io.casehub.neocortex.cognitive.Confidence newConfidence = CbrOutcome.adjustConfidence(
                        stored.cbrRecord().confidence(), outcome.successRate(), lr);
                CbrRecord updated = stored.cbrRecord().withOutcome(
                        outcome.result().name(), newConfidence);
                cases.set(i, new StoredCase(stored.id(), updated, stored.caseType(),
                                            stored.subjectId(), stored.domain(), stored.tenantId(),
                                            stored.caseId(), stored.storedAt(), outcome.observedAt(),
                                            stored.supersededAt(), stored.supersedingCaseId(), stored.supersessionReason(),
                                            stored.scope(), stored.reinstatedAt()));
                return;
            }
        }}

    @Override
    public int purge(CbrRetentionPolicy policy) {
        int before = cases.size();
        if (policy.maxAgeDays() != null) {
            Instant cutoff = clock.instant().minus(java.time.Duration.ofDays(policy.maxAgeDays()));
            cases.removeIf(sc -> sc.tenantId().equals(policy.tenantId())
                                 && sc.domain().equals(policy.domain())
                                 && (policy.caseType() == null || sc.caseType().equals(policy.caseType()))
                                 && sc.storedAt().isBefore(cutoff));
        }
        if (policy.maxCasesPerType() != null) {
            var grouped = new java.util.LinkedHashMap<String, java.util.List<StoredCase>>();
            for (StoredCase sc : cases) {
                if (!sc.tenantId().equals(policy.tenantId()) || !sc.domain().equals(policy.domain())) {continue;}
                if (policy.caseType() != null && !sc.caseType().equals(policy.caseType())) {continue;}
                grouped.computeIfAbsent(sc.caseType(), k -> new java.util.ArrayList<>()).add(sc);
            }
            for (var entry : grouped.values()) {
                if (entry.size() > policy.maxCasesPerType()) {
                    entry.sort(java.util.Comparator.comparing(StoredCase::storedAt));
                    int excess = entry.size() - policy.maxCasesPerType();
                    for (int i = 0; i < excess; i++) {
                        cases.remove(entry.get(i));
                    }
                }
            }
        }
        if (policy.minTrustScore() != null) {
            cases.removeIf(sc -> sc.tenantId().equals(policy.tenantId())
                                 && sc.domain().equals(policy.domain())
                                 && (policy.caseType() == null || sc.caseType().equals(policy.caseType()))
                                 && sc.cbrRecord().trustScore() != null
                                 && sc.cbrRecord().trustScore() < policy.minTrustScore());
        }
        return before - cases.size();}

    @Override
    public java.util.Set<String> discoverTenants(io.casehub.neocortex.memory.MemoryDomain domain) {
        return cases.stream()
                    .filter(sc -> sc.domain().equals(domain))
                    .map(StoredCase::tenantId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public CbrScanResult scan(CbrScanRequest request) {
        boolean                pastCursor = request.cursor() == null;
        List<CbrRecordSummary> result     = new java.util.ArrayList<>();
        for (StoredCase sc : cases) {
            if (!sc.tenantId().equals(request.tenantId())) {continue;}
            if (!sc.domain().equals(request.domain())) {continue;}
            if (!sc.caseType().equals(request.caseType())) {continue;}
            if (!pastCursor) {
                if (sc.caseId().equals(request.cursor())) {pastCursor = true;}
                continue;
            }
            result.add(new CbrRecordSummary(
                    sc.caseId(), sc.subjectId(), sc.caseType(),
                    sc.cbrRecord().producerAgentId(), sc.cbrRecord().trustScore(), sc.storedAt()));
            if (result.size() >= request.limit()) {break;}
        }
        String nextCursor = result.size() >= request.limit() ? result.get(result.size() - 1).caseId() : null;
        return new CbrScanResult(result, nextCursor);
    }

    @Override
    public SupersessionStatus getSupersessionStatus(String caseId, String tenantId) {
        java.util.Objects.requireNonNull(caseId, "caseId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        for (StoredCase stored : cases) {
            if (caseId.equals(stored.caseId()) && tenantId.equals(stored.tenantId())) {
                if (stored.supersededAt() != null) {
                    return new SupersessionStatus(caseId, true, stored.supersededAt(),
                            stored.supersedingCaseId(), stored.supersessionReason(), stored.reinstatedAt());
                }
                return new SupersessionStatus(caseId, false, null, null, null, stored.reinstatedAt());
            }
        }
        return SupersessionStatus.NOT_SUPERSEDED;
    }

    @Override
    public List<SupersessionStatus> findSupersededCases(MemoryDomain domain, String tenantId) {
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        java.util.Objects.requireNonNull(domain, "domain required");
        List<SupersessionStatus> result = new ArrayList<>();
        for (StoredCase stored : cases) {
            if (stored.tenantId().equals(tenantId) && stored.domain().equals(domain)
                    && stored.supersededAt() != null) {
                result.add(new SupersessionStatus(stored.caseId(), true, stored.supersededAt(),
                        stored.supersedingCaseId(), stored.supersessionReason(), stored.reinstatedAt()));
            }
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public boolean supersede(String caseId, String supersedingCaseId, String reason, String tenantId) {
        Objects.requireNonNull(caseId, "caseId required");
        Objects.requireNonNull(tenantId, "tenantId required");
        for (int i = 0; i < cases.size(); i++) {
            StoredCase sc = cases.get(i);
            if (caseId.equals(sc.caseId()) && tenantId.equals(sc.tenantId())) {
                if (sc.supersededAt() != null) {
                    return false;
                }
                cases.set(i, sc.withSupersession(clock.instant(), supersedingCaseId, reason));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean reinstate(String caseId, String tenantId) {
        Objects.requireNonNull(caseId, "caseId required");
        Objects.requireNonNull(tenantId, "tenantId required");
        for (int i = 0; i < cases.size(); i++) {
            StoredCase sc = cases.get(i);
            if (caseId.equals(sc.caseId()) && tenantId.equals(sc.tenantId())) {
                if (sc.supersededAt() == null) {
                    return false;
                }
                cases.set(i, sc.withReinstatement(clock.instant()));
                return true;
            }
        }
        return false;
    }

    @Override
    public List<String> findCaseIds(MemoryDomain domain, String caseType, Map<String, CbrFilter> filters, String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId required");
        Objects.requireNonNull(domain, "domain required");
        Objects.requireNonNull(caseType, "caseType required");
        Objects.requireNonNull(filters, "filters required");

        CbrRecordSchema schema = schemas.get(caseType);
        if (!filters.isEmpty()) {
            if (schema == null) {
                throw new IllegalStateException(
                        "Cannot apply filters: no schema registered for caseType '" + caseType + "'");
            }
            CbrRecordValidator.validateFilters(filters, schema);
        }

        List<String> result = new ArrayList<>();
        for (StoredCase stored : cases) {
            if (!stored.tenantId().equals(tenantId)) continue;
            if (!stored.domain().equals(domain)) continue;
            if (!stored.caseType().equals(caseType)) continue;
            if (stored.supersededAt() != null) continue;
            if (!filters.isEmpty() && !matchesFilters(stored.cbrRecord(), filters, schema)) continue;
            result.add(stored.caseId());
        }
        return result;
    }

    @Override
    public int supersedeMatching(MemoryDomain domain, String caseType, Map<String, CbrFilter> filters, String reason, String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId required");
        Objects.requireNonNull(domain, "domain required");
        Objects.requireNonNull(caseType, "caseType required");
        Objects.requireNonNull(filters, "filters required");

        CbrRecordSchema schema = schemas.get(caseType);
        if (!filters.isEmpty()) {
            if (schema == null) {
                throw new IllegalStateException(
                        "Cannot apply filters: no schema registered for caseType '" + caseType + "'");
            }
            CbrRecordValidator.validateFilters(filters, schema);
        }

        int count = 0;
        for (int i = 0; i < cases.size(); i++) {
            StoredCase stored = cases.get(i);
            if (!stored.tenantId().equals(tenantId)) continue;
            if (!stored.domain().equals(domain)) continue;
            if (!stored.caseType().equals(caseType)) continue;
            if (stored.supersededAt() != null) continue;
            if (!filters.isEmpty() && !matchesFilters(stored.cbrRecord(), filters, schema)) continue;
            cases.set(i, stored.withSupersession(clock.instant(), null, reason));
            count++;
        }
        return count;
    }

    @Override
    public int supersedeAll(Collection<String> caseIds, String reason, String tenantId) {
        Objects.requireNonNull(caseIds, "caseIds required");
        Objects.requireNonNull(tenantId, "tenantId required");
        int count = 0;
        for (String caseId : caseIds) {
            if (supersede(caseId, null, reason, tenantId)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public int reinstateMatching(MemoryDomain domain, String caseType, Map<String, CbrFilter> filters, String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId required");
        Objects.requireNonNull(domain, "domain required");
        Objects.requireNonNull(caseType, "caseType required");
        Objects.requireNonNull(filters, "filters required");

        CbrRecordSchema schema = schemas.get(caseType);
        if (!filters.isEmpty()) {
            if (schema == null) {
                throw new IllegalStateException(
                        "Cannot apply filters: no schema registered for caseType '" + caseType + "'");
            }
            CbrRecordValidator.validateFilters(filters, schema);
        }

        int count = 0;
        for (int i = 0; i < cases.size(); i++) {
            StoredCase stored = cases.get(i);
            if (!stored.tenantId().equals(tenantId)) continue;
            if (!stored.domain().equals(domain)) continue;
            if (!stored.caseType().equals(caseType)) continue;
            if (stored.supersededAt() == null) continue;
            if (!filters.isEmpty() && !matchesFilters(stored.cbrRecord(), filters, schema)) continue;
            cases.set(i, stored.withReinstatement(clock.instant()));
            count++;
        }
        return count;
    }

    @Override
    public int reinstateAll(Collection<String> caseIds, String tenantId) {
        Objects.requireNonNull(caseIds, "caseIds required");
        Objects.requireNonNull(tenantId, "tenantId required");
        int count = 0;
        for (String caseId : caseIds) {
            if (reinstate(caseId, tenantId)) {
                count++;
            }
        }
        return count;
    }


    // --- save point ---

    @Override
    public Class<io.casehub.neocortex.memory.cbr.CbrStoreSnapshot> snapshotType() {
        return io.casehub.neocortex.memory.cbr.CbrStoreSnapshot.class;
    }

    /** The tenant's cases in storage order, superseded ones included, and every registered schema. */
    @Override
    public synchronized io.casehub.neocortex.memory.cbr.CbrStoreSnapshot snapshot(String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId");
        var out = new ArrayList<io.casehub.neocortex.memory.cbr.CbrStoreSnapshot.Case>();
        for (StoredCase sc : cases) {
            if (!sc.tenantId().equals(tenantId)) {continue;}
            out.add(new io.casehub.neocortex.memory.cbr.CbrStoreSnapshot.Case(sc.id(), sc.cbrRecord(), sc.caseType(),
                    sc.subjectId(), sc.domain().name(), sc.caseId(), sc.storedAt(), sc.lastOutcomeAt(),
                    sc.supersededAt(), sc.supersedingCaseId(), sc.supersessionReason(), sc.scope(), sc.reinstatedAt()));
        }
        return new io.casehub.neocortex.memory.cbr.CbrStoreSnapshot(tenantId,
                io.casehub.neocortex.cognitive.world.IdSource.positionOf(ids), List.copyOf(schemas.values()), out);
    }

    /**
     * Replaces the tenant's cases with the snapshot's (in its order, after the other tenants'),
     * registers its schemas and moves the id sequence to the saved position. Records are immutable
     * values, so the store and the snapshot share no mutable structure.
     */
    @Override
    public synchronized void restore(io.casehub.neocortex.memory.cbr.CbrStoreSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        String tenantId = snapshot.tenantId();
        var held = new ArrayList<String>();
        for (StoredCase sc : cases) {if (!sc.tenantId().equals(tenantId)) {held.add(sc.id());}}
        var heldSet = new java.util.HashSet<>(held);
        var restored = new ArrayList<StoredCase>();
        for (var c : snapshot.cases()) {
            if (heldSet.contains(c.id())) {
                throw new IllegalArgumentException("CBR case id " + c.id() + " belongs to another tenant");
            }
            restored.add(new StoredCase(c.id(), c.record(), c.caseType(), c.subjectId(), new MemoryDomain(c.domain()),
                    tenantId, c.caseId(), c.storedAt(), c.lastOutcomeAt(), c.supersededAt(), c.supersedingCaseId(),
                    c.supersessionReason(), c.scope(), c.reinstatedAt()));
        }
        cases.removeIf(sc -> sc.tenantId().equals(tenantId));
        cases.addAll(restored);
        for (var schema : snapshot.schemas()) {schemas.put(schema.caseType(), schema);}
        io.casehub.neocortex.cognitive.world.IdSource.seek(ids, snapshot.idPosition(), held);
    }

    @SuppressWarnings("unchecked")
    private boolean matchesFilters(CbrRecord storedCase, Map<String, CbrFilter> filters,
                                   CbrRecordSchema schema) {
        if (filters.isEmpty()) {return true;}
        for (var entry : filters.entrySet()) {
            String       fieldName   = entry.getKey();
            CbrFilter    filter      = entry.getValue();
            FeatureValue storedValue = storedCase.features().get(fieldName);
            if (storedValue == null) {return false;}

            FeatureField field = CbrRecordValidator.findField(schema, fieldName);

            if (!matchesSingleFilter(storedValue, filter, field)) {return false;}
        }
        return true;
    }

    private boolean matchesSingleFilter(FeatureValue storedValue, CbrFilter filter, FeatureField field) {
        return switch (filter) {
            case CbrFilter.Contains c -> (storedValue instanceof FeatureValue.StringListVal sl && sl.values().contains(c.value()))
                    || (storedValue instanceof FeatureValue.StringVal sv && sv.value().equals(c.value()));
            case CbrFilter.ContainsAll ca -> storedValue instanceof FeatureValue.StringListVal sl && sl.values().containsAll(ca.values());
            case CbrFilter.ContainsAny ca -> (storedValue instanceof FeatureValue.StringListVal sl && ca.values().stream().anyMatch(sl.values()::contains))
                    || (storedValue instanceof FeatureValue.StringVal sv && ca.values().contains(sv.value()));
            case CbrFilter.NotContains nc -> storedValue instanceof FeatureValue.StringListVal sl && !sl.values().contains(nc.value());
            case CbrFilter.NotContainsAny nca -> storedValue instanceof FeatureValue.StringListVal sl && nca.values().stream().noneMatch(sl.values()::contains);
            case CbrFilter.ContainsRange cr -> storedValue instanceof FeatureValue.NumberListVal nl && nl.values().stream()
                                                                                                         .anyMatch(n -> n >= cr.range().min() && n <= cr.range().max());
            case CbrFilter.HasMatch hm -> matchesHasMatch(storedValue, hm, field);
            case CbrFilter.AllOf allOf -> {
                for (CbrFilter inner : allOf.filters()) {
                    if (!matchesSingleFilter(storedValue, inner, field)) {yield false;}
                }
                yield true;
            }
        };
    }

    private boolean matchesHasMatch(FeatureValue storedValue, CbrFilter.HasMatch hm, FeatureField field) {
        if (field instanceof FeatureField.ObjectList) {
            if (!(storedValue instanceof FeatureValue.StructListVal sl)) {return false;}
            return sl.items().stream().anyMatch(item -> allSubFieldsMatch(item, hm.subFields()));
        } else {
            if (!(storedValue instanceof FeatureValue.StructVal sv)) {return false;}
            return allSubFieldsMatch(sv.fields(), hm.subFields());
        }
    }

    private boolean allSubFieldsMatch(Map<String, FeatureValue> stored, Map<String, FeatureValue> subFields) {
        for (var sub : subFields.entrySet()) {
            FeatureValue storedVal = stored.get(sub.getKey());
            if (storedVal == null) {return false;}
            FeatureValue queryVal = sub.getValue();
            if (queryVal instanceof FeatureValue.RangeVal range) {
                if (!(storedVal instanceof FeatureValue.NumberVal sn)) {return false;}
                if (sn.value() < range.min() || sn.value() > range.max()) {return false;}
            } else if (queryVal instanceof FeatureValue.NumberVal qn) {
                if (!(storedVal instanceof FeatureValue.NumberVal sn)) {return false;}
                if (Double.compare(qn.value(), sn.value()) != 0) {return false;}
            } else {
                if (!queryVal.equals(storedVal)) {return false;}
            }
        }
        return true;
    }


    private static boolean isVisibleAtScope(io.casehub.platform.api.path.Path storedScope,
                                            io.casehub.platform.api.path.Path queryScope) {
        return storedScope.equals(queryScope) || storedScope.isAncestorOf(queryScope);
    }

    private record StoredCase(
            String id, CbrRecord cbrRecord, String caseType, String subjectId, MemoryDomain domain,
            String tenantId, String caseId, Instant storedAt, Instant lastOutcomeAt,
            Instant supersededAt, String supersedingCaseId, String supersessionReason,
            io.casehub.platform.api.path.Path scope, Instant reinstatedAt
    ) {
        StoredCase withSupersession(Instant supersededAt, String supersedingCaseId, String supersessionReason) {
            return new StoredCase(id, cbrRecord, caseType, subjectId, domain, tenantId, caseId, storedAt, lastOutcomeAt,
                                  supersededAt, supersedingCaseId, supersessionReason, scope, null);
        }
        StoredCase withReinstatement(Instant reinstatedAt) {
            return new StoredCase(id, cbrRecord, caseType, subjectId, domain, tenantId, caseId, storedAt, lastOutcomeAt,
                                  null, null, null, scope, reinstatedAt);
        }
    }
}
