/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognition.coping;

import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.regulation.CognitiveLoadLevel;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.CopingDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which ways of coping are open to this person in this situation.
 *
 * <p>The situation closes a way of coping when what it acts on is missing, or when a source sets it against the
 * situation ({@link #open}). The person's tendencies then choose the family. One way left open in it is named; when
 * there are more, all are passed on and the coping step chooses, because nothing read says how people choose among
 * them.
 *
 * <p>The conditions start from the EMA model (Marsella &amp; Gratch 2009, full text; Gratch &amp; Marsella 2004,
 * section 4.5) and depart from it where a finding or an argument goes against it. Sources, arguments and predictions:
 * {@code docs/research/2026-12-27-coping-choice-protocol.md}, section 9. Self-conscious emotions: Nathanson (1992).
 */
public class CopingStrategyPredictor {

    /** PROVENANCE(coping.open.controlBoundaries): unsourced. */
    static final double HIGH_CONTROLLABILITY = 0.6;
    static final double LOW_CONTROLLABILITY = 0.3;
    static final double MILD_DISTRESS_THRESHOLD = 0.40;
    static final double AVOIDANCE_TENDENCY_THRESHOLD = 0.6;
    static final double HIGH_CONFIDENCE = 0.75;
    static final double FAMILY_CONFIDENCE = 0.55;

    /** At or above it a check is high, at or below {@link #OVER} settled: the anchors the appraisal step is given.
     * PROVENANCE(coping.open.anchors): engineering choice. */
    static final double HIGH_ANCHOR = 0.7;
    static final double OVER = 0.2;
    /** From here on somebody had a part in causing it. PROVENANCE(coping.open.hadAPart): engineering choice. */
    static final double HAD_A_PART = 0.3;
    /** The neutral value of a derived tendency. PROVENANCE(coping.open.neutralTendency): engineering choice. */
    static final double NEUTRAL_TENDENCY = 0.5;

    private static final Set<CopingStrategy> LOW_COST_STRATEGIES = EnumSet.of(
            CopingStrategy.SUPPRESSION, CopingStrategy.AVOIDANCE,
            CopingStrategy.MENTAL_DISENGAGEMENT, CopingStrategy.RESIGNATION);

    private static final Set<EmotionType> SELF_CONSCIOUS = EnumSet.of(
            EmotionType.SHAME, EmotionType.REMORSE);

    private static final Set<EmotionType> UNCONTROLLABLE_EMOTIONS = EnumSet.of(
            EmotionType.FEAR, EmotionType.DISTRESS, EmotionType.FEARS_CONFIRMED);

    private record Family(String label, double tendency, List<CopingStrategy> strategies) {}

    /**
     * In a fixed order, which settles a tie between two tendencies the same way in every run.
     * PROVENANCE(coping.family.order): engineering choice.
     */
    private static List<Family> families(CopingDefaults person) {
        return List.of(
                new Family("planful", person.planfulTendency(),
                           List.of(CopingStrategy.PLANNING, CopingStrategy.ACTIVE_CONFRONTATION)),
                new Family("reinterpretation", person.reinterpretationTendency(),
                           List.of(CopingStrategy.POSITIVE_REINTERPRETATION, CopingStrategy.SEEK_INFORMATION)),
                new Family("avoidance", person.avoidanceTendency(),
                           List.of(CopingStrategy.AVOIDANCE, CopingStrategy.MENTAL_DISENGAGEMENT,
                                   CopingStrategy.DENIAL, CopingStrategy.WISHFUL_THINKING,
                                   CopingStrategy.SUPPRESS_INFORMATION, CopingStrategy.SUPPRESSION,
                                   CopingStrategy.PROCRASTINATION, CopingStrategy.RESIGNATION,
                                   CopingStrategy.SHIFT_RESPONSIBILITY)),
                new Family("support", person.supportSeekingTendency(),
                           List.of(CopingStrategy.SEEK_INSTRUMENTAL_SUPPORT, CopingStrategy.SEEK_EMOTIONAL_SUPPORT)),
                new Family("acceptance", person.acceptanceTendency(), List.of(CopingStrategy.ACCEPTANCE)));
    }

    public CopingStrategyPredictor() {}

    public Optional<CopingPrediction> predict(
            @Nullable CopingDefaults defaults,
            Map<String, Double> secDimensions,
            List<CognitiveEmotion> emotions,
            @Nullable DispositionAxes axes,
            @Nullable CognitiveLoadLevel cognitiveLoad) {
        return predict(defaults, secDimensions, emotions, axes, cognitiveLoad, Set.of());
    }

    /** @param tried ways of coping already tried in this episode, which are not offered again */
    public Optional<CopingPrediction> predict(
            @Nullable CopingDefaults defaults,
            Map<String, Double> secDimensions,
            List<CognitiveEmotion> emotions,
            @Nullable DispositionAxes axes,
            @Nullable CognitiveLoadLevel cognitiveLoad,
            Set<CopingStrategy> tried) {

        if (defaults == null || emotions.isEmpty()) {
            return Optional.empty();
        }

        CognitiveEmotion dominant = dominantEmotion(emotions);

        var viable = EnumSet.allOf(CopingStrategy.class);
        if (cognitiveLoad == CognitiveLoadLevel.HIGH) {
            viable.retainAll(LOW_COST_STRATEGIES);
        }
        viable.removeAll(tried);

        // Self-conscious emotion in somebody given to avoiding (Nathanson 1992). What is avoided is being seen,
        // so it holds for a thing that is over as well.
        if (SELF_CONSCIOUS.contains(dominant.type()) && viable.contains(CopingStrategy.AVOIDANCE)) {
            boolean avoidantPersonality = defaults.avoidanceTendency() > AVOIDANCE_TENDENCY_THRESHOLD;
            boolean avoidantConflict = axes != null && "avoiding".equals(axes.conflictMode());
            if (avoidantPersonality || avoidantConflict) {
                return Optional.of(CopingPrediction.of(CopingStrategy.AVOIDANCE, HIGH_CONFIDENCE));
            }
        }

        boolean mildDistress = dominant.intensity() < MILD_DISTRESS_THRESHOLD
                && UNCONTROLLABLE_EMOTIONS.contains(dominant.type());
        if (!mildDistress) {
            viable.removeIf(s -> !open(s, secDimensions, defaults));
        }

        // PROVENANCE(coping.family.passedOnWhole): first principles
        return families(defaults).stream()
                .map(f -> new Family(f.label, f.tendency, f.strategies.stream().filter(viable::contains).toList()))
                .filter(f -> !f.strategies.isEmpty())
                .sorted(Comparator.comparingDouble(Family::tendency).reversed())
                .findFirst()
                .map(f -> f.strategies.size() == 1
                        ? CopingPrediction.of(f.strategies.getFirst(), HIGH_CONFIDENCE)
                        : new CopingPrediction(f.strategies, FAMILY_CONFIDENCE, f.label));
    }

    /**
     * Whether a way of coping has something to act on here. A check that was not stated counts as in the middle, an
     * unstated part in the cause as none.
     *
     * <p>Each condition carries its label; the register has the citation or the argument.
     */
    static boolean open(CopingStrategy strategy, Map<String, Double> checks, CopingDefaults person) {
        double control = checks.getOrDefault(SecDimensions.CONTROLLABILITY, 0.5);
        double ahead   = checks.getOrDefault(SecDimensions.STILL_TO_COME, 0.5);
        boolean over     = ahead <= OVER;
        boolean helpless = control < LOW_CONTROLLABILITY;
        // Control over a thing that is over says whether there was a choice, not that it can still be changed.
        boolean changeable = control > HIGH_CONTROLLABILITY && !over;

        return switch (strategy) {
            // PROVENANCE(coping.open.PLANNING+SEEK_INSTRUMENTAL_SUPPORT): published model
            case PLANNING, SEEK_INSTRUMENTAL_SUPPORT -> !helpless;
            // PROVENANCE(coping.open.ACTIVE_CONFRONTATION): first principles
            case ACTIVE_CONFRONTATION -> !helpless && person.confrontationTendency() >= NEUTRAL_TENDENCY;
            // PROVENANCE(coping.open.SEEK_INFORMATION): published model
            case SEEK_INFORMATION -> !helpless && (ahead >= HIGH_ANCHOR
                                                   || checks.getOrDefault(SecDimensions.NOVELTY, 0.5) >= HIGH_ANCHOR);
            // PROVENANCE(coping.open.POSITIVE_REINTERPRETATION+SUPPRESS_INFORMATION): published model
            case POSITIVE_REINTERPRETATION, SUPPRESS_INFORMATION -> !changeable;
            // PROVENANCE(coping.open.MENTAL_DISENGAGEMENT): published finding
            case MENTAL_DISENGAGEMENT -> !changeable && person.disengagementTendency() >= NEUTRAL_TENDENCY;
            // PROVENANCE(coping.open.WISHFUL_THINKING): contested
            case WISHFUL_THINKING -> !changeable && !over;
            // PROVENANCE(coping.open.PROCRASTINATION): published model
            case PROCRASTINATION -> !changeable && !over;
            // PROVENANCE(coping.open.SHIFT_RESPONSIBILITY): published model
            case SHIFT_RESPONSIBILITY -> !changeable
                    && checks.getOrDefault(SecDimensions.SELF_AGENCY, 0.0) >= HAD_A_PART
                    && checks.getOrDefault(SecDimensions.OTHER_AGENCY, 0.0) >= HAD_A_PART;
            // PROVENANCE(coping.open.AVOIDANCE): contested
            case AVOIDANCE -> !over;
            // PROVENANCE(coping.open.RESIGNATION): published model
            case RESIGNATION -> helpless && !over;
            // PROVENANCE(coping.open.ACCEPTANCE): published model
            case ACCEPTANCE -> helpless || over;
            // PROVENANCE(coping.open.SUPPRESSION): first principles
            case SUPPRESSION -> person.suppressionTendency() >= NEUTRAL_TENDENCY;
            // PROVENANCE(coping.open.DENIAL): published model
            case DENIAL -> true;
            // PROVENANCE(coping.open.SEEK_EMOTIONAL_SUPPORT): first principles
            case SEEK_EMOTIONAL_SUPPORT -> true;
        };
    }

    private static CognitiveEmotion dominantEmotion(List<CognitiveEmotion> emotions) {
        return emotions.stream()
                .max((a, b) -> Double.compare(a.intensity(), b.intensity()))
                .orElseThrow();
    }
}
