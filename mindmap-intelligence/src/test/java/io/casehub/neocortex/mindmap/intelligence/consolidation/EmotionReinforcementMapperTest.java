package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.TeachingSignals;
import io.casehub.neocortex.caps.engine.CapsTopologyLoader;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class EmotionReinforcementMapperTest {

    private static final CapsTopology TOPOLOGY = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
    private static final Set<String> LEARNABLE_NODES = TOPOLOGY.connections().stream()
            .map(c -> c.to()).collect(Collectors.toSet());

    @ParameterizedTest
    @EnumSource(EmotionType.class)
    void everyEmotionTeachesNodesThatExistAndCanLearn(EmotionType type) {
        var targets = EmotionReinforcementMapper.targetsFor(type, 1.0);
        assertThat(targets).isNotEmpty();
        assertThat(LEARNABLE_NODES)
                .as("a target with no incoming connection can never be learned")
                .containsAll(targets.keySet());
        targets.values().forEach(v -> assertThat(v).isBetween(-1.0, 1.0));
    }

    @ParameterizedTest
    @EnumSource(value = EmotionType.class, names = {"FEAR", "FEARS_CONFIRMED"})
    void fearEngagesTheThreatSystems(EmotionType type) {
        var targets = EmotionReinforcementMapper.targetsFor(type, 0.8);
        assertThat(targets.get(TeachingSignals.BIS_ACTIVATION)).isEqualTo(0.8);
        assertThat(targets.get(TeachingSignals.FFFS_ACTIVATION)).isEqualTo(0.8);
        assertThat(targets.get(TeachingSignals.PUNISHMENT_EXPECTATION)).isEqualTo(0.8);
        assertThat(targets).doesNotContainKey(TeachingSignals.BAS_ACTIVATION);
    }

    @ParameterizedTest
    @EnumSource(value = EmotionType.class, names = {"HOPE", "JOY", "SATISFACTION", "GRATIFICATION", "INTEREST"})
    void rewardEmotionsEngageApproachAndNotInhibition(EmotionType type) {
        var targets = EmotionReinforcementMapper.targetsFor(type, 1.0);
        assertThat(targets.get(TeachingSignals.BAS_ACTIVATION)).isEqualTo(1.0);
        assertThat(targets.get(TeachingSignals.REINFORCEMENT_EXPECTATION)).isEqualTo(1.0);
        assertThat(targets).doesNotContainKey(TeachingSignals.BIS_ACTIVATION);
    }

    @Test
    void lossLowersExpectedReward() {
        var targets = EmotionReinforcementMapper.targetsFor(EmotionType.DISAPPOINTMENT, 0.5);
        assertThat(targets.get(TeachingSignals.REINFORCEMENT_EXPECTATION)).isEqualTo(-0.5);
        assertThat(targets.get(TeachingSignals.BIS_ACTIVATION)).isEqualTo(0.5);
    }

    @Test
    void reliefTeachesThatTheThreatDidNotArrive() {
        var targets = EmotionReinforcementMapper.targetsFor(EmotionType.RELIEF, 0.9);
        assertThat(targets.get(TeachingSignals.BIS_ACTIVATION)).isZero();
        assertThat(targets.get(TeachingSignals.PUNISHMENT_EXPECTATION)).isZero();
        assertThat(targets.get(TeachingSignals.BAS_ACTIVATION)).isEqualTo(0.9);
    }

    @Test
    void selfAndOtherDirectedEmotionsMoveTheMatchingModel() {
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.SHAME, 1.0).get("self_worth")).isEqualTo(-1.0);
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.PRIDE, 1.0).get("self_worth")).isEqualTo(1.0);
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.ANGER, 1.0).get("other_reliability")).isEqualTo(-1.0);
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.GRATITUDE, 1.0).get("other_reliability")).isEqualTo(1.0);
    }

    @Test
    void teachingValueScalesWithIntensityAndIsClamped() {
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.FEAR, 0.25).get(TeachingSignals.BIS_ACTIVATION))
                .isEqualTo(0.25);
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.FEAR, 3.0).get(TeachingSignals.BIS_ACTIVATION))
                .isEqualTo(1.0);
        assertThat(EmotionReinforcementMapper.targetsFor(EmotionType.FEAR, -1.0).get(TeachingSignals.BIS_ACTIVATION))
                .isZero();
    }
}
