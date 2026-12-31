package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.core.CognitiveValues;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FortunesOfOthersTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final double STRANGER = CognitiveValues.shipped().value("fortunes.strangerShare");

    private static Map<EmotionType, Double> felt(double fortune, double trust) {
        return felt(fortune, trust, 1.0);
    }

    private static Map<EmotionType, Double> felt(double fortune, double trust, double pityWeight) {
        var out = new EnumMap<EmotionType, Double>(EmotionType.class);
        for (CognitiveEmotion e : FortunesOfOthers.feelings(new OtherFortune("sam", fortune), "sam", trust, pityWeight, NOW)) {
            assertThat(e.subjectId()).isEqualTo("sam");
            out.put(e.type(), e.intensity());
        }
        return out;
    }

    @ParameterizedTest
    @CsvSource({"0.8, 0.7, HAPPY_FOR", "-0.8, 0.7, PITY", "0.8, -0.7, RESENTMENT", "-0.8, -0.7, GLOATING"})
    void theFourCellsHaveFourStrongestFeelings(double fortune, double trust, EmotionType strongest) {
        assertThat(felt(fortune, trust).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey())
                .isEqualTo(strongest);
    }

    @Test
    void aStrangerBringsWeakFellowFeelingAndNoCounterFeeling() {
        assertThat(felt(1.0, 0.0)).containsExactly(Map.entry(EmotionType.HAPPY_FOR, STRANGER));
        assertThat(felt(-1.0, 0.0)).containsExactly(Map.entry(EmotionType.PITY, STRANGER));
        assertThat(STRANGER).isBetween(0.0, felt(1.0, 0.65).get(EmotionType.HAPPY_FOR)).isGreaterThan(0.0);
    }

    @Test
    void aDislikedPersonBringsBothFeelings() {
        assertThat(felt(-1.0, -0.6)).containsOnlyKeys(EmotionType.PITY, EmotionType.GLOATING);
        assertThat(felt(-1.0, -0.6).get(EmotionType.PITY)).isLessThan(STRANGER);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1.0, -0.6, -0.28, 0.0, 0.3, 1.0})
    void theDifferenceOfTheTwoIsTheValueTestedInE1(double s) {
        double d = Math.max(0, -s);
        assertThat(FortunesOfOthers.fellowFeeling(s) - FortunesOfOthers.counterFeeling(s))
                .isCloseTo(STRANGER + (1 - STRANGER) * Math.max(0, s) - (1 + STRANGER) * d, within(1e-12));
    }

    @Test
    void aFortuneThatIsNeitherGoodNorBadBringsNothing() {
        assertThat(felt(0.0, 0.9)).isEmpty();
        assertThat(felt(0.0, -0.9)).isEmpty();
    }

    @Test
    void thePityWeightActsOnPityAlone() {
        assertThat(felt(-0.8, 0.5, 0.5).get(EmotionType.PITY)).isCloseTo(felt(-0.8, 0.5).get(EmotionType.PITY) / 2, within(1e-12));
        assertThat(felt(0.8, 0.5, 0.5)).isEqualTo(felt(0.8, 0.5));
        assertThat(felt(-0.8, -0.5, 0.5).get(EmotionType.GLOATING)).isEqualTo(felt(-0.8, -0.5).get(EmotionType.GLOATING));
    }

    @Test
    void onlyAFeelingAboutAThirdPersonIsAboutSomeoneElse() {
        var pity = FortunesOfOthers.feelings(new OtherFortune("sam", -0.8), "sam", 0.0, 1.0, NOW).getFirst();
        assertThat(FortunesOfOthers.aboutSomeoneElse(pity, "dot")).isTrue();
        assertThat(FortunesOfOthers.aboutSomeoneElse(pity, "sam")).isFalse();
        var joy = EmotionMapper.emotion(EmotionType.JOY, 0.5, "sam", NOW, 0);
        assertThat(FortunesOfOthers.aboutSomeoneElse(joy, "dot")).isFalse();
    }

    @Test
    void aValueWithoutASourceOrALabelDoesNotLoad() {
        for (String missing : List.of("source", "label", "value")) {
            var text = new StringBuilder("some.key:\n");
            Map.of("value", "0.5", "label", "unsourced", "source", "none found").forEach((k, v) -> {
                if (!k.equals(missing)) {text.append("  ").append(k).append(": ").append(v).append('\n');}
            });
            assertThatThrownBy(() -> CognitiveValues.read(new ByteArrayInputStream(text.toString().getBytes(StandardCharsets.UTF_8))))
                    .hasMessageContaining("no " + missing);
        }
    }
}
