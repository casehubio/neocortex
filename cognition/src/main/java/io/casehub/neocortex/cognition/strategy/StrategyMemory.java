package io.casehub.neocortex.cognition.strategy;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.platform.api.path.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class StrategyMemory {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock read when a stored record carries no {@code storedAt}. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private final CbrRecordStore cbrStore;
    private final MemoryDomain domain;
    private final String profileCaseType;
    private final String engagementCaseType;

    public StrategyMemory(CbrRecordStore cbrStore, StrategyLearningConfig config) {
        this.cbrStore = cbrStore;
        this.domain = config.memoryDomain();
        this.profileCaseType = config.profileCaseType();
        this.engagementCaseType = config.engagementCaseType();
        this.profiles = new io.casehub.neocortex.cognition.memory.StateRecords(cbrStore, domain, profileCaseType);
    }

    /** One current strategy profile per agent; a new one supersedes the previous. */
    private final io.casehub.neocortex.cognition.memory.StateRecords profiles;

    public void store(StrategyProfile profile) {
        var features = StrategyProfileSchema.toFeatures(profile);
        var summary = StrategyProfileSchema.toSummary(profile);
        var cbrCase = new CbrFeatureRecord(
                summary, "-", null, null, features, null, profile.agentId());
        profiles.store(cbrCase, io.casehub.neocortex.cognition.memory.StateRecords.identity(profile.agentId()),
                       profile.agentId(), profile.tenantId());
    }

    public Optional<StrategyProfile> lookup(String agentId, String tenantId) {
        return profiles.current(io.casehub.neocortex.cognition.memory.StateRecords.identity(agentId), tenantId,
                                Map.of(StrategyProfileSchema.AGENT_ID, FeatureValue.string(agentId)),
                                s -> agentId.equals(s.cbrRecord().producerAgentId()))
                .map(s -> StrategyProfileSchema.fromCase(s, agentId, tenantId, clock.instant()));
    }

    public List<String> subjectInsights(String agentId, String subjectId,
                                         String tenantId) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                        Map.of("subjectId", FeatureValue.string(subjectId)), 50)
                .withMinSimilarity(0.0);
        var results = cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId);
        var insights = new ArrayList<String>();
        for (var scored : results) {
            if (!agentId.equals(scored.cbrRecord().producerAgentId())) continue;
            var features = scored.cbrRecord().features();
            var sv = features.get("subjectId");
            if (!(sv instanceof FeatureValue.StringVal s) || !subjectId.equals(s.value()))
                continue;

            double contRate = numberVal(features, "continuationRate", -1);
            double avgLen = numberVal(features, "avgResponseLength", -1);
            double sentiment = numberVal(features, "meanAffectShift", 0);

            if (contRate >= 0 || avgLen >= 0) {
                insights.add(String.format(
                        "With %s: engagement rate %.0f%%, avg response length %.0f, sentiment %+.2f",
                        subjectId, contRate * 100, avgLen, sentiment));
            }
        }
        return List.copyOf(insights);
    }

    public void storeEvidence(EngagementEvidence evidence) {
        var features = new java.util.LinkedHashMap<String, FeatureValue>();
        features.put("subjectId", FeatureValue.string(evidence.subjectId()));
        features.put("agentId", FeatureValue.string(evidence.agentId()));
        features.put("conversationTimestamp", FeatureValue.number((double) evidence.recordedAt().toEpochMilli()));
        features.put("turnCount", FeatureValue.number(evidence.turnCount()));
        features.put("avgResponseLength", FeatureValue.number(evidence.avgResponseLength()));
        features.put("continuationRate", FeatureValue.number(evidence.continuationRate()));
        features.put("meanAffectShift", FeatureValue.number(evidence.meanAffectShift()));
        for (var dim : evidence.dimensionSnapshots().entrySet()) {
            features.put("avgSnapshot_" + dim.getKey(), FeatureValue.number(dim.getValue()));
        }
        var summary = evidence.conversationSummary() != null
                      ? evidence.conversationSummary()
                      : "Interaction with " + evidence.subjectId() + " (" + evidence.turnCount() + " turns)";
        var cbrCase = new CbrFeatureRecord(summary, "-", null, null, Map.copyOf(features), null, evidence.agentId());
        cbrStore.store(cbrCase, engagementCaseType, evidence.agentId(), domain,
                       evidence.tenantId(), evidenceCaseId(evidence), Path.root());
    }

    /**
     * Stores the evidence and retires this agent's evidence recorded before {@code now - horizon}.
     *
     * <p>Engagement evidence is a record of something that happened: one record per
     * conversation, kept for as long as something still reads it. Its only reader, strategy
     * reflection, reads within the agent's evidence horizon (three of its derived CBR decay
     * half-lives, {@code StrategyLearningOrchestrator}); evidence older than that is never read
     * again and is erased. A null horizon (no derived defaults) keeps everything, as the reader
     * then does.
     */
    public void storeEvidence(EngagementEvidence evidence,
                              java.time.@org.jspecify.annotations.Nullable Duration horizon,
                              java.time.Instant now) {
        storeEvidence(evidence);
        if (horizon != null) {
            retireEvidenceBefore(evidence.agentId(), evidence.tenantId(), now.minus(horizon));
        }
    }

    /** Erases the agent's evidence recorded before {@code cutoff}; returns how many records went. */
    public int retireEvidenceBefore(String agentId, String tenantId, java.time.Instant cutoff) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                                Map.of(), io.casehub.neocortex.cognition.memory.StateRecords.READ_BOUND)
                            .withMinSimilarity(0.0);
        int erased = 0;
        for (var s : cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId)) {
            // A record without a caseId cannot be erased on its own (a null caseId erases all of the agent's).
            if (s.caseId() == null || !agentId.equals(s.cbrRecord().producerAgentId())) {continue;}
            double ts = numberVal(s.cbrRecord().features(), "conversationTimestamp", Double.NaN);
            if (!Double.isNaN(ts) && ts < cutoff.toEpochMilli()) {
                erased += cbrStore.erase(new EraseRequest(agentId, domain, tenantId, s.caseId()));
            }
        }
        return erased;
    }

    /** The occurrence: who, about whom, which conversation, when. */
    private String evidenceCaseId(EngagementEvidence e) {
        return "evidence/" + enc(engagementCaseType) + "/" + enc(e.agentId()) + "/" + enc(e.subjectId())
               + "/" + enc(e.conversationId() != null ? e.conversationId() : "")
               + "/" + e.recordedAt().toEpochMilli();
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }

    public int evidenceCount(String agentId, String tenantId) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                                Map.of(), 1000)
                            .withMinSimilarity(0.0);
        return (int) cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId).stream()
                             .filter(s -> agentId.equals(s.cbrRecord().producerAgentId()))
                             .count();
    }

    public List<EngagementEvidence> recentEvidence(String agentId, String tenantId, int limit) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                                Map.of(), limit)
                            .withMinSimilarity(0.0);
        var results = cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId);
        return results.stream()
                      .filter(s -> agentId.equals(s.cbrRecord().producerAgentId()))
                      .map(s -> toEvidence(s.cbrRecord(), agentId, tenantId))
                      .toList();
    }

    /** How many records to read before filtering to one agent, as a multiple of the limit asked for. */
    private static final int AGENT_FILTER_OVERFETCH = 10;

    /**
     * The agent's own most recent evidence, newest first, no older than {@code horizon}.
     *
     * <p>The plain form applied the limit before filtering to the agent, so other agents'
     * records used up the limit, and it returned whatever order the store gave. Experience
     * loses relevance with age at a rate that differs between people; the horizon is that rate
     * for this agent (its derived CBR temporal decay).
     *
     * @param horizon evidence older than this is left out; null keeps everything
     */
    public List<EngagementEvidence> recentEvidence(String agentId, String tenantId, int limit,
                                                   java.time.@org.jspecify.annotations.Nullable Duration horizon,
                                                   java.time.Instant now) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                                Map.of(), Math.max(limit, limit * AGENT_FILTER_OVERFETCH))
                            .withMinSimilarity(0.0);
        var cutoff = horizon != null ? now.minus(horizon) : null;
        return cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId).stream()
                       .filter(s -> agentId.equals(s.cbrRecord().producerAgentId()))
                       .map(s -> toEvidence(s.cbrRecord(), agentId, tenantId))
                       .filter(e -> cutoff == null || e.recordedAt() == null
                                    || !e.recordedAt().isBefore(cutoff))
                       .sorted(java.util.Comparator.comparing(
                               EngagementEvidence::recordedAt,
                               java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                       .limit(limit)
                       .toList();
    }

    private EngagementEvidence toEvidence(CbrRecord record, String agentId, String tenantId) {
        var features     = record.features();
        var subjectId    = features.get("subjectId") instanceof FeatureValue.StringVal sv ? sv.value() : "unknown";
        var dimSnapshots = new java.util.LinkedHashMap<String, Double>();
        for (var entry : features.entrySet()) {
            if (entry.getKey().startsWith("avgSnapshot_") && entry.getValue() instanceof FeatureValue.NumberVal nv) {
                dimSnapshots.put(entry.getKey().substring("avgSnapshot_".length()), nv.value());
            }
        }
        return new EngagementEvidence(
                agentId, subjectId, tenantId,
                null, record.problem().equals("-") ? null : record.problem(),
                (int) numberVal(features, "turnCount", 0),
                numberVal(features, "continuationRate", 0),
                numberVal(features, "avgResponseLength", 0),
                numberVal(features, "meanAffectShift", 0),
                Map.copyOf(dimSnapshots),
                java.time.Instant.ofEpochMilli((long) numberVal(features, "conversationTimestamp", 0)));
    }


    public void eraseAgent(String agentId, String tenantId) {
        profiles.current(io.casehub.neocortex.cognition.memory.StateRecords.identity(agentId), tenantId,
                         Map.of(StrategyProfileSchema.AGENT_ID, FeatureValue.string(agentId)),
                         s -> agentId.equals(s.cbrRecord().producerAgentId()))
                .ifPresent(m -> profiles.eraseVersionsOf(m, agentId, tenantId));
        eraseCases(agentId, tenantId, profileCaseType);
        eraseCases(agentId, tenantId, engagementCaseType);
    }

    public void eraseSubject(String subjectId, String tenantId) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), engagementCaseType,
                        Map.of("subjectId", FeatureValue.string(subjectId)), 100)
                .withMinSimilarity(0.0);
        var results = cbrStore.retrieveSimilar(query, CbrRecord.class);
        for (var scored : results) {
            var sv = scored.cbrRecord().features().get("subjectId");
            if (sv instanceof FeatureValue.StringVal s && subjectId.equals(s.value())) {
                cbrStore.erase(new EraseRequest(
                        scored.cbrRecord().producerAgentId() != null
                                ? scored.cbrRecord().producerAgentId() : "unknown",
                        domain, tenantId, scored.caseId()));
            }
        }
    }

    private void eraseCases(String agentId, String tenantId, String caseType) {
        var query = CbrQuery.of(tenantId, domain, Path.root(), caseType,
                        Map.of(), io.casehub.neocortex.cognition.memory.StateRecords.READ_BOUND)
                .withMinSimilarity(0.0);
        var results = cbrStore.retrieveSimilarProducedBy(query, CbrRecord.class, agentId);
        for (var scored : results) {
            if (agentId.equals(scored.cbrRecord().producerAgentId())) {
                cbrStore.erase(new EraseRequest(agentId, domain, tenantId,
                        scored.caseId()));
            }
        }
    }

    private static double numberVal(Map<String, FeatureValue> features,
                                     String key, double defaultVal) {
        var val = features.get(key);
        if (val instanceof FeatureValue.NumberVal nv) return nv.value();
        return defaultVal;
    }
}
