package io.casehub.neocortex.mindmap.intelligence.consolidation;

public record ConcernSnapshotConfig(
    ConcernSnapshotDepth depth,
    int maxSnapshotRetention
) {
    public ConcernSnapshotConfig {
        if (maxSnapshotRetention < 1) {
            throw new IllegalArgumentException("maxSnapshotRetention must be >= 1");
        }
    }
}
