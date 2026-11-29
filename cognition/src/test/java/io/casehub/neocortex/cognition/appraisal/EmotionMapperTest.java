package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EmotionMapperTest {

    @Test
    void fearFromNegativeWithLowCoping() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.7),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.2, SecDimensions.ADJUSTABILITY, 0.3));

        var emotions = EmotionMapper.mapEmotions(results, "dark-corridor");

        assertThat(emotions).extracting("type").contains(EmotionType.FEAR);
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.ANGER);
    }

    @Test
    void angerFromNegativeWithHighCoping() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.5),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.8, SecDimensions.ADJUSTABILITY, 0.7));

        var emotions = EmotionMapper.mapEmotions(results, "blocker");

        assertThat(emotions).extracting("type").contains(EmotionType.ANGER);
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.FEAR);
    }

    @Test
    void joyFromPositive() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.6),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, 0.7));

        var emotions = EmotionMapper.mapEmotions(results, "success");

        assertThat(emotions).extracting("type").contains(EmotionType.JOY);
    }

    @Test
    void distressFromNegativeWithMidCoping() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.5),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.5),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.45, SecDimensions.ADJUSTABILITY, 0.5));

        var emotions = EmotionMapper.mapEmotions(results, "setback");

        assertThat(emotions).extracting("type").contains(EmotionType.DISTRESS);
        // Controllability 0.45 is 0.05 from both the fear limit (0.4) and the anger threshold (0.5): since the
        // ramps (fix 5) a little fear and anger sit beside the distress, each far weaker than it.
        double distress = intensity(emotions, EmotionType.DISTRESS);
        assertThat(intensity(emotions, EmotionType.FEAR)).isLessThan(distress / 3);
        assertThat(intensity(emotions, EmotionType.ANGER)).isLessThan(distress / 3);
    }

    static double intensity(List<CognitiveEmotion> emotions, EmotionType type) {
        return emotions.stream().filter(e -> e.type() == type).mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    @Test
    void shameFromStandardsViolation() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.6, SecDimensions.NOVELTY, 0.5),
                SecResult.of("normative",
                        SecDimensions.INTERNAL_STANDARDS, 0.3,
                        SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var emotions = EmotionMapper.mapEmotions(results, "my-failure");

        assertThat(emotions).extracting("type").contains(EmotionType.SHAME);
    }

    @Test
    void reproachFromExternalStandardsViolation() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.6, SecDimensions.NOVELTY, 0.5),
                SecResult.of("normative",
                        SecDimensions.INTERNAL_STANDARDS, 0.8,
                        SecDimensions.EXTERNAL_STANDARDS, 0.3));

        var emotions = EmotionMapper.mapEmotions(results, "their-failure");

        assertThat(emotions).extracting("type").contains(EmotionType.REPROACH);
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.SHAME);
    }

    @Test
    void noEmotionWhenLowRelevance() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.1, SecDimensions.NOVELTY, 0.3),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.8));

        var emotions = EmotionMapper.mapEmotions(results, "irrelevant");

        assertThat(emotions).isEmpty();
    }

    @Test
    void approachTendencyFromPositive() {
        var results = List.of(
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, 0.7));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.APPROACH);
    }

    @Test
    void avoidanceTendencyFromNegativeLowControl() {
        var results = List.of(
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.2));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.AVOIDANCE);
    }

    @Test
    void antagonismFromNegativeHighControl() {
        var results = List.of(
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.8));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.ANTAGONISM);
    }

    @Test
    void attendingFromHighNovelty() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.NOVELTY, 0.9));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.ATTENDING);
    }


    @Test
    void angerIntensityNotCompressedByThreeFactorProduct() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.6, SecDimensions.NOVELTY, 0.5),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.5),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.6, SecDimensions.ADJUSTABILITY, 0.5));

        var emotions = EmotionMapper.mapEmotions(results, "betrayal");
        var anger = emotions.stream()
                            .filter(e -> e.type() == EmotionType.ANGER).findFirst().orElseThrow();

        assertThat(anger.intensity()).isGreaterThanOrEqualTo(0.25);
    }

    @Test
    void fearIntensityNotCompressedByThreeFactorProduct() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.6, SecDimensions.NOVELTY, 0.5),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.5),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.3, SecDimensions.ADJUSTABILITY, 0.3));

        var emotions = EmotionMapper.mapEmotions(results, "threat");
        var fear = emotions.stream()
                           .filter(e -> e.type() == EmotionType.FEAR).findFirst().orElseThrow();

        assertThat(fear.intensity()).isGreaterThanOrEqualTo(0.25);
    }


    @Test
    void padFromAlmaTable() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.7),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.2));

        var emotions = EmotionMapper.mapEmotions(results, "threat");
        var fear = emotions.stream()
                .filter(e -> e.type() == EmotionType.FEAR).findFirst().orElseThrow();

        assertThat(fear.pad().pleasure()).isLessThan(0.0);
        assertThat(fear.pad().arousal()).isGreaterThan(0.0);
    }

    @Test
    void hopeFromNoveltyWithPositiveConduciveness() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.7),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, 0.5));

        var emotions = EmotionMapper.mapEmotions(results, "discovery");

        assertThat(emotions).extracting("type").contains(EmotionType.HOPE, EmotionType.JOY);
    }

    @Test
    void noHopeWhenNegativeConduciveness() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.7),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.3));

        var emotions = EmotionMapper.mapEmotions(results, "bad-surprise");

        assertThat(emotions).extracting("type").doesNotContain(EmotionType.HOPE);
    }

    @Test
    void fearWithUrgencyElevatedThreshold() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.URGENCY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.5));

        var emotions = EmotionMapper.mapEmotions(results, "security-breach");

        assertThat(emotions).extracting("type").contains(EmotionType.FEAR);
    }

    @Test
    void fearAndAngerCoOccurrence() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.URGENCY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.55));

        var emotions = EmotionMapper.mapEmotions(results, "crisis");

        assertThat(emotions).extracting("type").contains(EmotionType.FEAR, EmotionType.ANGER);
        // Controllability 0.55 is inside both ramps (fix 5): what is neither fear nor anger is a trace of distress.
        assertThat(intensity(emotions, EmotionType.DISTRESS)).isLessThan(0.02);
    }

    @Test
    void arousalBoostedByUrgency() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.URGENCY, 0.8),
                SecResult.of("normative",
                        SecDimensions.INTERNAL_STANDARDS, 0.2,
                        SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var emotions = EmotionMapper.mapEmotions(results, "public-confrontation");
        var shame = emotions.stream()
                .filter(e -> e.type() == EmotionType.SHAME).findFirst().orElseThrow();

        double baselineArousal = 0.1 * shame.intensity();
        assertThat(shame.pad().arousal())
                .as("Urgency should boost arousal above canonical SHAME baseline")
                .isGreaterThan(baselineArousal + 0.1);
    }

    @Test
    void interestFromHighNoveltyPositiveConduciveness() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.7),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, 0.3));

        var emotions = EmotionMapper.mapEmotions(results, "discovery");

        assertThat(emotions).extracting("type").contains(EmotionType.INTEREST);
    }

    @Test
    void noInterestWhenNegativeConduciveness() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.4));

        var emotions = EmotionMapper.mapEmotions(results, "bad-surprise");

        assertThat(emotions).extracting("type").doesNotContain(EmotionType.INTEREST);
    }

    @Test
    void remorseFromInternalStandardsViolationWithHighControllability() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.5),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.7),
                SecResult.of("normative", SecDimensions.INTERNAL_STANDARDS, 0.2, SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var emotions = EmotionMapper.mapEmotions(results, "my-lie");

        assertThat(emotions).extracting("type").contains(EmotionType.REMORSE);
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.SHAME);
    }

    @Test
    void shameWhenLowControllabilityDespiteInternalStandardsViolation() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.5),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.3),
                SecResult.of("normative", SecDimensions.INTERNAL_STANDARDS, 0.2, SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var emotions = EmotionMapper.mapEmotions(results, "my-weakness");

        assertThat(emotions).extracting("type").contains(EmotionType.SHAME);
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.REMORSE);
    }

    @Test
    void dominanceTendencyFromUrgentCrisis() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.9, SecDimensions.URGENCY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.3));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.DOMINANCE);
    }

    @Test
    void selfBlame_suppressesAnger() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.5),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.7),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.7),
                SecResult.of("normative", SecDimensions.INTERNAL_STANDARDS, 0.2, SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var emotions = EmotionMapper.mapEmotions(results, "my-lie");

        assertThat(emotions).extracting("type").doesNotContain(EmotionType.ANGER);
        assertThat(emotions).extracting("type").contains(EmotionType.REMORSE);
    }

    @Test
    void selfBlame_producesAvoidanceNotAntagonism() {
        var results = List.of(
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.7),
                SecResult.of("coping", SecDimensions.CONTROLLABILITY, 0.7),
                SecResult.of("normative", SecDimensions.INTERNAL_STANDARDS, 0.2, SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.AVOIDANCE, ActionReadiness.SUBMISSION);
        assertThat(tendencies).extracting("readiness").doesNotContain(ActionReadiness.ANTAGONISM);
    }

    @Test
    void selfBlame_suppressesDominance() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.URGENCY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.6),
                SecResult.of("normative", SecDimensions.INTERNAL_STANDARDS, 0.2, SecDimensions.EXTERNAL_STANDARDS, 0.8));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").doesNotContain(ActionReadiness.DOMINANCE);
    }

    @Test
    void attendingFromHighUrgencyEvenWithLowNovelty() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.NOVELTY, 0.3, SecDimensions.URGENCY, 0.8),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, -0.5));

        var tendencies = EmotionMapper.mapTendencies(results);

        assertThat(tendencies).extracting("readiness").contains(ActionReadiness.ATTENDING);
    }

    @Test
    void arousalBoostedByNoveltyEvenWithoutUrgency() {
        var results = List.of(
                SecResult.of("relevance", SecDimensions.RELEVANCE, 0.8, SecDimensions.NOVELTY, 0.9),
                SecResult.of("implication", SecDimensions.CONDUCIVENESS, 0.5));

        var emotions = EmotionMapper.mapEmotions(results, "exciting-discovery");
        var joy = emotions.stream()
                          .filter(e -> e.type() == EmotionType.JOY).findFirst().orElseThrow();

        assertThat(joy.pad().arousal())
                .as("High novelty should boost arousal even without urgency")
                .isGreaterThan(0.15);
    }


    @Test
    void mapsGratitudeFromHighConducivenessLowControllability() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.8),
                              SecResult.of("c", SecDimensions.CONTROLLABILITY, 0.2));
        var emotions = EmotionMapper.mapEmotions(results, "helper");
        assertThat(emotions).extracting("type").contains(EmotionType.GRATITUDE);
    }

    @Test
    void mapsPrideFromHighInternalStandardsAndConduciveness() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.7),
                              SecResult.of("s", SecDimensions.INTERNAL_STANDARDS, 0.8));
        var emotions = EmotionMapper.mapEmotions(results, "achievement");
        assertThat(emotions).extracting("type").contains(EmotionType.PRIDE);
    }

    @Test
    void mapsReliefFromHighConducivenessAndUrgency() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.7),
                              SecResult.of("u", SecDimensions.URGENCY, 0.5));
        var emotions = EmotionMapper.mapEmotions(results, "rescue");
        assertThat(emotions).extracting("type").contains(EmotionType.RELIEF);
    }

    // Conduciveness was 0.6; admiration now needs a clearly good outcome (> 0.6), as pride does.
    @Test
    void mapsAdmirationFromHighExternalStandards() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.7),
                              SecResult.of("s", SecDimensions.EXTERNAL_STANDARDS, 0.8));
        var emotions = EmotionMapper.mapEmotions(results, "mentor");
        assertThat(emotions).extracting("type").contains(EmotionType.ADMIRATION);
    }

    @Test
    void mapsSatisfactionFromHighConducivenessLowNovelty() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.7),
                              SecResult.of("n", SecDimensions.NOVELTY, 0.1));
        var emotions = EmotionMapper.mapEmotions(results, "completion");
        assertThat(emotions).extracting("type").contains(EmotionType.SATISFACTION);
    }

    @Test
    void mapsDisappointmentFromLowConducivenessHighRelevance() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, -0.5),
                              SecResult.of("c", SecDimensions.CONTROLLABILITY, 0.3));
        var emotions = EmotionMapper.mapEmotions(results, "setback");
        assertThat(emotions).extracting("type").contains(EmotionType.DISAPPOINTMENT);
    }

    @Test
    void interruptionCappedAtZeroPointThree() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.5,
                                           SecDimensions.NOVELTY, 0.1,
                                           SecDimensions.CONDUCIVENESS, 0.0));
        var tendencies = EmotionMapper.mapTendencies(results);
        var interruption = tendencies.stream()
                                     .filter(t -> t.readiness() == ActionReadiness.INTERRUPTION).findFirst();
        assertThat(interruption).isPresent();
        assertThat(interruption.get().intensity()).isLessThanOrEqualTo(0.3);
    }

    // --- negative space: emotions that must NOT fire ---
    // External standards default to 1.0 ("nothing violated"), so a rule keyed only on that
    // dimension fires on almost every event and cancels negative affect at the mood bridge.

    @Test
    void threatDoesNotProduceAdmiration() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.9,
                                           SecDimensions.CONDUCIVENESS, -0.8),
                              SecResult.of("c", SecDimensions.CONTROLLABILITY, 0.2,
                                           SecDimensions.URGENCY, 0.8),
                              SecResult.of("s", SecDimensions.INTERNAL_STANDARDS, 0.9,
                                           SecDimensions.EXTERNAL_STANDARDS, 0.9));
        var emotions = EmotionMapper.mapEmotions(results, "threat");
        assertThat(emotions).extracting("type")
                            .contains(EmotionType.FEAR)
                            .doesNotContain(EmotionType.ADMIRATION, EmotionType.PRIDE, EmotionType.JOY);
        assertThat(netPleasure(emotions)).as("a threat must leave net pleasure clearly negative")
                                         .isLessThan(-0.2);
    }

    @Test
    void threatWithStandardsOmittedDoesNotProduceAdmiration() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.9,
                                           SecDimensions.CONDUCIVENESS, -0.8),
                              SecResult.of("c", SecDimensions.CONTROLLABILITY, 0.2,
                                           SecDimensions.URGENCY, 0.8));
        var emotions = EmotionMapper.mapEmotions(results, "threat");
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.ADMIRATION);
    }

    @Test
    void neutralEventDoesNotProduceAdmirationOrDisappointment() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.6,
                                           SecDimensions.CONDUCIVENESS, 0.0),
                              SecResult.of("n", SecDimensions.NOVELTY, 0.2,
                                           SecDimensions.URGENCY, 0.1));
        var emotions = EmotionMapper.mapEmotions(results, "routine");
        assertThat(emotions).extracting("type")
                            .doesNotContain(EmotionType.ADMIRATION, EmotionType.DISAPPOINTMENT);
    }

    @Test
    void mildlyPositiveEventDoesNotProduceDisappointment() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.CONDUCIVENESS, 0.2));
        var emotions = EmotionMapper.mapEmotions(results, "small-win");
        assertThat(emotions).extracting("type").doesNotContain(EmotionType.DISAPPOINTMENT);
    }

    @Test
    void shameIsNotAccompaniedByAdmiration() {
        var results = List.of(SecResult.of("r", SecDimensions.RELEVANCE, 0.8,
                                           SecDimensions.URGENCY, 0.7),
                              SecResult.of("s", SecDimensions.INTERNAL_STANDARDS, 0.2,
                                           SecDimensions.EXTERNAL_STANDARDS, 0.8));
        var emotions = EmotionMapper.mapEmotions(results, "public-confrontation");
        assertThat(emotions).extracting("type")
                            .contains(EmotionType.SHAME)
                            .doesNotContain(EmotionType.ADMIRATION);
        assertThat(netPleasure(emotions)).isLessThan(0.0);
    }

    /** Intensity-weighted mean pleasure, the same aggregate the appraisal-to-mood bridge uses. */
    private static double netPleasure(List<CognitiveEmotion> emotions) {
        double total = emotions.stream().mapToDouble(e -> e.intensity()).sum();
        if (total <= 0) return 0.0;
        return emotions.stream().mapToDouble(e -> e.intensity() * e.pad().pleasure()).sum() / total;
    }

    private static List<EmotionType> typesFor(Map<String, Double> dims) {
        return EmotionMapper.mapEmotions(List.of(new SecResult("test", dims)), "subject").stream()
                            .map(io.casehub.neocortex.cognitive.CognitiveEmotion::type).toList();
    }

    @Test
    void goodNewsSomeoneElseBroughtAboutIsNotPride() {
        var windfall = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, 0.8,
                              SecDimensions.CONTROLLABILITY, 0.3, SecDimensions.INTERNAL_STANDARDS, 1.0,
                              SecDimensions.EXTERNAL_STANDARDS, 1.0,
                              SecDimensions.SELF_AGENCY, 0.1, SecDimensions.OTHER_AGENCY, 0.9);
        assertThat(typesFor(windfall)).contains(EmotionType.GRATITUDE, EmotionType.ADMIRATION)
                                      .doesNotContain(EmotionType.PRIDE);
    }

    @Test
    void oneOwnAchievementIsPrideAndNotGratitude() {
        var achievement = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, 0.8,
                                 SecDimensions.CONTROLLABILITY, 0.3, SecDimensions.INTERNAL_STANDARDS, 1.0,
                                 SecDimensions.EXTERNAL_STANDARDS, 1.0,
                                 SecDimensions.SELF_AGENCY, 0.9, SecDimensions.OTHER_AGENCY, 0.1);
        assertThat(typesFor(achievement)).contains(EmotionType.PRIDE)
                                         .doesNotContain(EmotionType.GRATITUDE, EmotionType.ADMIRATION);
    }

    @Test
    void aSetbackNobodyCausedIsNotAnger() {
        var badLuck = Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, -0.7,
                             SecDimensions.CONTROLLABILITY, 0.7, SecDimensions.EXTERNAL_STANDARDS, 0.3,
                             SecDimensions.SELF_AGENCY, 0.0, SecDimensions.OTHER_AGENCY, 0.0);
        assertThat(typesFor(badLuck)).doesNotContain(EmotionType.ANGER, EmotionType.REPROACH)
                                     .contains(EmotionType.DISTRESS);
    }

    // --- symmetry: equal and opposite events (long-run audit, finding 3) ---

    private static Map<String, Double> mild(double conduciveness) {
        return Map.of(SecDimensions.RELEVANCE, 0.55, SecDimensions.CONDUCIVENESS, conduciveness,
                      SecDimensions.CONTROLLABILITY, 0.6, SecDimensions.NOVELTY, 0.2, SecDimensions.URGENCY, 0.1,
                      SecDimensions.INTERNAL_STANDARDS, 1.0, SecDimensions.EXTERNAL_STANDARDS, 1.0,
                      SecDimensions.SELF_AGENCY, 0.3, SecDimensions.OTHER_AGENCY, 0.6);
    }

    private static double[] centre(Map<String, Double> dims) {
        return io.casehub.neocortex.cognition.mood.EmotionCentre.of(
                EmotionMapper.mapEmotions(List.of(new SecResult("t", dims)), "s"));
    }

    @Test
    void equalAndOppositeMildEventsPullPleasureByEqualAmounts() {
        double good = centre(mild(0.4))[0];
        double bad = centre(mild(-0.4))[0];
        assertThat(good).isPositive();
        assertThat(bad).isNegative();
        assertThat(Math.abs(good + bad)).as("good %.3f bad %.3f", good, bad).isLessThan(0.25 * Math.abs(bad));
    }

    @Test
    void aMildFavourIsGratitudeAsAMildSlightIsAnger() {
        assertThat(typesFor(mild(0.4))).contains(EmotionType.GRATITUDE).doesNotContain(EmotionType.ADMIRATION);
        assertThat(typesFor(mild(-0.4))).contains(EmotionType.ANGER).doesNotContain(EmotionType.REPROACH);
    }

    @Test
    void admirationScalesWithHowGoodTheOthersActWas() {
        var modest = new java.util.HashMap<>(mild(0.7));
        var great = new java.util.HashMap<>(mild(0.95));
        double a = EmotionMapper.mapEmotions(List.of(new SecResult("t", modest)), "s").stream()
                                .filter(e -> e.type() == EmotionType.ADMIRATION).findFirst().orElseThrow().intensity();
        double b = EmotionMapper.mapEmotions(List.of(new SecResult("t", great)), "s").stream()
                                .filter(e -> e.type() == EmotionType.ADMIRATION).findFirst().orElseThrow().intensity();
        assertThat(b).isGreaterThan(a);
    }

    @Test
    void aNovelNeutralEventIsInterestNotHope() {
        var dims = Map.of(SecDimensions.RELEVANCE, 0.7, SecDimensions.NOVELTY, 0.8, SecDimensions.CONDUCIVENESS, 0.0);
        assertThat(typesFor(dims)).contains(EmotionType.INTEREST).doesNotContain(EmotionType.HOPE);
    }
}
