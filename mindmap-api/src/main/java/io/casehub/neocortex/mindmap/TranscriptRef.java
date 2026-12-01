package io.casehub.neocortex.mindmap;

import java.util.Optional;

public final class TranscriptRef {

    public static final String SCHEME = "transcript";

    public static NodeRef of(String entryPath) {
        return new NodeRef(SCHEME, entryPath, null);
    }

    public static NodeRef ofRange(String startPath, String endPath) {
        return new NodeRef(SCHEME, startPath, endPath);
    }

    public static Optional<String> entryPath(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .map(NodeRef::id)
            .findFirst();
    }

    public static Optional<String> endPath(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .filter(r -> r.qualifier() != null)
            .map(NodeRef::qualifier)
            .findFirst();
    }

    public static boolean isRange(MindMapNode node) {
        return node.refs().stream()
            .filter(r -> SCHEME.equals(r.scheme()))
            .anyMatch(r -> r.qualifier() != null);
    }

    private TranscriptRef() {}
}
