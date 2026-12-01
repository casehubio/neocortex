package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CognitiveDerivationEngineHabitTest {

    private static final String O = "derived";

    @Test
    void neutralFacets_defaultThresholds() {
        var axes = axes();
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.5, O),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.5, O));

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, facets);

        assertThat(result).isNotNull();
        assertThat(result.habitThreshold()).isEqualTo(10);
        assertThat(result.arousalOnset()).isEqualTo(0.3);
        assertThat(result.arousalWidth()).isEqualTo(0.3);
    }

    @Test
    void highImpulsivity_lowersHabitThreshold() {
        var axes = axes();
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.9, O),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.5, O));

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, facets);

        assertThat(result).isNotNull();
        assertThat(result.habitThreshold()).isLessThan(10);
    }

    @Test
    void lowImpulsivity_raisesHabitThreshold() {
        var axes = axes();
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.1, O),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.5, O));

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, facets);

        assertThat(result).isNotNull();
        assertThat(result.habitThreshold()).isGreaterThan(10);
    }

    @Test
    void highAnxiousness_raisesArousalOnset() {
        var axes = axes();
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.5, O),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.9, O));

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, facets);

        assertThat(result).isNotNull();
        assertThat(result.arousalOnset()).isGreaterThan(0.3);
    }

    @Test
    void lowAnxiousness_lowersArousalOnset() {
        var axes = axes();
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.5, O),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.1, O));

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, facets);

        assertThat(result).isNotNull();
        assertThat(result.arousalOnset()).isLessThan(0.3);
    }

    @Test
    void noFacets_returnsBaseDefaults() {
        var axes = axes();

        var result = CognitiveDerivationEngine.deriveHabitDefaults(axes, List.of());

        assertThat(result).isNotNull();
        assertThat(result.habitThreshold()).isEqualTo(10);
        assertThat(result.arousalOnset()).isEqualTo(0.3);
    }

    private static DispositionAxes axes() {
        return new DispositionAxes("principled", "measured", "semi-autonomous", "compromising", "compromising");
    }

    @Test
    void nullAxes_returnsNull() {
        var result = CognitiveDerivationEngine.deriveHabitDefaults(null, List.of());
        assertThat(result).isNull();
    }

    @Test
    void derivedThroughFullPipeline() {
        var descriptor = DescriptorView.of("impulsive-agent",
                new DispositionAxes("principled", "bold", "semi-autonomous", "compromising", "compromising"),
                List.of(new WeightedTerm("se", 0.7), new WeightedTerm("fi", 0.3)),
                List.of())
                .withFacets(List.of(
                        new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.85, O),
                        new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.3, O)));

        var result = CognitiveDerivationEngine.derive(descriptor);

        assertThat(result.habitDefaults()).isNotNull();
        assertThat(result.habitDefaults().habitThreshold())
                .as("Impulsive agent should form habits faster")
                .isLessThan(10);
        assertThat(result.habitDefaults().arousalOnset())
                .as("Low-anxious agent should have lower arousal onset")
                .isLessThan(0.3);
    }
}
