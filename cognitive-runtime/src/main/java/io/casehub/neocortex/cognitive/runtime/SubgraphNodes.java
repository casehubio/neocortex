/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognitive.runtime;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Store lookups shared by the MindMap-backed capabilities.
 */
final class SubgraphNodes {

    static final String AGENT_ID_PROPERTY = "agent-id";

    private SubgraphNodes() {}

    /**
     * All nodes of every subgraph whose type equals {@code subgraphType} (case-insensitive).
     * {@link MindMapStore#nodesIn} takes a subgraph id, not a type, so subgraphs are resolved first.
     */
    static List<MindMapNode> nodesOfType(MindMapStore store, String subgraphType, String tenantId) {
        var nodes = new ArrayList<MindMapNode>();
        for (var subgraph : store.listSubgraphs(tenantId)) {
            if (subgraph.type() != null && subgraph.type().equalsIgnoreCase(subgraphType)) {
                nodes.addAll(store.nodesIn(subgraph.id(), tenantId));
            }
        }
        return nodes;
    }

    /**
     * A node is visible to an agent when its {@code agent-id} property equals the agent,
     * or when it has no {@code agent-id} property at all (shared knowledge).
     */
    static boolean visibleTo(MindMapNode node, String agentId) {
        return node.property(AGENT_ID_PROPERTY).map(owner -> owner.equals(agentId)).orElse(true);
    }
}
