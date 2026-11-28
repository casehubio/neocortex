package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RegulationDispositionMappingTest {

    private final CapsTopology topology =
        new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");

    @Test
    void avoidantConflictModeBoostsSituationSelection() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "avoiding");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var situationSelection = state.nodeStates().get("situation_selection");
        assertThat(situationSelection).isNotNull();
        assertThat(situationSelection.restingActivation()).isCloseTo(0.3, within(0.01));
    }

    @Test
    void compromisingConflictModeIsNeutral() {
        // Compromising is the Thomas-Kilmann midpoint; the earlier cognitive_change 0.3 had no source.
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var withoutMode = mapper.initializeWeights("t1", "a1",
                new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", null));
        assertThat(state.nodeStates()).isEqualTo(withoutMode.nodeStates());
        assertThat(state.weights()).isEqualTo(withoutMode.weights());
    }

    @Test
    void accommodatingConflictModeBoostsCognitiveChange() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "accommodating");
        var mapper          = new DispositionWeightMapper(topology);
        var state           = mapper.initializeWeights("t1", "a1", axes);
        var cognitiveChange = state.nodeStates().get("cognitive_change");
        assertThat(cognitiveChange).isNotNull();
        assertThat(cognitiveChange.restingActivation()).isCloseTo(0.25, within(0.01));
    }


    @Test
    void cooperativeSocialOrientBoostsSocialSupportSeeking() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "collaborating");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var supportSeeking = state.nodeStates().get("social_support_seeking");
        assertThat(supportSeeking).isNotNull();
        assertThat(supportSeeking.restingActivation()).isCloseTo(0.25, within(0.01));
    }

    @Test
    void competitiveConflictModeBoostsResponseModulation() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "competing");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var responseModulation = state.nodeStates().get("response_modulation");
        assertThat(responseModulation).isNotNull();
        assertThat(responseModulation.restingActivation()).isCloseTo(0.25, within(0.01));
    }

    @Test
    void conservativeRiskBoostsSituationSelection() {
        var axes = new DispositionAxes("independent", "principled", "conservative", "semi-autonomous", "collaborating");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var situationSelection = state.nodeStates().get("situation_selection");
        assertThat(situationSelection).isNotNull();
        assertThat(situationSelection.restingActivation()).isCloseTo(0.2, within(0.01));
    }

    @Test
    void boldRiskBoostsSituationModification() {
        var axes = new DispositionAxes("independent", "principled", "bold", "semi-autonomous", "collaborating");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var situationModification = state.nodeStates().get("situation_modification");
        assertThat(situationModification).isNotNull();
        assertThat(situationModification.restingActivation()).isCloseTo(0.3, within(0.01));
    }

    @Test
    void independentSocialOrientBoostsResponseModulation() {
        var axes = new DispositionAxes("independent", "principled", "measured", "semi-autonomous", "collaborating");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var responseModulation = state.nodeStates().get("response_modulation");
        assertThat(responseModulation).isNotNull();
        assertThat(responseModulation.restingActivation()).isCloseTo(0.2, within(0.01));
    }

    @Test
    void competitiveConflictModeSetsExistingBehavioralAttractors() {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "competing");
        var mapper = new DispositionWeightMapper(topology);
        var state = mapper.initializeWeights("t1", "a1", axes);
        var fight = state.nodeStates().get("fight");
        assertThat(fight).isNotNull();
        assertThat(fight.restingActivation()).isCloseTo(0.15, within(0.01));
    }
}
