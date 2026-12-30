package io.casehub.neocortex.cognition.coping;

import io.casehub.neocortex.cognition.appraisal.AppraisalContext;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognition.appraisal.PerceivedSituation;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.CopingDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.casehub.neocortex.cognition.coping.CopingStrategy.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which ways of coping a situation leaves open, and what reaches the coping step. Sources, arguments and the
 * predictions this was held to: {@code docs/research/2026-12-27-coping-choice-protocol.md}, sections 9 and 10.
 */
class CopingChoiceTest {

    /** Control, still to come, novelty, own part, the other's part. */
    private record Case(double control, double ahead, double novelty, double self, double other) {
        Map<String, Double> checks() {
            return Map.of("controllability", control, "still-to-come", ahead, "novelty", novelty,
                          "self-agency", self, "other-agency", other);
        }
    }

    private static Case at(double control, double ahead) {return new Case(control, ahead, 0.3, 0.5, 0.5);}

    private static final Case HOPELESS_AHEAD = at(0.1, 0.9), HOPELESS_OVER = at(0.1, 0.1), MIDDLING = at(0.45, 0.5),
            SOLVABLE = at(0.9, 0.9), GUILT = at(0.9, 0.1);

    private static final CopingDefaults INCLINED = new CopingDefaults(0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5);
    private static final CopingDefaults DISINCLINED = new CopingDefaults(0.5, 0.5, 0.5, 0.5, 0.5, 0.49, 0.49, 0.49);

    private static final Map<CopingStrategy, List<Case>> OPEN = new EnumMap<>(CopingStrategy.class);
    private static final Map<CopingStrategy, List<Case>> CLOSED = new EnumMap<>(CopingStrategy.class);

    private static void when(CopingStrategy s, List<Case> open, List<Case> closed) {
        OPEN.put(s, open);
        CLOSED.put(s, closed);
    }

    static {
        when(PLANNING, List.of(SOLVABLE, MIDDLING, GUILT, at(0.3, 0.5)), List.of(HOPELESS_AHEAD, HOPELESS_OVER));
        when(SEEK_INSTRUMENTAL_SUPPORT, List.of(SOLVABLE, MIDDLING, at(0.3, 0.5)), List.of(HOPELESS_AHEAD));
        when(ACTIVE_CONFRONTATION, List.of(SOLVABLE, MIDDLING), List.of(HOPELESS_AHEAD));
        when(SEEK_INFORMATION, List.of(SOLVABLE, at(0.45, 0.7), new Case(0.45, 0.1, 0.7, 0, 0)), List.of(MIDDLING, HOPELESS_AHEAD));
        when(POSITIVE_REINTERPRETATION, List.of(HOPELESS_AHEAD, MIDDLING, GUILT, at(0.6, 0.5)), List.of(SOLVABLE));
        when(MENTAL_DISENGAGEMENT, List.of(HOPELESS_AHEAD, MIDDLING, GUILT), List.of(SOLVABLE));
        when(SUPPRESS_INFORMATION, List.of(HOPELESS_AHEAD, MIDDLING, GUILT), List.of(SOLVABLE));
        when(WISHFUL_THINKING, List.of(HOPELESS_AHEAD, MIDDLING), List.of(SOLVABLE, HOPELESS_OVER, at(0.1, 0.2)));
        when(PROCRASTINATION, List.of(HOPELESS_AHEAD, MIDDLING), List.of(SOLVABLE, HOPELESS_OVER));
        when(SHIFT_RESPONSIBILITY, List.of(HOPELESS_AHEAD, GUILT, new Case(0.1, 0.5, 0, 0.3, 0.3)),
             List.of(SOLVABLE, new Case(0.1, 0.5, 0, 0.29, 0.9), new Case(0.1, 0.5, 0, 0.9, 0.29)));
        when(AVOIDANCE, List.of(HOPELESS_AHEAD, MIDDLING, SOLVABLE), List.of(HOPELESS_OVER, GUILT));
        when(RESIGNATION, List.of(HOPELESS_AHEAD), List.of(HOPELESS_OVER, MIDDLING, SOLVABLE, at(0.3, 0.9)));
        when(ACCEPTANCE, List.of(HOPELESS_AHEAD, HOPELESS_OVER, GUILT), List.of(MIDDLING, SOLVABLE));
        when(DENIAL, List.of(HOPELESS_AHEAD, HOPELESS_OVER, MIDDLING, SOLVABLE, GUILT), List.of());
        when(SEEK_EMOTIONAL_SUPPORT, List.of(HOPELESS_AHEAD, HOPELESS_OVER, MIDDLING, SOLVABLE, GUILT), List.of());
        when(SUPPRESSION, List.of(HOPELESS_AHEAD, HOPELESS_OVER, MIDDLING, SOLVABLE, GUILT), List.of());
    }

