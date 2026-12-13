package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.cognition.emergence.NormDetectionConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.narrative.NarrativeConfig;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * The readers of CBR records in the cognitive modules, by what each can still retrieve, for CBR-record
 * hygiene to respect ({@link CbrRecordReader}).
 *
 * <p>Every class of the cognitive modules that reads a {@code CbrRecordStore} (enumerated 2026-12-13 by
 * searching cognition, cognitive-index, mindmap-intelligence and caps-* for the store type):
 *
 * <table>
 * <caption>Readers of CBR records and what each can still retrieve</caption>
 * <tr><th>Reader</th><th>Domain / case type</th><th>What it can still retrieve</th></tr>
 * <tr><td>{@code StateRecords} (user profiles, mental models, narrative state, strategy profiles)</td>
 *     <td>each config's {@code memoryDomain} / {@code caseType} ({@code profileCaseType} for strategy)</td>
 *     <td>the current record of every identity, at any age (a feature query bounded by count only). Default
 *     retrieval leaves superseded versions out, so every record a hygiene pass sees is a current one.</td></tr>
 * <tr><td>{@code StrategyMemory.recentEvidence}, {@code subjectInsights}</td>
 *     <td>strategy {@code memoryDomain} / {@code engagementCaseType}</td>
 *     <td>{@code recentEvidence} reads the agent's evidence horizon; {@code subjectInsights} reads up to 50
 *     records of a subject at any age. Together: every record. ({@code StrategyMemory} erases its own evidence
 *     beyond the horizon.)</td></tr>
 * <tr><td>{@code SocialNormDetector}</td><td>norm config's {@code memoryDomain} / {@code caseType}</td>
 *     <td>up to 1000 records, at any age</td></tr>
 * <tr><td>{@code HygieneAdaptationPhase}</td><td>{@code hygiene} / {@code retention-config}</td>
 *     <td>the one most similar earlier retention configuration, at any age</td></tr>
 * <tr><td>{@code CbrCachingSituationDecorator} (caps-situation-cbr), and {@code BehavioralSynthesisPhase},
 *     which records outcomes on the same records by id</td>
 *     <td>{@code situation-classification} (domain and case type)</td>
 *     <td>the one most similar cached classification, at any age</td></tr>
 * <tr><td>{@code DispositionEvolutionPhase}</td><td>{@code disposition-transition} (domain and case type)</td>
 *     <td>an audit trail nothing in the pipeline reads; the phase keeps the agent's 20 newest itself</td></tr>
 * <tr><td>{@code DefaultIntegrityChecker}</td><td>the hygiene domain</td>
 *     <td>supersession status only; it holds no record back</td></tr>
 * <tr><td>{@code TemporalIndex} (cognitive-index)</td><td>none</td><td>holds the store and issues no query</td></tr>
 * </table>
 *
 * <p>So no reader in the cognitive modules reads a bounded window alone: each of them can still retrieve every
 * record of what it reads, and {@link #pipeline} declares exactly that. {@link #window} is for a host's own
 * reader that does read by age. Readers outside the cognitive modules (a host's routing or planning retrieval)
 * cannot be enumerated here: the host registers them.
 */
public final class CbrRecordReaders {

    private CbrRecordReaders() {}

    /**
     * A reader that can still retrieve every record of {@code domain} and {@code caseType} (a similarity or
     * feature query with no bound on age); a null {@code caseType} means every case type of the domain.
     */
    public static CbrRecordReader everyRecord(String name, MemoryDomain domain, @Nullable String caseType) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(domain, "domain");
        return new CbrRecordReader() {
            @Override public String name() {return name;}
            @Override public boolean reads(MemoryDomain d, String c) {
                return domain.equals(d) && (caseType == null || caseType.equals(c));
            }
            @Override public Predicate<CbrMatch<CbrRecord>> canStillRetrieve(String tenantId, Instant now) {
                return m -> true;
            }
        };
    }

    /**
     * A reader of the records of {@code domain} and {@code caseType} stored within {@code window} of now,
     * where the window may depend on the agent that produced the record (agent id, tenant id). A record with
     * no stored time is held.
     */
    public static CbrRecordReader window(String name, MemoryDomain domain, String caseType,
                                         BiFunction<String, String, Duration> window) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(domain, "domain");
        Objects.requireNonNull(caseType, "caseType");
        Objects.requireNonNull(window, "window");
        return new CbrRecordReader() {
            @Override public String name() {return name;}
            @Override public boolean reads(MemoryDomain d, String c) {return domain.equals(d) && caseType.equals(c);}
            @Override public Predicate<CbrMatch<CbrRecord>> canStillRetrieve(String tenantId, Instant now) {
                return m -> {
                    if (m.storedAt() == null) {return true;}
                    var w = window.apply(m.cbrRecord().producerAgentId(), tenantId);
                    return w != null && !m.storedAt().isBefore(now.minus(w));
                };
            }
        };
    }

    /**
     * The readers of the pipeline's own CBR records (the table above), from the configurations the pipeline
     * was built with; a null configuration leaves its reader out.
     */
    public static List<CbrRecordReader> pipeline(@Nullable UserModelConfig userModel, @Nullable MentalModelConfig mentalModel,
                                                 @Nullable NarrativeConfig narrative, @Nullable StrategyLearningConfig strategy,
                                                 @Nullable NormDetectionConfig norms) {
        var out = new ArrayList<CbrRecordReader>();
        if (userModel != null) {
            out.add(everyRecord("user-profile-state", new MemoryDomain(userModel.memoryDomain()), userModel.caseType()));
        }
        if (mentalModel != null) {
            out.add(everyRecord("mental-model-state", new MemoryDomain(mentalModel.memoryDomain()), mentalModel.caseType()));
        }
        if (narrative != null) {
            out.add(everyRecord("narrative-state", new MemoryDomain(narrative.memoryDomain()), narrative.caseType()));
        }
        if (strategy != null) {
            out.add(everyRecord("strategy-profile-state", strategy.memoryDomain(), strategy.profileCaseType()));
            out.add(everyRecord("strategy-evidence", strategy.memoryDomain(), strategy.engagementCaseType()));
        }
        if (norms != null) {
            out.add(everyRecord("social-norm-observations", new MemoryDomain(norms.memoryDomain()), norms.caseType()));
        }
        out.add(everyRecord("retention-config", HygieneAdaptationPhase.DOMAIN, HygieneAdaptationPhase.CASE_TYPE));
        out.add(everyRecord("situation-classification-cache", new MemoryDomain("situation-classification"), null));
        out.add(everyRecord("disposition-transition-audit", new MemoryDomain("disposition-transition"), null));
        return List.copyOf(out);
    }
}
