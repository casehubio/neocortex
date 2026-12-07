package io.casehub.neocortex.cognitive.index;

import java.util.List;

public record AffinityProfile(
        List<SeededAffinity> seeded,
        RewardProfile rewardProfile
) {
    public AffinityProfile {
        seeded = seeded != null ? List.copyOf(seeded) : List.of();
    }

    public static final AffinityProfile EMPTY =
            new AffinityProfile(List.of(), null);
}