    @ParameterizedTest
    @EnumSource
    void isOpenOnlyWhereItHasSomethingToActOn(CopingStrategy s) {
        assertThat(OPEN.get(s)).isNotEmpty().allSatisfy(c -> assertThat(CopingStrategyPredictor.open(s, c.checks(), INCLINED)).isTrue());
        assertThat(CLOSED.get(s)).allSatisfy(c -> assertThat(CopingStrategyPredictor.open(s, c.checks(), INCLINED)).isFalse());
    }

    @ParameterizedTest
    @EnumSource
    void aPersonLessInclinedThanNeutralIsNotOfferedTheThreeWithATendencyOfTheirOwn(CopingStrategy s) {
        boolean own = Set.of(ACTIVE_CONFRONTATION, MENTAL_DISENGAGEMENT, SUPPRESSION).contains(s);
        assertThat(OPEN.get(s)).allSatisfy(c -> assertThat(CopingStrategyPredictor.open(s, c.checks(), DISINCLINED)).isEqualTo(!own));
    }

    /** Absent is the middle for control and time, and nobody's part for the cause. */
    @ParameterizedTest
    @EnumSource
    void aCheckThatWasNotStatedNeitherOpensNorClosesByItself(CopingStrategy s) {
        assertThat(CopingStrategyPredictor.open(s, Map.of(), INCLINED))
                .isEqualTo(!Set.of(SEEK_INFORMATION, SHIFT_RESPONSIBILITY, RESIGNATION, ACCEPTANCE).contains(s));
    }

    /** From a person and a situation, through the loop, to the message; and what the coping step answers is what is done. */
    @ParameterizedTest
    @EnumSource
    void reachesTheCopingStepAndIsCarriedOut(CopingStrategy s) {
        var steers = new ArrayList<CopingPrediction>();
        var messages = new ArrayList<String>();
        var step = new CopingGenerationPhase(null) {
            @Override
            public CopingResult generate(AppraisalContext context, CopingState state, CopingPrediction steer, CopingDefaults person) {
                steers.add(steer);
                messages.add(buildUserMessage(context, state, steer, person));
                return new CopingResult(s, "that is how it is", List.of(), List.of(), List.of());
            }
        };
        var state = new CopingMicroLoop(new CopingStrategyPredictor(), step, c -> felt(OPEN.get(s).getFirst()), new CopingConfig(0.6, 1))
                .execute(context(), felt(OPEN.get(s).getFirst()), ledBy(s), null, null);
        assertThat(steers.getFirst().strategies()).contains(s);
        assertThat(messages.getFirst().lines().findFirst().orElseThrow())
                .startsWith(steers.getFirst().strategies().size() > 1 ? "Open strategies (" : "Pinned strategy: ").contains(s.name());
        assertThat(state.strategiesAttempted()).extracting(CopingStrategyAttempt::strategy).containsExactly(s);
    }

    /** Issue 1489: the second message used to ask for the strategy just tried and for a different one. */
    @Test
    void whatWasJustTriedIsNotAskedForAgain() {
        var steers = new ArrayList<CopingPrediction>();
        var step = new CopingGenerationPhase(null) {
            @Override
            public CopingResult generate(AppraisalContext context, CopingState state, CopingPrediction steer, CopingDefaults person) {
                steers.add(steer);
                return new CopingResult(steer.strategies().getFirst(), "still here", List.of(), List.of(), List.of());
            }
        };
        new CopingMicroLoop(new CopingStrategyPredictor(), step, c -> felt(SOLVABLE), new CopingConfig(0.6, 3))
                .execute(context(), felt(SOLVABLE), ledBy(PLANNING), null, null);
        assertThat(steers).hasSize(3);
        var tried = new ArrayList<CopingStrategy>();
        for (var steer : steers) {
            assertThat(steer.strategies()).noneMatch(tried::contains);
            tried.add(steer.strategies().getFirst());
        }
    }

    @Test
    void twoFamiliesWithTheSameTendencyAreSettledByAFixedOrder() {
        var steer = new CopingStrategyPredictor().predict(DISINCLINED, MIDDLING.checks(), felt(MIDDLING).emotions(), null, null);
        assertThat(steer.orElseThrow().strategies()).containsExactly(PLANNING);
    }

