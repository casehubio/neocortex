package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.OverlayRef;
import io.casehub.platform.api.identity.PrincipalId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class PerspectivalResolver {

    private final MindMapStore mindMapStore;

    PerspectivalResolver(MindMapStore mindMapStore) {
        this.mindMapStore = mindMapStore;
    }

    List<MindMapNode> resolve(List<MindMapNode> sharedNodes,
                              PrincipalId principal, String tenantId) {
        if (sharedNodes.isEmpty()) {return sharedNodes;}
        if (mindMapStore == null) {return sharedNodes;}

        Map<String, MindMapNode> overlayMap = loadOverlays(tenantId, principal);

        return sharedNodes.stream()
                          .map(shared -> {
                              MindMapNode overlay = overlayMap.get(shared.id());
                              return overlay != null ? PerspectivalMerge.merge(shared, overlay) : shared;
                          })
                          .toList();
    }

    List<MindMapNode> loadAllOverlays(String tenantId) {
        MindMapQuery query = MindMapQuery.of(tenantId, 1000)
                                         .withTraits(Set.of("overlay"));
        return mindMapStore.search(query);
    }

    /**
     * One observer's overlays. The observer is part of the query (both stored forms of the id), so the
     * limit counts this observer's overlays only: another observer's volume cannot hide them.
     */
    List<MindMapNode> loadOverlaysOf(String tenantId, String observer) {
        return mindMapStore.search(MindMapQuery.of(tenantId, 1000)
                .withTraits(Set.of("overlay"))
                .withPropertyIn(OverlayRef.AGENT_ID, Set.of(observer, "agent:" + observer)));
    }

    private Map<String, MindMapNode> loadOverlays(String tenantId, PrincipalId principal) {
        List<MindMapNode> allOverlays = loadOverlaysOf(tenantId, observerKey(principal));

        Map<String, MindMapNode> map = new HashMap<>();
        for (MindMapNode node : allOverlays) {
            if (observerKey(principal).equals(OverlayRef.observerOf(node))) {
                OverlayRef.sharedNodeId(node).ifPresent(sharedId -> map.put(sharedId, node));
            }
        }
        return map;
    }

    /**
     * What an overlay's observer id is compared with: the bare agent id for an agent principal (the form
     * {@link OverlayRef#AGENT_ID} is stored in), the principal value for any other kind of principal.
     */
    static String observerKey(PrincipalId principal) {
        String value = principal.value();
        return value.startsWith("agent:") ? value.substring("agent:".length()) : value;
    }
}
