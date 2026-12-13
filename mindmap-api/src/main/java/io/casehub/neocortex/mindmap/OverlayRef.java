package io.casehub.neocortex.mindmap;

import java.util.Optional;

public final class OverlayRef {

    public static final String SCHEME = "overlay";
    /**
     * Overlay property naming the observer whose view the overlay holds. The value is the <b>bare agent id</b>
     * ({@code "ava"}), the form every writer in the relationship code uses, never the principal value
     * ({@code "agent:ava"}). Read it with {@link #observerOf(MindMapNode)}.
     */
    public static final String AGENT_ID = "agentId";

    private static final String AGENT_PRINCIPAL_PREFIX = "agent:";

    private OverlayRef() {}

    public static NodeRef of(String sharedNodeId) {
        return new NodeRef(SCHEME, sharedNodeId, null);
    }

    /**
     * The bare agent id of the overlay's observer, or null. An overlay written in the old principal form
     * ({@code agent:<id>}) is read as the same observer, so both forms name one agent.
     */
    public static String observerOf(MindMapNode overlay) {
        String value = overlay.properties().get(AGENT_ID);
        if (value == null) return null;
        return value.startsWith(AGENT_PRINCIPAL_PREFIX) ? value.substring(AGENT_PRINCIPAL_PREFIX.length()) : value;
    }

    public static Optional<String> sharedNodeId(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .map(NodeRef::id)
            .findFirst();
    }
}
