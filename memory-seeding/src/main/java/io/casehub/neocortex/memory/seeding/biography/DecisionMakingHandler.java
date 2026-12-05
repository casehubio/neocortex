package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class DecisionMakingHandler implements BiographyHandler {

    private final MindMapStore store;

    @Inject
    public DecisionMakingHandler(MindMapStore store) { this.store = store; }

    @Override public Set<String> handledTypes() {
        return Set.of(BiographyTemplateTypes.DECISION_MAKING);
    }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.decisionMaking()) {
            String targetId = resolveEntity(entry.entityRef(), tenantId);
            if (targetId == null) continue;

            MindMapNode node = store.getNode(targetId, tenantId);
            if (node != null && node.properties().containsKey("risk-gains")) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");
            props.put("template-ref", "decision-making.yaml#" + entry.id());
            if (entry.riskGains() != null) props.put("risk-gains", String.valueOf(entry.riskGains()));
            if (entry.riskLosses() != null) props.put("risk-losses", String.valueOf(entry.riskLosses()));
            if (entry.lossAversion() != null) props.put("loss-aversion", String.valueOf(entry.lossAversion()));
            if (entry.temporalDiscountRate() != null) props.put("temporal-discount-rate", String.valueOf(entry.temporalDiscountRate()));
            if (entry.domainRates() != null) {
                entry.domainRates().forEach((k, v) -> props.put("temporal-rate-" + k, String.valueOf(v)));
            }
            if (entry.evidence() != null) {
                entry.evidence().forEach((k, v) -> props.put("decision-evidence-" + k, v));
            }

            store.updateNode(targetId, NodeUpdate.empty().withPropertiesToSet(props), tenantId);
        }
    }

    private String resolveEntity(String name, String tenantId) {
        if (name == null) return null;
        for (var sg : store.listSubgraphs(tenantId)) {
            MindMapNode node = store.resolveNode(name, sg.id(), tenantId);
            if (node != null) return node.id();
        }
        return null;
    }
}
