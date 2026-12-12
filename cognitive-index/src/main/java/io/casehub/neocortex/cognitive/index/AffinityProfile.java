package io.casehub.neocortex.cognitive.index;

import java.util.List;

public record AffinityProfile(
        List<SeededAffinity> seeded
) {
    // (A derived reward profile was removed on 2026-12-12, B7: nothing read it and it had no source.)
    public AffinityProfile {
        seeded = seeded != null ? List.copyOf(seeded) : List.of();
    }

    public static final AffinityProfile EMPTY =
            new AffinityProfile(List.of());
}
