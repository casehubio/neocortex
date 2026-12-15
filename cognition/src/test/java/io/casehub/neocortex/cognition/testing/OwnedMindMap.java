package io.casehub.neocortex.cognition.testing;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;

import java.util.HashMap;

/**
 * Test store whose nodes belong to one agent unless the test says otherwise. A node with no owner is
 * visible to nobody, so a test of a per-agent reader has to write owned nodes.
 */
public final class OwnedMindMap {

    private OwnedMindMap() {}

    public static InMemoryMindMapStore ownedBy(String agentId) {
        return new InMemoryMindMapStore() {
            @Override
            public String addNode(NodeInput input, String tenantId) {
                var props = new HashMap<String, String>();
                if (input.properties() != null) {props.putAll(input.properties());}
                props.putIfAbsent("agent-id", agentId);
                return super.addNode(input.withProperties(props), tenantId);
            }
        };
    }
}
