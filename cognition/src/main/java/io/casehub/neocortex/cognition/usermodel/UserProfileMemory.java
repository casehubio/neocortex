package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.platform.api.path.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class UserProfileMemory {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock read when a stored record carries no {@code storedAt}. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private final CbrRecordStore cbrStore;
    private final MemoryDomain domain;
    private final String caseType;
    /** One current profile per (agent, subject); a new one supersedes the previous. */
    private final io.casehub.neocortex.cognition.memory.StateRecords records;

    public UserProfileMemory(CbrRecordStore cbrStore, UserModelConfig config) {
        this.cbrStore = cbrStore;
        this.domain = new MemoryDomain(config.memoryDomain());
        this.caseType = config.caseType();
        this.records = new io.casehub.neocortex.cognition.memory.StateRecords(cbrStore, domain, caseType);
    }

    private static String identity(String agentId, String subjectId) {
        return io.casehub.neocortex.cognition.memory.StateRecords.identity(agentId, subjectId);
    }

    private static String subjectOf(io.casehub.neocortex.memory.cbr.CbrMatch<CbrRecord> m) {
        return m.cbrRecord().features().get(UserProfileSchema.SUBJECT_ID)
                instanceof io.casehub.neocortex.memory.cbr.FeatureValue.StringVal sv ? sv.value() : null;
    }

    public void store(UserProfile profile) {
        var features = UserProfileSchema.toFeatures(profile);
        var summary = UserProfileSchema.toSummary(profile);
        var cbrCase = new CbrFeatureRecord(
                summary, "-", null, null, features, null, profile.agentId());
        records.store(cbrCase, identity(profile.agentId(), profile.subjectId()),
                      profile.agentId(), profile.tenantId());
    }

    public Optional<UserProfile> lookup(String agentId, String subjectId, String tenantId) {
        return records.current(identity(agentId, subjectId), tenantId,
                               Map.of(UserProfileSchema.SUBJECT_ID,
                                      io.casehub.neocortex.memory.cbr.FeatureValue.string(subjectId)),
                               s -> agentId.equals(s.cbrRecord().producerAgentId())
                                    && subjectId.equals(subjectOf(s)))
                      .map(s -> UserProfileSchema.fromCase(s, agentId, tenantId, clock.instant()));
    }

    /** The current profile of each subject this agent has one of. */
    public List<UserProfile> findByAgent(String agentId, String tenantId) {
        var profiles = new ArrayList<UserProfile>();
        for (var scored : records.currentAll(tenantId,
                                             s -> agentId.equals(s.cbrRecord().producerAgentId()),
                                             s -> identity(agentId, subjectOf(s)))) {
            profiles.add(UserProfileSchema.fromCase(scored, agentId, tenantId, clock.instant()));
        }
        return List.copyOf(profiles);
    }

    public void eraseSubject(String subjectId, String tenantId) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), caseType,
                        Map.of(UserProfileSchema.SUBJECT_ID,
                                io.casehub.neocortex.memory.cbr.FeatureValue.string(subjectId)), 100)
                .withMinSimilarity(0.0);

        var results = cbrStore.retrieveSimilar(query, CbrRecord.class);
        for (var scored : results) {
            var subjectFeature = scored.cbrRecord().features().get(UserProfileSchema.SUBJECT_ID);
            if (subjectFeature instanceof io.casehub.neocortex.memory.cbr.FeatureValue.StringVal sv
                    && subjectId.equals(sv.value())) {
                records.eraseVersionsOf(scored,
                        scored.cbrRecord().producerAgentId() != null
                                ? scored.cbrRecord().producerAgentId() : "unknown",
                        tenantId);
            }
        }
    }
}
