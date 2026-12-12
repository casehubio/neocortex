package io.casehub.neocortex.mindmap.intelligence.consolidation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A17: the situation fingerprint averages per-experience activations. Classification runs on virtual threads,
 * so the experiences arrive in a different order from run to run; a floating-point sum in arrival order then
 * differs in its last bits (0.1 + 0.2 + 0.3 is not 0.3 + 0.2 + 0.1), which 2-decimal serialisation hid.
 */
class FingerprintOrderTest {

    @Test
    void theFingerprintDoesNotDependOnTheOrderExperiencesArrive() {
        var a = Map.of("social_threat", 0.9, "reward", 0.1);
        var b = Map.of("social_threat", 0.8, "reward", 0.2);
        var c = Map.of("social_threat", 0.7, "reward", 0.3);
        var forward = BehavioralSynthesisPhase.computeFingerprintVector("social_threat", List.of(a, b, c));
        var backward = BehavioralSynthesisPhase.computeFingerprintVector("social_threat", List.of(c, b, a));
        assertThat(Double.doubleToRawLongBits(backward.get("reward")))
                .isEqualTo(Double.doubleToRawLongBits(forward.get("reward")));
        assertThat(Double.doubleToRawLongBits(backward.get("social_threat")))
                .isEqualTo(Double.doubleToRawLongBits(forward.get("social_threat")));
    }
}
