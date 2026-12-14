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

    // PROVENANCE(seed.config.attractorStrengthThreshold): unsourced — 0.15: under this strength a situation leaves no seed memory or belief; register.
    // PROVENANCE(seed.config.behaviouralThreshold): unsourced — 0.3: at or above this strength a unit also gets a behavioural node; register.
    // PROVENANCE(seed.config.maxSeedMemories): engineering choice — 24: cap on the number of seed units; register.
    // PROVENANCE(seed.config.switches): engineering choice — true, true: affect trajectory and drive goals are written unless switched off; register.
    public static GenerationConfig defaults() {
        return new GenerationConfig(0.15, 0.3, 24, true, true);
    }
}
