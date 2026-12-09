package io.casehub.neocortex.cognition.world.review;

import java.util.Objects;

public record ReviewDocument(String dimensionName, String content) {
    public ReviewDocument {
        Objects.requireNonNull(dimensionName, "dimensionName");
        Objects.requireNonNull(content, "content");
    }
}
