package io.casehub.neocortex.cognition.psyche;

import java.util.Objects;

public record Connectome(ConnectomeMetadata metadata, PsycheSnapshot snapshot) {
    public Connectome {
        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(snapshot, "snapshot");
    }
}
