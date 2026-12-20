package io.casehub.neocortex.cognition.psyche.review;

import java.util.Objects;

public record ReviewDocument(String dimensionName, String content) {
    public ReviewDocument {
        Objects.requireNonNull(dimensionName, "dimensionName");
        Objects.requireNonNull(content, "content");
    }
}
