package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class SituationDeriverTest {

    @Test
    void derivesFromAllInputCategories() {
        var topology = new InMemoryCapsEngine().topology();
        var situations = SituationDeriver.derive(topology);

        assertThat(situations).isNotEmpty();
        var categories = situations.stream()
                .map(ArchetypalSituation::category)
                .distinct().sorted().toList();
        assertThat(categories).containsExactlyInAnyOrder(
                "relationship", "threat", "achievement", "social",
                "resource", "autonomy", "consequence", "social_context");
    }

    @Test
    void twoSituationsPerCategory() {
        var topology = new InMemoryCapsEngine().topology();
        var situations = SituationDeriver.derive(topology);

        var byCat = situations.stream()
                .collect(Collectors.groupingBy(ArchetypalSituation::category));
        byCat.forEach((cat, sits) ->
                assertThat(sits).as("category " + cat).hasSize(2));
    }

    @Test
    void deterministic() {
        var topology = new InMemoryCapsEngine().topology();
        var first = SituationDeriver.derive(topology);
        var second = SituationDeriver.derive(topology);
        assertThat(first).isEqualTo(second);
    }

    @Test
    void situationsHaveTopologyDescriptions() {
        var topology = new InMemoryCapsEngine().topology();
        var situations = SituationDeriver.derive(topology);
        situations.forEach(s -> {
            assertThat(s.description()).as(s.inputNodeId()).isNotBlank();
            assertThat(s.inputNodeId()).isNotBlank();
            assertThat(s.activationLevel()).isBetween(0.1, 1.0);
        });
    }
}
