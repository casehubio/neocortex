package io.casehub.neocortex.generation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GestationConfigTest {

    @Test
    void defaults_has_adaptive_convergence_enabled() {
        var config = GestationConfig.defaults();
        assertThat(config.adaptiveConvergence()).isTrue();
    }

    @Test
    void defaults_has_three_consolidation_passes() {
        var config = GestationConfig.defaults();
        assertThat(config.consolidationPasses()).isEqualTo(3);
    }

    @Test
    void toMap_includes_adaptive_convergence() {
        var config = GestationConfig.defaults();
        assertThat(config.toMap()).containsEntry("adaptiveConvergence", true);
    }
}
