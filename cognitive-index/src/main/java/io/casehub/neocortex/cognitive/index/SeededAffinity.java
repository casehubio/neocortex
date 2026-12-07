package io.casehub.neocortex.cognitive.index;

import java.util.Objects;

public record SeededAffinity(
        String domain,
        String subdomain,
        double strength,
        String content
) {
    public SeededAffinity {
        Objects.requireNonNull(domain, "domain");
        if (strength < 0 || strength > 1)
            throw new IllegalArgumentException("strength must be in [0, 1]");
    }
}
