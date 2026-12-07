package io.casehub.neocortex.memory.seeding.synthetic;

public record ArchetypalSituation(
        String inputNodeId,
        String description,
        String category,
        double activationLevel,
        String seedDomain
) {
    public ArchetypalSituation {
        if (activationLevel <= 0 || activationLevel > 1)
            throw new IllegalArgumentException("activationLevel must be in (0, 1]");
    }
}
