package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.HabituationConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CognitiveDerivationEngineHabituationTest {

    /**
     * The risk axis does not set the habituation rate. The term it replaced ("sensation seeking habituates faster",
     * cited to Zuckerman 1994) has no confirmed source, and the two direct tests found report no difference in
     * habituation rate between high and low sensation seekers (Neary &amp; Zuckerman 1976; Ridgeway &amp; Hare 1981;
     * abstracts seen; citation audit 2, §16). Removed (B9); every risk level now starts at the default rate.
     */
    @Test
    void riskAxisDoesNotSetTheHabituationRate() {
        for (var risk : List.of("conservative", "measured", "bold")) {
            var axes = new DispositionAxes("collaborative", "principled", risk, "semi-autonomous", "collaborating");
            var result = CognitiveDerivationEngine.derive(DescriptorView.of("agent-" + risk, axes, List.of(), List.of()));
            assertThat(result.habituationConfig().habituationRate()).as(risk)
                    .isEqualTo(HabituationConfig.defaults().habituationRate());
        }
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

    @Test
    void deriveAndMerge_explicitHabituationWins() {
        var axes = new DispositionAxes("collaborative", "principled", "bold", "semi-autonomous", "collaborating");
        var explicitHab = new HabituationConfig(0.9, 0.8, 2.0);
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
        // Was isGreaterThan(defaults): it encoded the risk-axis term removed in B9; the derived rate now falls through.
        assertThat(result.habituationConfig().habituationRate()).isEqualTo(
                CognitiveDerivationEngine.derive(explicit.descriptor()).habituationConfig().habituationRate());
    }
}
