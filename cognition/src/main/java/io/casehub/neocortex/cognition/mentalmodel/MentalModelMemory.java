package io.casehub.neocortex.cognition.mentalmodel;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.platform.api.path.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MentalModelMemory implements MentalModelLookup {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock read when a stored record carries no {@code storedAt}. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private final CbrRecordStore cbrStore;
    private final MemoryDomain domain;
    private final String caseType;

    /** One current model per (agent, subject); a new one supersedes the previous. */
    private final io.casehub.neocortex.cognition.memory.StateRecords records;

    public MentalModelMemory(CbrRecordStore cbrStore, MentalModelConfig config) {
        this.cbrStore = cbrStore;
        this.domain = new MemoryDomain(config.memoryDomain());
        this.caseType = config.caseType();
        this.records = new io.casehub.neocortex.cognition.memory.StateRecords(cbrStore, domain, caseType);
    }

    private static String identity(String agentId, String subjectId) {
        return io.casehub.neocortex.cognition.memory.StateRecords.identity(agentId, subjectId);
    }

    private static String subjectOf(io.casehub.neocortex.memory.cbr.CbrMatch<CbrRecord> m) {
        return m.cbrRecord().features().get(MentalModelSchema.SUBJECT_ID)
                instanceof FeatureValue.StringVal sv ? sv.value() : null;
    }

    public void store(MentalModelSnapshot snapshot) {
        var features = MentalModelSchema.toFeatures(snapshot);
        var summary = MentalModelSchema.toSummary(snapshot);
        var cbrCase = new CbrFeatureRecord(
                summary, "-", null, null, features, null, snapshot.agentId());
        records.store(cbrCase, identity(snapshot.agentId(), snapshot.subjectId()),
                      snapshot.agentId(), snapshot.tenantId());
    }

    public Optional<MentalModelSnapshot> lookup(String agentId, String subjectId, String tenantId) {
        return records.current(identity(agentId, subjectId), tenantId,
                               Map.of(MentalModelSchema.SUBJECT_ID, FeatureValue.string(subjectId)),
                               s -> agentId.equals(s.cbrRecord().producerAgentId())
                                    && subjectId.equals(subjectOf(s)))
                      .map(s -> MentalModelSchema.fromCase(s, agentId, tenantId, clock.instant()));
    }

    /** The current model of each subject this agent has one of. */
    public List<MentalModelSnapshot> findByAgent(String agentId, String tenantId) {
        var snapshots = new ArrayList<MentalModelSnapshot>();
        for (var scored : records.currentAll(tenantId,
                                             s -> agentId.equals(s.cbrRecord().producerAgentId()),
                                             s -> identity(agentId, subjectOf(s)))) {
            snapshots.add(MentalModelSchema.fromCase(scored, agentId, tenantId, clock.instant()));
        }
        return List.copyOf(snapshots);
    }

    public void eraseSubject(String subjectId, String tenantId) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), caseType,
                        Map.of(MentalModelSchema.SUBJECT_ID,
                                FeatureValue.string(subjectId)), 100)
                .withMinSimilarity(0.0);

        var results = cbrStore.retrieveSimilar(query, CbrRecord.class);
        for (var scored : results) {
            var subjectFeature = scored.cbrRecord().features().get(MentalModelSchema.SUBJECT_ID);
            if (subjectFeature instanceof FeatureValue.StringVal sv
                    && subjectId.equals(sv.value())) {
                records.eraseVersionsOf(scored,
                        scored.cbrRecord().producerAgentId() != null
                                ? scored.cbrRecord().producerAgentId() : "unknown",
                        tenantId);
            }
        }
    }
}
