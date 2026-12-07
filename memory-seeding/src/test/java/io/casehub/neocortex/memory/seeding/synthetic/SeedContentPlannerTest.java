package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.mood.MoodBaseline;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SeedContentPlannerTest {

    private static final String TENANT = "test-tenant";
    private static final MoodBaseline NEUTRAL = new MoodBaseline(0, 0, 0);

    @Test
    void plansContentForSettledSituations() {
        var caps = new InMemoryCapsEngine();
        var axes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var state = caps.initializeAgent(TENANT, "agent-1", axes);
        var situations = SituationDeriver.derive(caps.topology());
        var config = GenerationConfig.defaults();

        var units = SeedContentPlanner.plan(situations, caps, state, NEUTRAL, config);

        assertThat(units).isNotEmpty();
        assertThat(units.size()).isLessThanOrEqualTo(config.maxSeedMemories());
        units.forEach(u -> {
            assertThat(u.dominantAttractor()).isNotBlank();
            assertThat(u.attractorStrength()).isGreaterThan(config.attractorStrengthThreshold());
            assertThat(u.category()).isNotBlank();
            assertThat(u.memoryText()).isNull();
            assertThat(u.beliefText()).isNull();
        });
    }

    @Test
    void contrastingProfilesProduceDifferentPlans() {
        var caps = new InMemoryCapsEngine();
        var boldAxes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var cautAxes = new DispositionAxes("conservative", "independent", "directed", "strict", "competing");
        var boldState = caps.initializeAgent(TENANT, "bold-agent", boldAxes);
        var cautState = caps.initializeAgent(TENANT, "caut-agent", cautAxes);
        var situations = SituationDeriver.derive(caps.topology());
        var config = GenerationConfig.defaults();

        var boldUnits = SeedContentPlanner.plan(situations, caps, boldState, NEUTRAL, config);
        var cautUnits = SeedContentPlanner.plan(situations, caps, cautState, NEUTRAL, config);

        var boldAttractors = boldUnits.stream().map(SeedContentUnit::dominantAttractor).toList();
        var cautAttractors = cautUnits.stream().map(SeedContentUnit::dominantAttractor).toList();
        assertThat(boldAttractors).isNotEqualTo(cautAttractors);
    }

    @Test
    void padValuesReflectAttractorPolarity() {
        var pad = AttractorPadMapper.derive("approach", Map.of("trust", 0.5), NEUTRAL);
        assertThat(pad.pleasure()).isGreaterThan(0);

        var negPad = AttractorPadMapper.derive("withdraw", Map.of("distrust", 0.5), NEUTRAL);
        assertThat(negPad.pleasure()).isLessThan(0);
    }

    @Test
    void padValuesOffsetByBaseline() {
        var baseline = new MoodBaseline(0.2, -0.1, 0.3);
        var pad = AttractorPadMapper.derive("approach", Map.of(), baseline);
        assertThat(pad.pleasure()).isGreaterThan(0.2);

        var neutralPad = AttractorPadMapper.derive("approach", Map.of(), NEUTRAL);
        assertThat(pad.pleasure()).isGreaterThan(neutralPad.pleasure());
    }
}
