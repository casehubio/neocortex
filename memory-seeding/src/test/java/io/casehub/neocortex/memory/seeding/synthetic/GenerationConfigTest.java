package io.casehub.neocortex.memory.seeding.synthetic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GenerationConfigTest {

    @Test
    void defaultsHaveSensibleValues() {
        var config = GenerationConfig.defaults();
        assertThat(config.attractorStrengthThreshold()).isEqualTo(0.15);
        assertThat(config.behaviouralThreshold()).isEqualTo(0.3);
        assertThat(config.maxSeedMemories()).isEqualTo(24);
        assertThat(config.generateAffectTrajectory()).isTrue();
        assertThat(config.generateDriveSeeds()).isTrue();
    }

    @Test
    void thresholdsValidated() {
        assertThatThrownBy(() -> new GenerationConfig(-0.1, 0.3, 24, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GenerationConfig(0.15, 0.3, 0, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GenerationConfig(0.15, -0.1, 24, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GenerationConfig(1.5, 0.3, 24, true, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
