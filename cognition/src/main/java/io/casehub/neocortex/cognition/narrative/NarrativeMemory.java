package io.casehub.neocortex.cognition.narrative;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.platform.api.path.Path;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public class NarrativeMemory {

    private final CbrRecordStore cbrStore;
    private final MemoryDomain domain;
    private final String caseType;

    public NarrativeMemory(CbrRecordStore cbrStore, NarrativeConfig config) {
        this.cbrStore = cbrStore;
        this.domain = new MemoryDomain(config.memoryDomain());
        this.caseType = config.caseType();
        this.records = new io.casehub.neocortex.cognition.memory.StateRecords(cbrStore, domain, caseType);
    }

    /** One current narrative state per scope; a new one supersedes the previous. */
    private final io.casehub.neocortex.cognition.memory.StateRecords records;

    public void store(NarrativeState state) {
        var features = NarrativeStateSchema.toFeatures(state);
        var summary = NarrativeStateSchema.toSummary(state);
        var cbrCase = new CbrFeatureRecord(
                summary, "-", null, null, features, null, state.scopeId());
        records.store(cbrCase, io.casehub.neocortex.cognition.memory.StateRecords.identity(state.scopeId()),
                      state.scopeId(), state.tenantId());
    }

    public @Nullable NarrativeState load(String scopeId, String tenantId) {
        return records.current(io.casehub.neocortex.cognition.memory.StateRecords.identity(scopeId), tenantId,
                               Map.of(NarrativeStateSchema.SCOPE_ID, FeatureValue.string(scopeId)),
                               s -> scopeId.equals(s.cbrRecord().producerAgentId()))
                .map(s -> NarrativeStateSchema.fromCase(s, scopeId, tenantId))
                .orElse(null);
    }
}
