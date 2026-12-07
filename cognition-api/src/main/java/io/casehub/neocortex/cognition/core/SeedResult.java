package io.casehub.neocortex.cognition.core;

public record SeedResult(
        int memoriesCreated,
        int nodesCreated,
        boolean alreadySeeded
) {
    public static final SeedResult ALREADY_SEEDED = new SeedResult(0, 0, true);
    public static final SeedResult NOTHING_TO_SEED = new SeedResult(0, 0, false);
}
