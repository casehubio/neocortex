package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.platform.api.path.Path;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The in-memory CBR store, counting per case type how many records were ever stored (what the store
 * would hold if nothing were superseded-and-retired or erased, as before storage by kind) and how many
 * are held now (current plus kept superseded versions).
 */
public final class CountingCbrRecordStore extends InMemoryCbrRecordStore {

    private final Map<String, Integer> stored = new ConcurrentHashMap<>();
    private final Map<String, Integer> held = new ConcurrentHashMap<>();
    private final Map<String, String> caseTypeOf = new ConcurrentHashMap<>();

    @Override
    public String store(CbrRecord cbrRecord, String caseType, String entityId, MemoryDomain domain,
                        String tenantId, String caseId, Path scope) {
        String id = super.store(cbrRecord, caseType, entityId, domain, tenantId, caseId, scope);
        stored.merge(caseType, 1, Integer::sum);
        held.merge(caseType, 1, Integer::sum);
        if (caseId != null) {caseTypeOf.put(caseId, caseType);}
        return id;
    }

    @Override
    public int erase(EraseRequest request) {
        int n = super.erase(request);
        if (n > 0 && request.caseId() != null) {
            String type = caseTypeOf.get(request.caseId());
            if (type != null) {held.merge(type, -n, Integer::sum);}
        }
        return n;
    }

    /** Records ever stored, by case type. */
    public Map<String, Integer> stored() {return new TreeMap<>(stored);}

    /** Records held now, by case type (erasures by caseId subtracted). */
    public Map<String, Integer> held() {return new TreeMap<>(held);}
}
