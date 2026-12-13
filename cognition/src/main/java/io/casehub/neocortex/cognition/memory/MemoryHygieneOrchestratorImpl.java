package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.ScopeDecay;
import io.casehub.neocortex.memory.cbr.TemporalDecay;
import io.casehub.platform.api.path.Path;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Memory hygiene for one agent at a time, on the pipeline clock.
 *
 * <p><b>Experience memories</b> (constructed with a {@link CaseMemoryStore} and an
 * {@link ExperienceRetention}): each {@link #tick} retires the agent's experience memories that no
 * registered reader can still read, as {@link ExperienceRetention} describes. When the store declares
 * {@link io.casehub.neocortex.memory.MemoryCapability#SUPERSESSION}, retiring supersedes the memory
 * with reason {@link #RETIREMENT_REASON}: it keeps its id, text, attributes, affect and created time,
 * default queries and scans leave it out, the store's supersession status is the audit trail (when,
 * why), and {@link #reinstate} restores it unchanged under the same id. A store without supersession
 * gets the older path: the memory is moved into {@link #RETIRED_DOMAIN} with who retired it, when and
 * why ({@link #RETIRED_FROM}, {@link #RETIRED_AT}, {@link #RETIRED_REASON},
 * {@link #ORIGINAL_CREATED_AT}) and erased from the experience domain, and {@link #reinstate} moves it
 * back under a new id. Readers of the experience domain see the same memories on either path.
 * Formative memories and goal-surfacing events (which the surfacing aggregation reads in full) are
 * never retired.
 *
 * <p><b>CBR records</b> (constructed with a {@link CbrRecordStore} and case types): records whose
 * retention score falls below the threshold are superseded, and similar survivors are consolidated
 * through the {@link ConsolidationSummariser}. The pipeline builder does not wire this part; state
 * records and evidence in the CBR store are bounded by {@code StateRecords} and their own writers.
 *
 * <p>Ticks for one agent are serialised by a lock per agent; different agents run concurrently.
 */
public class MemoryHygieneOrchestratorImpl implements MemoryHygieneOrchestrator,
        io.casehub.neocortex.cognitive.world.Snapshottable<MemoryHygieneOrchestratorImpl.Saved> {

    /** The knowledge-gap summary of each of the tenant's agents after its last hygiene tick. */
    public record Saved(String tenantId, java.util.Map<String, KnowledgeGapSummary> gaps) {
        public Saved {
            gaps = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(gaps));
        }
    }

    @Override
    public Class<Saved> snapshotType() {return Saved.class;}

    @Override
    public Saved snapshot(String tenantId) {
        String suffix = ":" + tenantId;
        var gaps = new java.util.TreeMap<String, KnowledgeGapSummary>();
        gapStates.forEach((k, v) -> {
            if (k.endsWith(suffix)) {gaps.put(k.substring(0, k.length() - suffix.length()), v);}
        });
        return new Saved(tenantId, gaps);
    }

    @Override
    public void restore(Saved saved) {
        String suffix = ":" + saved.tenantId();
        gapStates.keySet().removeIf(k -> k.endsWith(suffix));
        saved.gaps().forEach((agentId, summary) -> gapStates.put(agentId + suffix, summary));
    }


    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private static final Logger LOG = Logger.getLogger(MemoryHygieneOrchestratorImpl.class.getName());
    static final double LOW_RETENTION_THRESHOLD = 0.3;
    static final String EVICTION_REASON = "hygiene-retention";

    /** Domain retired experience memories are moved to when the store cannot supersede. */
    public static final io.casehub.neocortex.memory.MemoryDomain RETIRED_DOMAIN =
            new io.casehub.neocortex.memory.MemoryDomain("experience-retired");
    /** On a retired memory: the id it had in the experience domain. */
    public static final String RETIRED_FROM = "retired-from-id";
    /** On a retired memory: when it was retired, on the pipeline clock (ISO-8601). */
    public static final String RETIRED_AT = "retired-at";
    /** On a retired memory: why. */
    public static final String RETIRED_REASON = "retired-reason";
    /** On a retired or reinstated memory: when the original experience was recorded. */
    public static final String ORIGINAL_CREATED_AT = "original-created-at";
    /** On a reinstated memory: the id the experience had before it was retired. */
    public static final String REINSTATED_FROM = "reinstated-from-id";
    /** Supersession reason of a retired experience; {@link #reinstate} reinstates only memories with this reason. */
    public static final String RETIREMENT_REASON = "hygiene-retention: no reader can still read it";
    /** Read by the surfacing aggregation in full: never retired. */
    static final String COGNITIVE_EVENT = "cognitive-event";
    private static final int SCAN_PAGE = 500;

    private final @org.jspecify.annotations.Nullable CbrRecordStore store;
    private final @org.jspecify.annotations.Nullable CaseMemoryStoreRef experiences;
    private final ConfidenceScorer confidenceScorer;
    private final TemporalDecay temporalDecay;
    private final ScopeDecay scopeDecay;
    private final ConsolidationSummariser summariser;
    private final MemoryDomain domain;
    private final List<String> caseTypes;
    private final RetentionConfigSupplier configSupplier;
    private final int consolidationBatchSize;
    private final double crossLinkSimilarityThreshold;
    private final Consumer<HygieneEvent> eventSink;

    /** The registered readers of CBR records; none unless the constructor that takes them was used. */
    private List<CbrRecordReader> cbrReaders = List.of();

    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, KnowledgeGapSummary> gapStates = new ConcurrentHashMap<>();

    public MemoryHygieneOrchestratorImpl(
            CbrRecordStore store,
            ConfidenceScorer confidenceScorer,
            TemporalDecay temporalDecay,
            ScopeDecay scopeDecay,
            ConsolidationSummariser summariser,
            MemoryDomain domain,
            List<String> caseTypes,
            RetentionConfigSupplier configSupplier,
            int consolidationBatchSize,
            double crossLinkSimilarityThreshold,
            Consumer<HygieneEvent> eventSink) {
        this.store = store;
        this.confidenceScorer = confidenceScorer;
        this.temporalDecay = temporalDecay;
        this.scopeDecay = scopeDecay;
        this.summariser = summariser;
        this.domain = domain;
        this.caseTypes = List.copyOf(caseTypes);
        this.configSupplier = configSupplier;
        this.consolidationBatchSize = consolidationBatchSize;
        this.crossLinkSimilarityThreshold = crossLinkSimilarityThreshold;
        this.eventSink = eventSink;
        this.experiences = null;
    }

    /**
     * CBR-record hygiene that respects the readers of the records: a record any of {@code readers} can still
     * retrieve is neither evicted nor merged away ({@link CbrRecordReader}; the pipeline's own readers are
     * {@link CbrRecordReaders#pipeline}). The constructor without readers registers none, so it protects
     * nothing.
     */
    public MemoryHygieneOrchestratorImpl(
            CbrRecordStore store,
            ConfidenceScorer confidenceScorer,
            TemporalDecay temporalDecay,
            ScopeDecay scopeDecay,
            ConsolidationSummariser summariser,
            MemoryDomain domain,
            List<String> caseTypes,
            RetentionConfigSupplier configSupplier,
            int consolidationBatchSize,
            double crossLinkSimilarityThreshold,
            Consumer<HygieneEvent> eventSink,
            List<? extends CbrRecordReader> readers) {
        this(store, confidenceScorer, temporalDecay, scopeDecay, summariser, domain, caseTypes, configSupplier,
             consolidationBatchSize, crossLinkSimilarityThreshold, eventSink);
        this.cbrReaders = List.copyOf(readers);
    }

    /** The store of experience memories and how to retire them. */
    private record CaseMemoryStoreRef(io.casehub.neocortex.memory.CaseMemoryStore store, ExperienceRetention retention) {}

    /**
     * Hygiene of experience memories only: retires what no reader in {@code retention} can still
     * read (see the class description).
     *
     * @param experiences    the case memory store holding the experience domain
     * @param retention      readers, half-life and pass size
     * @param configSupplier retention threshold per agent
     * @param eventSink      receives a {@link HygieneEvent.MemoryEvicted} per retired memory
     * @param clock          the pipeline clock
     */
    public MemoryHygieneOrchestratorImpl(io.casehub.neocortex.memory.CaseMemoryStore experiences,
                                         ExperienceRetention retention,
                                         RetentionConfigSupplier configSupplier,
                                         Consumer<HygieneEvent> eventSink,
                                         java.time.Clock clock) {
        this.store = null;
        this.confidenceScorer = (m, now) -> 0.0;
        this.temporalDecay = new TemporalDecay.HalfLife(retention.halfLife());
        this.scopeDecay = null;
        this.summariser = texts -> "";
        this.domain = io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN;
        this.caseTypes = List.of();
        this.configSupplier = java.util.Objects.requireNonNull(configSupplier, "configSupplier");
        this.consolidationBatchSize = 0;
        this.crossLinkSimilarityThreshold = 1.0;
        this.eventSink = java.util.Objects.requireNonNull(eventSink, "eventSink");
        this.experiences = new CaseMemoryStoreRef(java.util.Objects.requireNonNull(experiences, "experiences"),
                                                  java.util.Objects.requireNonNull(retention, "retention"));
        setClock(clock);
    }

    /** The experience readers and retention this orchestrator applies, or null when it has none. */
    public @org.jspecify.annotations.Nullable ExperienceRetention experienceRetention() {
        return experiences != null ? experiences.retention() : null;
    }

    @Override
    public void tick(String agentId, String tenantId) {
        doTick(agentId, tenantId);
    }

    @Override
    public KnowledgeGapSummary knowledgeGaps(String agentId, String tenantId) {
        var summary = gapStates.get(agentId + ":" + tenantId);
        return summary != null ? summary : KnowledgeGapSummary.empty();
    }

    @Override
    public KnowledgeGapSummary tenantGapSummary(String tenantId) {
        String suffix   = ":" + tenantId;
        int    totalLow = 0, totalGroups = 0, totalScored = 0;
        for (var entry : gapStates.entrySet()) {
            if (entry.getKey().endsWith(suffix)) {
                var s = entry.getValue();
                totalLow += s.lowRetentionCount();
                totalGroups += s.consolidationGroups();
                totalScored += s.totalScored();
            }
        }
        if (totalScored == 0) {return KnowledgeGapSummary.empty();}
        return new KnowledgeGapSummary(totalLow, totalGroups, totalScored);
    }


    HygieneTick doTick(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        var lock = tickLocks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return doTickInternal(agentId, tenantId);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Memory hygiene tick failed for " + agentId, e);
            return new HygieneTick.Failed(e.getMessage());
        } finally {
            lock.unlock();
        }
    }

    private HygieneTick doTickInternal(String agentId, String tenantId) {
        var retentionConfig = configSupplier.current(tenantId, agentId);
        var now = clock.instant();
        var allScores = new ArrayList<RetentionScore>();
        int totalEvicted = 0;
        int totalConsolidated = 0;

        if (experiences != null) {
            totalEvicted += retireExperiences(agentId, tenantId, retentionConfig, now, allScores);
        }

        for (var caseType : store == null ? List.<String>of() : caseTypes) {
            var query = CbrQuery.of(tenantId, domain, Path.root(), caseType,
                            Map.of(), consolidationBatchSize)
                    .withMinSimilarity(0.0);
            List<CbrMatch<CbrRecord>> memories = store.retrieveSimilar(query, CbrRecord.class);

            var agentMemories = memories.stream()
                    .filter(m -> agentId.equals(m.cbrRecord().producerAgentId()))
                    .toList();

            if (agentMemories.isEmpty()) continue;

            var scored = agentMemories.stream()
                    .map(m -> RetentionScore.compute(
                            m.caseId(),
                            entityId(m),
                            confidenceScorer.score(m, now),
                            temporalDecay.factor(m.storedAt(), now),
                            0.0,
                            m.cbrRecord().trustScore() != null ? m.cbrRecord().trustScore() : 1.0,
                            retentionConfig))
                    .toList();

            allScores.addAll(scored);

            // A record a registered reader can still retrieve is scored (it counts in the knowledge
            // gaps) and is neither evicted nor merged away: the rule experience hygiene applies.
            var held = heldByAReader(agentMemories, caseType, tenantId, now);

            var toEvict = scored.stream()
                    .filter(s -> s.composite() < retentionConfig.retentionThreshold())
                    .filter(s -> !held.contains(s.caseId()))
                    .toList();

            for (var eviction : toEvict) {
                // Forgetting makes a memory unreachable; it does not destroy it. Superseding keeps
                // it out of retrieval while leaving an audit trail and a way back, and physical
                // deletion stays with the store's own retention policy.
                store.supersede(eviction.caseId(), null, EVICTION_REASON, tenantId);
                eventSink.accept(new HygieneEvent.MemoryEvicted(eviction.caseId(), eviction));
            }
            totalEvicted += toEvict.size();

            var survivorIds = scored.stream()
                    .filter(s -> s.composite() >= retentionConfig.retentionThreshold())
                    .map(RetentionScore::caseId)
                    .collect(java.util.stream.Collectors.toSet());
            var survivors = agentMemories.stream()
                    .filter(m -> survivorIds.contains(m.caseId()))
                    .filter(m -> !held.contains(m.caseId()))
                    .toList();

            totalConsolidated += consolidate(survivors, tenantId, caseType);
        }

        if (allScores.isEmpty()) {
            gapStates.put(agentId + ":" + tenantId, KnowledgeGapSummary.empty());
            return new HygieneTick.Idle("no memories for agent");
        }

        int lowRetention = (int) allScores.stream()
                .filter(s -> s.composite() < LOW_RETENTION_THRESHOLD).count();
        gapStates.put(agentId + ":" + tenantId,
                new KnowledgeGapSummary(lowRetention, totalConsolidated, allScores.size()));

        return new HygieneTick.Completed(totalConsolidated, totalEvicted, allScores.size(), allScores);
    }

    /** The case ids, among {@code records} of {@code caseType}, that a registered reader can still retrieve. */
    private java.util.Set<String> heldByAReader(List<CbrMatch<CbrRecord>> records, String caseType,
                                                String tenantId, Instant now) {
        var reading = cbrReaders.stream()
                                .filter(r -> r.reads(domain, caseType))
                                .map(r -> r.canStillRetrieve(tenantId, now))
                                .toList();
        if (reading.isEmpty()) {return java.util.Set.of();}
        var held = new java.util.HashSet<String>();
        for (var m : records) {
            if (reading.stream().anyMatch(p -> p.test(m))) {held.add(m.caseId());}
        }
        return held;
    }

    /**
     * Retires the agent's experience memories that no reader can still read and whose retention score
     * is below the threshold; returns how many. Adds the score of every eligible memory to
     * {@code scores}.
     */
    private int retireExperiences(String agentId, String tenantId, RetentionConfig retentionConfig,
                                  Instant now, List<RetentionScore> scores) {
        var mem = experiences.store();
        var retention = experiences.retention();
        var caps = mem.capabilities();
        boolean supersede = caps.contains(io.casehub.neocortex.memory.MemoryCapability.SUPERSESSION);
        if (!caps.contains(io.casehub.neocortex.memory.MemoryCapability.SCAN)
            || !(supersede || caps.contains(io.casehub.neocortex.memory.MemoryCapability.ERASE_BY_ID))) {
            return 0;
        }
        // The agent's experiences, oldest first.
        var own = new ArrayList<io.casehub.neocortex.memory.Memory>();
        String after = null;
        while (true) {
            var page = mem.scan(new io.casehub.neocortex.memory.MemoryScanRequest(
                    tenantId, io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN.name(),
                    null, null, SCAN_PAGE, after));
            for (var m : page) {
                if (m.subject() != null && agentId.equals(m.subject().id())) {own.add(m);}
            }
            if (page.size() < SCAN_PAGE) {break;}
            after = page.get(page.size() - 1).memoryId();
        }
        int keepNewest = retention.keepNewest();
        if (own.size() <= keepNewest) {return 0;}
        var cutoff = now.minus(retention.horizon(agentId, tenantId));
        var needs = retention.readers().stream().map(r -> r.needsForPass(tenantId)).toList();

        var eligible = new ArrayList<RetentionScore>();
        var byId = new HashMap<String, io.casehub.neocortex.memory.Memory>();
        for (var m : own.subList(0, own.size() - keepNewest)) {
            if (m.createdAt() == null || !m.createdAt().isBefore(cutoff)) {continue;}
            if ("formative".equals(m.attributes().get(io.casehub.neocortex.memory.experience.ExperienceAttributeKeys.EVENT_TYPE))) {continue;}
            if (m.attributes().containsKey(COGNITIVE_EVENT)) {continue;}
            if (needs.stream().anyMatch(p -> p.test(m))) {continue;}
            double importance = m.arousal() != null && Double.isFinite(m.arousal())
                                ? Math.min(1.0, Math.abs(m.arousal())) : 0.0;
            var score = RetentionScore.compute(m.memoryId(), agentId, importance,
                                               temporalDecay.factor(m.createdAt(), now), 0.0, 1.0, retentionConfig);
            eligible.add(score);
            byId.put(m.memoryId(), m);
        }
        scores.addAll(eligible);
        var toRetire = eligible.stream()
                               .filter(s -> s.composite() < retentionConfig.retentionThreshold())
                               .sorted(java.util.Comparator.comparingDouble(RetentionScore::composite)
                                                           .thenComparing(RetentionScore::caseId))
                               .limit(retention.maxPerPass())
                               .toList();
        int retired = 0;
        for (var score : toRetire) {
            var m = byId.get(score.caseId());
            try {
                if (supersede) {
                    if (mem.supersede(m.memoryId(), null, RETIREMENT_REASON, tenantId)) {
                        eventSink.accept(new HygieneEvent.MemoryEvicted(m.memoryId(), score));
                        retired++;
                    }
                    continue;
                }
                var attrs = new HashMap<>(m.attributes());
                attrs.put(RETIRED_FROM, m.memoryId());
                attrs.put(RETIRED_AT, now.toString());
                attrs.put(RETIRED_REASON, RETIREMENT_REASON);
                attrs.putIfAbsent(ORIGINAL_CREATED_AT, m.createdAt().toString());
                mem.store(new io.casehub.neocortex.memory.MemoryInput(
                        m.subject(), RETIRED_DOMAIN, tenantId, m.caseId(), m.text(), attrs,
                        m.confidence(), m.pleasure(), m.arousal(), m.dominance(), m.principalId(), m.sharedWith()));
                mem.eraseById(m.memoryId(), m.subject(), tenantId);
                eventSink.accept(new HygieneEvent.MemoryEvicted(m.memoryId(), score));
                retired++;
            } catch (SecurityException e) {
                throw e;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Retiring experience " + m.memoryId() + " failed", e);
            }
        }
        return retired;
    }

    /**
     * Brings a retired experience back and returns its memory id. A memory retired by supersession is
     * reinstated unchanged and keeps its id, so the returned id is {@code retiredMemoryId}. A memory retired
     * by the fallback move is moved back into the experience domain with its text, attributes and affect
     * under a new id (the store assigns ids); the id it had before retirement is kept as
     * {@link #REINSTATED_FROM}, and when it was first recorded as {@link #ORIGINAL_CREATED_AT}.
     *
     * @throws IllegalArgumentException when {@code retiredMemoryId} is not a retired experience
     */
    public String reinstate(String retiredMemoryId, String tenantId) {
        if (experiences == null) {throw new IllegalStateException("no experience store");}
        var mem = experiences.store();
        if (mem.capabilities().contains(io.casehub.neocortex.memory.MemoryCapability.SUPERSESSION)) {
            var status = mem.getSupersessionStatus(retiredMemoryId, tenantId);
            if (status.superseded() && RETIREMENT_REASON.equals(status.reason())) {
                if (!mem.reinstate(retiredMemoryId, tenantId)) {
                    throw new IllegalArgumentException("not a retired experience: " + retiredMemoryId);
                }
                return retiredMemoryId;
            }
            // Otherwise it may have been moved before the store could supersede: try the retired domain.
        }
        io.casehub.neocortex.memory.Memory found = null;
        String after = null;
        outer:
        while (true) {
            var page = mem.scan(new io.casehub.neocortex.memory.MemoryScanRequest(
                    tenantId, RETIRED_DOMAIN.name(), null, null, SCAN_PAGE, after));
            for (var m : page) {
                if (m.memoryId().equals(retiredMemoryId)) {found = m; break outer;}
            }
            if (page.size() < SCAN_PAGE) {break;}
            after = page.get(page.size() - 1).memoryId();
        }
        if (found == null) {throw new IllegalArgumentException("not a retired experience: " + retiredMemoryId);}
        var attrs = new HashMap<>(found.attributes());
        String original = attrs.remove(RETIRED_FROM);
        attrs.remove(RETIRED_AT);
        attrs.remove(RETIRED_REASON);
        if (original != null) {attrs.put(REINSTATED_FROM, original);}
        String id = mem.store(new io.casehub.neocortex.memory.MemoryInput(
                found.subject(), io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN, tenantId,
                found.caseId(), found.text(), attrs, found.confidence(), found.pleasure(), found.arousal(),
                found.dominance(), found.principalId(), found.sharedWith()));
        mem.eraseById(found.memoryId(), found.subject(), tenantId);
        return id;
    }

    private int consolidate(List<CbrMatch<CbrRecord>> survivors, String tenantId, String caseType) {
        if (survivors.size() < 2) return 0;
        var groups = findSimilarGroups(survivors);
        int consolidated = 0;

        for (var group : groups) {
            if (group.size() < 2) continue;
            try {
                var texts = group.stream()
                        .map(m -> m.cbrRecord().problem() != null ? m.cbrRecord().problem() : "")
                        .toList();
                var summaryText = summariser.summarise(texts);
                if (summaryText == null || summaryText.isBlank()) continue;

                var mergedFeatures = new HashMap<String, FeatureValue>();
                var sourceCaseIds = new ArrayList<String>();
                for (var m : group) {
                    var features = m.cbrRecord().features();
                    if (features != null) mergedFeatures.putAll(features);
                    sourceCaseIds.add(m.caseId());
                }
                mergedFeatures.put("source_cases", FeatureValue.stringList(sourceCaseIds));

                var mergedCase = new CbrFeatureRecord(
                        summaryText, "consolidated from " + sourceCaseIds.size() + " memories",
                        null, null, mergedFeatures, null,
                        group.getFirst().cbrRecord().producerAgentId());

                var mergedId = store.store(mergedCase, caseType,
                        group.getFirst().cbrRecord().producerAgentId(),
                        domain, tenantId, null, Path.root());

                for (var sourceId : sourceCaseIds) {
                    store.supersede(sourceId, mergedId, "hygiene-consolidation", tenantId);
                }

                eventSink.accept(new HygieneEvent.MemoryConsolidated(mergedId, sourceCaseIds));
                consolidated++;
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Consolidation failed for group", e);
            }
        }
        return consolidated;
    }

    private List<List<CbrMatch<CbrRecord>>> findSimilarGroups(List<CbrMatch<CbrRecord>> memories) {
        var groups = new ArrayList<List<CbrMatch<CbrRecord>>>();
        var used = new boolean[memories.size()];
        for (int i = 0; i < memories.size(); i++) {
            if (used[i]) continue;
            var group = new ArrayList<CbrMatch<CbrRecord>>();
            group.add(memories.get(i));
            used[i] = true;
            var textI = problemText(memories.get(i));
            for (int j = i + 1; j < memories.size(); j++) {
                if (used[j]) continue;
                var textJ = problemText(memories.get(j));
                if (jaccardSimilarity(textI, textJ) >= crossLinkSimilarityThreshold) {
                    group.add(memories.get(j));
                    used[j] = true;
                }
            }
            groups.add(group);
        }
        return groups;
    }

    private static String problemText(CbrMatch<CbrRecord> m) {
        var p = m.cbrRecord().problem();
        return p != null ? p : "";
    }

    static double jaccardSimilarity(String a, String b) {
        var wordsA = new java.util.HashSet<>(java.util.Arrays.asList(a.toLowerCase().split("\\W+")));
        var wordsB = new java.util.HashSet<>(java.util.Arrays.asList(b.toLowerCase().split("\\W+")));
        wordsA.remove("");
        wordsB.remove("");
        if (wordsA.isEmpty() && wordsB.isEmpty()) return 0.0;
        var intersection = new java.util.HashSet<>(wordsA);
        intersection.retainAll(wordsB);
        var union = new java.util.HashSet<>(wordsA);
        union.addAll(wordsB);
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }

    private static String entityId(CbrMatch<CbrRecord> m) {
        var features = m.cbrRecord().features();
        if (features != null && features.containsKey("entity_id")) {
            var fv = features.get("entity_id");
            if (fv instanceof FeatureValue.StringVal sv) return sv.value();
        }
        return m.caseId();
    }
}
