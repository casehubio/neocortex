package io.casehub.memory.runtime;

import io.casehub.neocortex.memory.CaseEnrichmentStep;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryRetentionPolicy;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.StoreAllResult;
import io.casehub.neocortex.memory.Subject;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CaseEnrichmentPipeline implements CaseMemoryStore {

    private static final Logger LOG = Logger.getLogger(CaseEnrichmentPipeline.class.getName());

    private final CaseMemoryStore delegate;
    private final List<CaseEnrichmentStep> sortedSteps;

    public CaseEnrichmentPipeline(CaseMemoryStore delegate, List<CaseEnrichmentStep> steps) {
        this.delegate = delegate;
        this.sortedSteps = steps.stream()
            .sorted(Comparator.comparingInt(CaseEnrichmentStep::priority))
            .toList();
    }

    @Override
    public String store(MemoryInput input) {
        return delegate.store(applyEnrichment(input));
    }

    @Override
    public StoreAllResult storeAll(List<MemoryInput> inputs) {
        return delegate.storeAll(inputs.stream().map(this::applyEnrichment).toList());
    }

    @Override public List<Memory> query(MemoryQuery q) { return delegate.query(q); }
    @Override public int erase(EraseRequest r) { return delegate.erase(r); }
    @Override public int eraseSubject(Subject subject, String tenantId) { return delegate.eraseSubject(subject, tenantId); }
    @Deprecated(forRemoval = true) @Override public int eraseEntity(String entityId, String tenantId) { return delegate.eraseEntity(entityId, tenantId); }
    @Override public void eraseById(String memoryId, Subject subject, String tenantId) { delegate.eraseById(memoryId, subject, tenantId); }
    @Deprecated(forRemoval = true) @Override public void eraseById(String memoryId, String entityId, String tenantId) { delegate.eraseById(memoryId, entityId, tenantId); }
    @Override public int eraseSubjectAcrossTenants(Subject subject, Set<String> tenantIds) { return delegate.eraseSubjectAcrossTenants(subject, tenantIds); }
    @Deprecated(forRemoval = true) @Override public int eraseEntityAcrossTenants(String entityId, Set<String> tenantIds) { return delegate.eraseEntityAcrossTenants(entityId, tenantIds); }
    @Override public Set<MemoryCapability> capabilities() { return delegate.capabilities(); }
    @Override public void requireCapability(MemoryCapability cap) { delegate.requireCapability(cap); }
    @Override public List<Memory> scan(MemoryScanRequest request) { return delegate.scan(request); }
    @Override public Set<String> discoverTenants(String attributeKey, String attributeValue) { return delegate.discoverTenants(attributeKey, attributeValue); }
    @Override public int purge(MemoryRetentionPolicy policy) { return delegate.purge(policy); }

    @Override
    public void enrichAttributes(String memoryId, java.util.Map<String, String> additionalAttributes, String tenantId) {
        delegate.enrichAttributes(memoryId, additionalAttributes, tenantId);
    }

    @Override public boolean supersede(String memoryId, String supersedingMemoryId, String reason, String tenantId) { return delegate.supersede(memoryId, supersedingMemoryId, reason, tenantId); }
    @Override public boolean reinstate(String memoryId, String tenantId) { return delegate.reinstate(memoryId, tenantId); }
    @Override public io.casehub.neocortex.memory.MemorySupersessionStatus getSupersessionStatus(String memoryId, String tenantId) { return delegate.getSupersessionStatus(memoryId, tenantId); }
    @Override public List<io.casehub.neocortex.memory.MemorySupersessionStatus> findSupersededMemories(io.casehub.neocortex.memory.MemoryDomain domain, String tenantId) { return delegate.findSupersededMemories(domain, tenantId); }

    @Override
    public void updateText(String memoryId, String newText, String tenantId) {delegate.updateText(memoryId, newText, tenantId);}


    private MemoryInput applyEnrichment(MemoryInput input) {
        if (sortedSteps.isEmpty()) return input;
        MemoryInput result = input;
        for (CaseEnrichmentStep step : sortedSteps) {
            if (step.appliesTo(result)) {
                try {
                    result = step.enrich(result);
                } catch (Exception e) {
                    if (step.required()) {
                        if (e instanceof RuntimeException re) throw re;
                        throw new RuntimeException("Required enrichment step failed: " + step.getClass().getName(), e);
                    }
                    LOG.log(Level.WARNING, "Enrichment step " + step.getClass().getName() + " failed", e);
                }
            }
        }
        return result;
    }
}
