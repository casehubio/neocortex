package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class DefenseMechanismsHandler implements BiographyHandler {

    private final MindMapStore store;

    @Inject
    public DefenseMechanismsHandler(MindMapStore store) { this.store = store; }

    @Override public Set<String> handledTypes() {
        return Set.of(BiographyTemplateTypes.DEFENSE_MECHANISMS);
    }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.defenseMechanisms()) {
            String targetId = resolveEntity(entry.entityRef(), tenantId);
            if (targetId == null) continue;

            MindMapNode node = store.getNode(targetId, tenantId);
            if (node != null && node.properties().containsKey("defense-primary")) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");
            props.put("template-ref", "defense-mechanisms.yaml#" + entry.id());
            if (entry.primary() != null) props.put("defense-primary", entry.primary());
            if (entry.maturity() != null) props.put("defense-maturity", entry.maturity());
            if (entry.secondary() != null) {
                for (int i = 0; i < entry.secondary().size(); i++) {
                    props.put("defense-secondary-" + i, entry.secondary().get(i));
                }
            }
            if (entry.evidence() != null) {
                entry.evidence().forEach((k, v) -> props.put("defense-evidence-" + k, v));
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
