package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CognitiveDerivationEngineHabitTest {

    @Test
    void highImpulsivity_lowersHabitThreshold() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.8, "test"));
        var descriptor = DescriptorView.of("agent-habit1", axes, List.of(), List.of()).withFacets(facets);

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().habitThreshold())
                .as("High impulsivity should lower habit threshold below default 10")
                .isLessThan(10);
    }

    @Test
    void lowImpulsivity_raisesHabitThreshold() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.2, "test"));
        var descriptor = DescriptorView.of("agent-habit2", axes, List.of(), List.of()).withFacets(facets);

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().habitThreshold())
                .as("Low impulsivity should raise habit threshold above default 10")
                .isGreaterThan(10);
    }

    @Test
    void highAnxiousness_raisesArousalOnset() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.8, "test"));
        var descriptor = DescriptorView.of("agent-habit3", axes, List.of(), List.of()).withFacets(facets);

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().arousalOnset())
                .as("High anxiousness should raise arousal onset above default 0.3")
                .isGreaterThan(0.3);
    }

    @Test
    void lowAnxiousness_lowersArousalOnset() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.2, "test"));
        var descriptor = DescriptorView.of("agent-habit4", axes, List.of(), List.of()).withFacets(facets);

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().arousalOnset())
                .as("Low anxiousness should lower arousal onset below default 0.3")
                .isLessThan(0.3);
    }

    @Test
    void neutralFacets_producesDefaults() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var descriptor = DescriptorView.of("agent-habit5", axes, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().habitThreshold()).isEqualTo(10);
        assertThat(result.habitDefaults().arousalOnset()).isEqualTo(0.3);
        assertThat(result.habitDefaults().arousalWidth()).isEqualTo(0.3);
    }

    @Test
    void nullDisposition_noHabitDefaults() {
        var descriptor = DescriptorView.of("agent-habit6", null, List.of(), List.of());

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNull();
    }

    @Test
    void deriveAndMerge_explicitHabitDefaultsWins() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.8, "test"));
        var explicitHabit = new HabitDefaults(5, 0.5, 0.4, null);
        var explicit = CognitiveDefaults.empty("agent-habit7")
                .withTenantId("t1")
                .withHabitDefaults(explicitHabit)
                .withDescriptor(DescriptorView.of("agent-habit7", axes, List.of(), List.of()).withFacets(facets));

        var result = EffectiveCognitiveDefaults.merge(explicit,
                CognitiveDerivationEngine.derive(explicit.descriptor()));

        assertThat(result.habitDefaults().habitThreshold()).isEqualTo(5);
        assertThat(result.habitDefaults().arousalOnset()).isEqualTo(0.5);
    }

    @Test
    void deriveAndMerge_fallsThroughToDerivedHabitDefaults() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var facets = List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.8, "test"));
        var explicit = CognitiveDefaults.empty("agent-habit8")
                .withTenantId("t1")
                .withDescriptor(DescriptorView.of("agent-habit8", axes, List.of(), List.of()).withFacets(facets));

        var result = EffectiveCognitiveDefaults.merge(explicit,
                CognitiveDerivationEngine.derive(explicit.descriptor()));

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().habitThreshold()).isLessThan(10);
    }
}
