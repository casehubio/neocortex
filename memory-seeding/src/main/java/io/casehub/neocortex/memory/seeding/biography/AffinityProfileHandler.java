package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class AffinityProfileHandler implements BiographyHandler {

    private final MindMapStore store;

    @Inject
    public AffinityProfileHandler(MindMapStore store) { this.store = store; }

    @Override public Set<String> handledTypes() {
        return Set.of(BiographyTemplateTypes.AFFINITY_PROFILE);
    }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.affinityProfiles()) {
            String targetId = resolveEntity(entry.entityRef(), tenantId);
            if (targetId == null) continue;

            MindMapNode node = store.getNode(targetId, tenantId);
            if (node != null && node.properties().containsKey("reward-sensitivity")) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");
            props.put("template-ref", "affinity-profile.yaml#" + entry.id());
            if (entry.affinities() != null) {
                entry.affinities().forEach((k, v) -> props.put("affinity-" + k, String.valueOf(v)));
            }
            if (entry.rewardSensitivity() != null) props.put("reward-sensitivity", String.valueOf(entry.rewardSensitivity()));
            if (entry.rewardDependence() != null) props.put("reward-dependence", String.valueOf(entry.rewardDependence()));
            if (entry.rewardPersistence() != null) props.put("reward-persistence", String.valueOf(entry.rewardPersistence()));
            if (entry.evidence() != null) {
                entry.evidence().forEach((k, v) -> props.put("affinity-evidence-" + k, v));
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
