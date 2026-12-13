package io.casehub.neocortex.memory.cbr;

import io.casehub.neocortex.memory.MemoryDomain;
import java.util.List;
import java.util.Map;

public interface CbrRecordRetrieval {
    <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilar(CbrQuery query, Class<C> caseType);

    /**
     * {@link #retrieveSimilar} restricted to the records one agent produced
     * ({@link CbrRecord#producerAgentId()}), with the query's {@code topK} counted <b>after</b> that
     * restriction. A plain {@code retrieveSimilar} followed by a producer filter lets other agents'
     * volume use up {@code topK} and hide the agent's own records.
     *
     * <p>This default is correct on any backend, and goes through {@code retrieveSimilar} so decorators
     * still apply: it asks again with a larger {@code topK} until it has enough of the agent's records
     * or the store has no more matches. A backend may override it to apply the restriction inside its
     * query. {@link #retrieveSimilar} itself is unchanged.
     * Provenance: engineering choice — access control; the growth factor only bounds round trips.
     */
    default <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilarProducedBy(
            CbrQuery query, Class<C> caseType, String producerAgentId) {
        java.util.Objects.requireNonNull(producerAgentId, "producerAgentId");
        int want = query.topK();
        int topK = want;
        while (true) {
            List<CbrMatch<C>> page = retrieveSimilar(query.withTopK(topK), caseType);
            List<CbrMatch<C>> own = page.stream()
                                        .filter(m -> producerAgentId.equals(m.cbrRecord().producerAgentId()))
                                        .limit(want)
                                        .toList();
            if (own.size() >= want || page.size() < topK || topK == Integer.MAX_VALUE) {
                return own;
            }
            topK = topK > Integer.MAX_VALUE / 4 ? Integer.MAX_VALUE : topK * 4;
        }
    }

    default CbrScanResult scan(CbrScanRequest request) {
        throw new UnsupportedOperationException(
                "scan not supported by " + getClass().getSimpleName());
    }

    List<String> findCaseIds(MemoryDomain domain, String caseType, Map<String, CbrFilter> filters, String tenantId);
}
