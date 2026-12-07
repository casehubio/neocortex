package io.casehub.neocortex.memory.seeding.synthetic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateTextGeneratorTest {

    @Test
    void generatesTextForAllUnits() {
        var unit = new SeedContentUnit("rejection", "relationship", "cautious_approach", 0.5,
                Map.of("trust", 0.3), -0.3, 0.2, -0.1, "approach", "relationship", null, null);
        var generator = new TemplateTextGenerator();

        var result = generator.generate(List.of(unit));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().memoryText()).isNotBlank();
        assertThat(result.getFirst().beliefText()).isNotBlank();
    }

    @Test
    void differentAttractorsProduceDifferentText() {
        var approach = new SeedContentUnit("mastery", "achievement", "approach", 0.6,
                Map.of(), 0.3, 0.2, 0.3, "approach", "experience", null, null);
        var withdraw = new SeedContentUnit("rejection", "relationship", "withdraw", 0.5,
                Map.of(), -0.3, 0.1, -0.2, "avoidance", "relationship", null, null);
        var generator = new TemplateTextGenerator();

        var results = generator.generate(List.of(approach, withdraw));

        assertThat(results.get(0).memoryText()).isNotEqualTo(results.get(1).memoryText());
    }

    @Test
    void unknownCombinationFallsBackToGenericTemplate() {
        var unit = new SeedContentUnit("unknown_node", "unknown_cat", "unknown_attractor", 0.5,
                Map.of(), 0.0, 0.0, 0.0, "approach", "experience", null, null);
        var generator = new TemplateTextGenerator();

        var result = generator.generate(List.of(unit));

        assertThat(result.getFirst().memoryText()).isNotBlank();
        assertThat(result.getFirst().beliefText()).isNotBlank();
    }

    @Test
    void preservesStructuralFields() {
        var unit = new SeedContentUnit("rejection", "relationship", "withdraw", 0.42,
                Map.of("distrust", 0.6), -0.3, 0.2, -0.4, "avoidance", "relationship", null, null);
        var generator = new TemplateTextGenerator();

        var result = generator.generate(List.of(unit)).getFirst();

        assertThat(result.situationId()).isEqualTo("rejection");
        assertThat(result.attractorStrength()).isEqualTo(0.42);
        assertThat(result.competitionOutcomes()).containsEntry("distrust", 0.6);
    }
}
