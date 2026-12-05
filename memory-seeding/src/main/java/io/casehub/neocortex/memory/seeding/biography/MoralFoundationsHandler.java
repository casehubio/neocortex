package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class MoralFoundationsHandler implements BiographyHandler {

    private final MindMapStore store;

    @Inject
    public MoralFoundationsHandler(MindMapStore store) { this.store = store; }

    @Override public Set<String> handledTypes() {
        return Set.of(BiographyTemplateTypes.MORAL_FOUNDATIONS);
    }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.moralFoundations()) {
            String targetId = resolveEntity(entry.entityRef(), tenantId);
            if (targetId == null) continue;

            MindMapNode node = store.getNode(targetId, tenantId);
            if (node != null && node.properties().containsKey("moral-care")) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");
            props.put("template-ref", "moral-foundations.yaml#" + entry.id());
            if (entry.moralCare() != null) props.put("moral-care", String.valueOf(entry.moralCare()));
            if (entry.moralFairness() != null) props.put("moral-fairness", String.valueOf(entry.moralFairness()));
            if (entry.moralLoyalty() != null) props.put("moral-loyalty", String.valueOf(entry.moralLoyalty()));
            if (entry.moralAuthority() != null) props.put("moral-authority", String.valueOf(entry.moralAuthority()));
            if (entry.moralSanctity() != null) props.put("moral-sanctity", String.valueOf(entry.moralSanctity()));
            if (entry.moralLiberty() != null) props.put("moral-liberty", String.valueOf(entry.moralLiberty()));
            if (entry.evidence() != null) {
                entry.evidence().forEach((k, v) -> props.put("moral-evidence-" + k, v));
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
