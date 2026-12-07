package io.casehub.neocortex.memory.seeding.synthetic;

public record GenerationConfig(
        double attractorStrengthThreshold,
        double behaviouralThreshold,
        int maxSeedMemories,
        boolean generateAffectTrajectory,
        boolean generateDriveSeeds
) {
    public GenerationConfig {
        if (attractorStrengthThreshold < 0 || attractorStrengthThreshold > 1)
            throw new IllegalArgumentException("attractorStrengthThreshold must be in [0, 1]");
        if (behaviouralThreshold < 0 || behaviouralThreshold > 1)
            throw new IllegalArgumentException("behaviouralThreshold must be in [0, 1]");
        if (maxSeedMemories < 1)
            throw new IllegalArgumentException("maxSeedMemories must be >= 1");
    }

    public static GenerationConfig defaults() {
        return new GenerationConfig(0.15, 0.3, 24, true, true);
    }
}