    /** Hunter and Boyle (2004): bullied children who felt no control used more wishful thinking. Direction only. */
    @Test
    void wishfulThinkingGoesWithHavingNoControl() {
        assertThat(offered(anxious(0.8), HOPELESS_AHEAD)).contains(WISHFUL_THINKING);
        assertThat(offered(anxious(0.8), SOLVABLE)).doesNotContain(WISHFUL_THINKING);
        assertThat(offered(anxious(0.2), HOPELESS_AHEAD)).doesNotContain(WISHFUL_THINKING);
    }

    /**
     * FINDING (protocol, section 10): neuroticism goes with more support seeking (Connor-Smith and Flachsbart 2007,
     * abstract), and here it takes the place of it. The support tendency reads no anxious trait. When this fails,
     * the derivation was mended: turn it round.
     */
    @Test
    void findingAnAnxiousPersonIsNotLedToSupport() {
        assertThat(offered(anxious(0.2), SOLVABLE)).isNotEmpty();
        assertThat(derive(Map.of(PersonalityFacet.ANXIOUSNESS, 0.2)).supportSeekingTendency())
                .isEqualTo(derive(Map.of(PersonalityFacet.ANXIOUSNESS, 0.8)).supportSeekingTendency());
    }

    /** FINDING (protocol, section 10): being irresponsible or distractible does not change how planful a person is. */
    @Test
    void findingCarelessnessDoesNotReachPlanning() {
        for (var trait : List.of(PersonalityFacet.IRRESPONSIBILITY, PersonalityFacet.DISTRACTIBILITY)) {
            assertThat(derive(Map.of(trait, 0.2)).planfulTendency()).as(trait).isEqualTo(derive(Map.of(trait, 0.8)).planfulTendency());
        }
        assertThat(derive(Map.of(PersonalityFacet.IMPULSIVITY, 0.2)).planfulTendency())
                .isGreaterThan(derive(Map.of(PersonalityFacet.IMPULSIVITY, 0.8)).planfulTendency());
    }

    private static List<CopingStrategy> offered(CopingDefaults person, Case situation) {
        return new CopingStrategyPredictor().predict(person, situation.checks(), felt(situation).emotions(), null, null)
                .map(CopingPrediction::strategies).orElse(List.of());
    }

    private static CopingDefaults anxious(double level) {
        return derive(Map.of(PersonalityFacet.ANXIOUSNESS, level, PersonalityFacet.EMOTIONAL_LABILITY, level));
    }

    private static CopingDefaults derive(Map<String, Double> traits) {
        var axes = new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising");
        return CognitiveDerivationEngine.deriveCopingDefaults(axes, new HashMap<>(traits).entrySet().stream()
                .map(e -> new PersonalityFacet(e.getKey(), e.getValue(), "test")).toList());
    }

    private static CopingDefaults ledBy(CopingStrategy s) {
        return switch (s) {
            case PLANNING, ACTIVE_CONFRONTATION -> new CopingDefaults(0.9, 0.1, 0.2, 0.3, 0.1, 0.7, 0.5, 0.5);
            case POSITIVE_REINTERPRETATION, SEEK_INFORMATION -> new CopingDefaults(0.1, 0.9, 0.2, 0.3, 0.1, 0.7, 0.5, 0.5);
            case SEEK_INSTRUMENTAL_SUPPORT, SEEK_EMOTIONAL_SUPPORT -> new CopingDefaults(0.1, 0.1, 0.2, 0.9, 0.1, 0.7, 0.5, 0.5);
            case ACCEPTANCE -> new CopingDefaults(0.1, 0.1, 0.2, 0.3, 0.9, 0.7, 0.5, 0.5);
            default -> new CopingDefaults(0.1, 0.1, 0.9, 0.3, 0.1, 0.7, 0.5, 0.5);
        };
    }

    private static AppraisalResult felt(Case c) {
        return new AppraisalResult(List.of(new CognitiveEmotion(EmotionType.DISTRESS, 0.7, "x", Instant.EPOCH, EmotionSource.INTRINSIC,
                AlmaPadTable.project(EmotionType.DISTRESS, 0.7))), List.of(), HabituationState.empty(), null, c.checks());
    }

    private static AppraisalContext context() {
        return new AppraisalContext("a", PerceivedSituation.passThrough("something happened"), List.of(), null,
                HabituationConfig.defaults(), HabituationState.empty(), null);
    }
}
