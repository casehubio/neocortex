package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.HabituationConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CognitiveDerivationEngineHabituationTest {

    // The risk axis sets the base habituation rate (conservative 0.1, measured 0.2, bold 0.3). The term was removed on
    // 2026-12-12 (B9) and restored on 2026-12-13 under the provenance rule (CLAUDE.md): it is labelled "contested"
    // where it is defined (CognitiveDerivationEngine.RISK_HABITUATION_RATE), and a contested term stays until it is
    // shown wrong. The two tests below are the ones that stood before the removal, unchanged.
    @Test
    void boldRisk_fastHabituation() {
        var axes = new DispositionAxes("collaborative", "principled", "bold", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-h1", axes, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().habituationRate()).isGreaterThan(io.casehub.neocortex.cognitive.HabituationConfig.defaults().habituationRate());
    }

    @Test
    void conservativeRisk_slowHabituation() {
        var axes = new DispositionAxes("collaborative", "principled", "conservative", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-h2", axes, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().habituationRate()).isLessThan(0.15);
    }

    @Test
    void flexibleRules_lowRepetitionTolerance() {
        var axes = new DispositionAxes("collaborative", "flexible", "measured", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-h3", axes, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().repetitionTolerance()).isLessThan(5.0);
    }

    @Test
    void strictRules_highRepetitionTolerance() {
        var axes = new DispositionAxes("collaborative", "strict", "measured", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-h4", axes, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().repetitionTolerance()).isGreaterThan(5.0);
    }

    @Test
    void highAutonomy_reducesRepetitionTolerance() {
        var axesHigh = new DispositionAxes("collaborative", "principled", "measured", "autonomous", "collaborating");
        var axesMod = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");

        var high = CognitiveDerivationEngine.derive(DescriptorView.of("agent-h5a", axesHigh, List.of(), List.of()));
        var mod = CognitiveDerivationEngine.derive(DescriptorView.of("agent-h5b", axesMod, List.of(), List.of()));

        assertThat(high.habituationConfig().repetitionTolerance())
                .isLessThan(mod.habituationConfig().repetitionTolerance());
    }

    @Test
    void nullDisposition_noHabituationConfig() {
        var descriptor = DescriptorView.of("agent-h6", null, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNull();
    }

    // Removed on 2026-12-12 (B7) with HabituationConfig.domainModulation, restored on 2026-12-13 under the provenance
    // rule: a derived value with no reader yet is unfinished wiring to track, not dead code. Pre-removal test, unchanged.
    @Test
    void goalsProduceDomainModulation() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-h7", axes, List.of(), List.of("advance career"));

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().domainModulation()).isNotEmpty();
        assertThat(result.habituationConfig().domainModulation()).containsKey("PROJECT");
    }

    @Test
    void deriveAndMerge_explicitHabituationWins() {
        var axes = new DispositionAxes("collaborative", "principled", "bold", "semi-autonomous", "collaborating");
        var explicitHab = new HabituationConfig(0.9, 0.8, 2.0, Map.of());
        var explicit = CognitiveDefaults.empty("agent-h8")
                .withTenantId("t1")
                .withHabituationConfig(explicitHab)
                .withDescriptor(DescriptorView.of("agent-h8", axes, List.of(), List.of()));

        var result = EffectiveCognitiveDefaults.merge(explicit, CognitiveDerivationEngine.derive(explicit.descriptor()));

        assertThat(result.habituationConfig().habituationRate()).isCloseTo(0.9, within(0.01));
    }

    @Test
    void deriveAndMerge_fallsThroughToDerivedHabituation() {
        var axes = new DispositionAxes("collaborative", "strict", "bold", "autonomous", "collaborating");
        var explicit = CognitiveDefaults.empty("agent-h9")
                .withTenantId("t1")
                .withDescriptor(DescriptorView.of("agent-h9", axes, List.of(), List.of()));

        var result = EffectiveCognitiveDefaults.merge(explicit, CognitiveDerivationEngine.derive(explicit.descriptor()));

        assertThat(result.habituationConfig()).isNotNull();
        assertThat(result.habituationConfig().habituationRate()).isGreaterThan(io.casehub.neocortex.cognitive.HabituationConfig.defaults().habituationRate());
    }
}
