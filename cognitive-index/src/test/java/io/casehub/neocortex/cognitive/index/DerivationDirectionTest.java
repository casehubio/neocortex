package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.index.DispositionVocabulary.Axis;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import static io.casehub.neocortex.cognitive.index.PersonalityFacet.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Table of (input trait, output parameter, expected sign): the sign of output(high) - output(low)
 * must match. Facets go 0.1 -> 0.9; ordered axes go from their low to their high canonical term.
 */
class DerivationDirectionTest {

    private static final DispositionAxes MID = DispositionVocabularyContractTest.NEUTRAL;
    private static final List<WeightedTerm> BALANCED = List.of(
            new WeightedTerm("ni", 1), new WeightedTerm("ne", 1), new WeightedTerm("si", 1), new WeightedTerm("se", 1),
            new WeightedTerm("ti", 1), new WeightedTerm("te", 1), new WeightedTerm("fi", 1), new WeightedTerm("fe", 1));

    /** Everything a direction row can read, derived from one descriptor. */
    record Out(CognitiveDefaults d) {}

    record Row(String input, String output, Function<Double, Out> lowHigh, ToDoubleFunction<Out> out, int sign) {}

    private static final List<Row> ROWS = new ArrayList<>();

    private static Out derive(DispositionAxes axes, List<PersonalityFacet> facets) {
        return new Out(CognitiveDerivationEngine.derive(new DescriptorView("a", axes, BALANCED, List.of(), null, facets)));
    }

    private static void facet(String facet, String output, ToDoubleFunction<Out> out, int sign) {
        ROWS.add(new Row(facet, output, s -> derive(MID, List.of(new PersonalityFacet(facet, s, "t"))), out, sign));
    }

    private static void axis(Axis axis, String low, String high, String output, ToDoubleFunction<Out> out, int sign) {
        var neutralFacets = List.of(new PersonalityFacet(ANXIOUSNESS, 0.5, "t"));
        ROWS.add(new Row(axis.field() + " " + low + "->" + high, output,
                         s -> derive(axis.with(MID, s < 0.5 ? low : high), neutralFacets), out, sign));
    }

    static {
        // Appraisal
        facet(ANXIOUSNESS, "fearOnsetThreshold", o -> o.d().appraisalWeights().fearOnsetThreshold(), -1);
        facet(EMOTIONAL_LABILITY, "fearOnsetThreshold", o -> o.d().appraisalWeights().fearOnsetThreshold(), -1);
        facet(DEPRESSIVITY, "fearOnsetThreshold", o -> o.d().appraisalWeights().fearOnsetThreshold(), -1);
        facet(RISK_TAKING, "fearOnsetThreshold", o -> o.d().appraisalWeights().fearOnsetThreshold(), +1);
        axis(Axis.RISK_APPETITE, "conservative", "bold", "fearOnsetThreshold", o -> o.d().appraisalWeights().fearOnsetThreshold(), +1);
        facet(EMOTIONAL_LABILITY, "urgencyWeight", o -> o.d().appraisalWeights().urgencyWeight(), +1);
        facet(IMPULSIVITY, "urgencyWeight", o -> o.d().appraisalWeights().urgencyWeight(), +1);
        facet(CALLOUSNESS, "relationshipWeight", o -> o.d().appraisalWeights().relationshipWeight(), -1);
        facet(SEPARATION_INSECURITY, "relationshipWeight", o -> o.d().appraisalWeights().relationshipWeight(), +1);
        axis(Axis.SOCIAL_ORIENT, "independent", "collaborative", "relationshipWeight", o -> o.d().appraisalWeights().relationshipWeight(), +1);
        facet(RIGID_PERFECTIONISM, "selfStandardsStrictness", o -> o.d().appraisalWeights().selfStandardsStrictness(), +1);
        facet(IRRESPONSIBILITY, "selfStandardsStrictness", o -> o.d().appraisalWeights().selfStandardsStrictness(), -1);
        axis(Axis.RULE_FOLLOWING, "flexible", "strict", "selfStandardsStrictness", o -> o.d().appraisalWeights().selfStandardsStrictness(), +1);
        facet(HOSTILITY, "otherStandardsStrictness", o -> o.d().appraisalWeights().otherStandardsStrictness(), +1);
        facet(SUSPICIOUSNESS, "otherStandardsStrictness", o -> o.d().appraisalWeights().otherStandardsStrictness(), +1);
        axis(Axis.SOCIAL_ORIENT, "independent", "collaborative", "otherStandardsStrictness", o -> o.d().appraisalWeights().otherStandardsStrictness(), -1);
        // Mood baseline
        facet(ANXIOUSNESS, "mood.pleasure", o -> o.d().moodBaseline().pleasure(), -1);
        facet(ANXIOUSNESS, "mood.arousal", o -> o.d().moodBaseline().arousal(), +1);
        facet(ANXIOUSNESS, "mood.dominance", o -> o.d().moodBaseline().dominance(), -1);
        facet(EMOTIONAL_LABILITY, "mood.arousal", o -> o.d().moodBaseline().arousal(), +1);
        facet(ANHEDONIA, "mood.pleasure", o -> o.d().moodBaseline().pleasure(), -1);
        facet(DEPRESSIVITY, "mood.pleasure", o -> o.d().moodBaseline().pleasure(), -1);
        facet(DEPRESSIVITY, "mood.dominance", o -> o.d().moodBaseline().dominance(), -1);
        facet(WITHDRAWAL, "mood.dominance", o -> o.d().moodBaseline().dominance(), -1);
        axis(Axis.RISK_APPETITE, "conservative", "bold", "mood.pleasure", o -> o.d().moodBaseline().pleasure(), +1);
        axis(Axis.SOCIAL_ORIENT, "independent", "collaborative", "mood.arousal", o -> o.d().moodBaseline().arousal(), +1);
        axis(Axis.AUTONOMY, "directed", "autonomous", "mood.dominance", o -> o.d().moodBaseline().dominance(), +1);
        // Social cognition
        facet(SUSPICIOUSNESS, "trustFormationRate", o -> o.d().socialCognition().trustFormationRate(), -1);
        axis(Axis.SOCIAL_ORIENT, "independent", "collaborative", "trustFormationRate", o -> o.d().socialCognition().trustFormationRate(), +1);
        // CBR
        facet(IMPULSIVITY, "cbr.minSimilarity", o -> o.d().cbrStrategy().minSimilarity(), -1);
        axis(Axis.RULE_FOLLOWING, "flexible", "strict", "cbr.minSimilarity", o -> o.d().cbrStrategy().minSimilarity(), +1);
        facet(IRRESPONSIBILITY, "cbr.temporalDecayDays", o -> o.d().cbrStrategy().temporalDecayDays(), -1);
        facet(ANHEDONIA, "cbr.temporalDecayDays", o -> o.d().cbrStrategy().temporalDecayDays(), -1);
        // Habituation
        facet(IMPULSIVITY, "habituationRate", o -> o.d().habituationConfig().habituationRate(), +1);
        facet(ANXIOUSNESS, "habituationRate", o -> o.d().habituationConfig().habituationRate(), -1);
        facet(ANXIOUSNESS, "noveltyThreshold", o -> o.d().habituationConfig().noveltyThreshold(), -1);
        facet(RISK_TAKING, "noveltyThreshold", o -> o.d().habituationConfig().noveltyThreshold(), +1);
        facet(PERSEVERATION, "habituationRate", o -> o.d().habituationConfig().habituationRate(), -1);
        // risk axis → habituationRate: removed 2026-12-12 (B9), restored 2026-12-13 under the provenance rule
        // (label "contested" at CognitiveDerivationEngine.RISK_HABITUATION_RATE). The row is the pre-removal one.
        axis(Axis.RISK_APPETITE, "conservative", "bold", "habituationRate", o -> o.d().habituationConfig().habituationRate(), +1);
        axis(Axis.RULE_FOLLOWING, "flexible", "strict", "repetitionTolerance", o -> o.d().habituationConfig().repetitionTolerance(), +1);
        // Regulation
        facet(EMOTIONAL_LABILITY, "reappraisalCapacity", o -> o.d().regulationDefaults().reappraisalCapacity(), -1);
        facet(RESTRICTED_AFFECTIVITY, "suppressionCapacity", o -> o.d().regulationDefaults().suppressionCapacity(), +1);
        facet(CALLOUSNESS, "socialRegulationTendency", o -> o.d().regulationDefaults().socialRegulationTendency(), -1);
        facet(WITHDRAWAL, "socialRegulationTendency", o -> o.d().regulationDefaults().socialRegulationTendency(), -1);
        axis(Axis.RULE_FOLLOWING, "flexible", "strict", "reappraisalCapacity", o -> o.d().regulationDefaults().reappraisalCapacity(), -1);
        axis(Axis.RISK_APPETITE, "conservative", "bold", "suppressionCapacity", o -> o.d().regulationDefaults().suppressionCapacity(), -1);
        axis(Axis.SOCIAL_ORIENT, "independent", "collaborative", "socialRegulationTendency", o -> o.d().regulationDefaults().socialRegulationTendency(), +1);
        // Coping
        facet(ANXIOUSNESS, "avoidanceTendency", o -> o.d().copingDefaults().avoidanceTendency(), +1);
        facet(ANXIOUSNESS, "acceptanceTendency", o -> o.d().copingDefaults().acceptanceTendency(), -1);
        facet(IMPULSIVITY, "planfulTendency", o -> o.d().copingDefaults().planfulTendency(), -1);
        facet(IRRESPONSIBILITY, "planfulTendency", o -> o.d().copingDefaults().planfulTendency(), -1);
        facet(DISTRACTIBILITY, "planfulTendency", o -> o.d().copingDefaults().planfulTendency(), -1);
        facet(IRRESPONSIBILITY, "disengagementTendency", o -> o.d().copingDefaults().disengagementTendency(), +1);
        // Recurring thought (lower threshold = classified sooner)
        facet(ANXIOUSNESS, "fixationThreshold", o -> o.d().recurringThoughtConfig().fixationThreshold(), -1);
        facet(PERSEVERATION, "fixationThreshold", o -> o.d().recurringThoughtConfig().fixationThreshold(), -1);
        facet(DEPRESSIVITY, "ruminationThreshold", o -> o.d().recurringThoughtConfig().ruminationThreshold(), -1);
        facet(WITHDRAWAL, "ruminationThreshold", o -> o.d().recurringThoughtConfig().ruminationThreshold(), -1);
        // Capacity
        facet(IMPULSIVITY, "workingMemorySpan", o -> o.d().capacityConfig().workingMemorySpan(), -1);
        facet(DISTRACTIBILITY, "workingMemorySpan", o -> o.d().capacityConfig().workingMemorySpan(), -1);
        facet(ANXIOUSNESS, "associativeReach", o -> o.d().capacityConfig().associativeReach(), -1);
        // Resource pool
        facet(IMPULSIVITY, "maxEffort", o -> o.d().cognitiveResourcePoolConfig().maxEffort(), -1);
        facet(IRRESPONSIBILITY, "maxEffort", o -> o.d().cognitiveResourcePoolConfig().maxEffort(), -1);
        facet(RIGID_PERFECTIONISM, "maxEffort", o -> o.d().cognitiveResourcePoolConfig().maxEffort(), +1);
        // Search budget
        facet(ANXIOUSNESS, "pathologicalThreshold", o -> o.d().searchBudgetConfig().pathologicalThreshold(), -1);
        facet(RISK_TAKING, "breadthSteepness", o -> o.d().searchBudgetConfig().breadthSteepness(), +1);
        // Extraction bias, graph structure
        facet(CALLOUSNESS, "relationshipBias", o -> o.d().extractionBias().relationshipBias(), -1);
        facet(EMOTIONAL_LABILITY, "affectSensitivity", o -> o.d().extractionBias().affectSensitivity(), +1);
        facet(RESTRICTED_AFFECTIVITY, "affectSensitivity", o -> o.d().extractionBias().affectSensitivity(), -1);
        facet(WITHDRAWAL, "connectiveBias", o -> o.d().graphStructure().connectiveBias(), -1);
        // Curiosity
        facet(ANHEDONIA, "curiosity.STRUCTURAL", o -> o.d().curiosity().categoryWeight("STRUCTURAL"), -1);
        facet(RISK_TAKING, "curiosity.CENTRALITY", o -> o.d().curiosity().categoryWeight("CENTRALITY"), +1);
        axis(Axis.AUTONOMY, "directed", "autonomous", "curiosity.STRUCTURAL", o -> o.d().curiosity().categoryWeight("STRUCTURAL"), +1);
        axis(Axis.RULE_FOLLOWING, "flexible", "strict", "curiosity.QUALITY", o -> o.d().curiosity().categoryWeight("QUALITY"), +1);
    }

    @Test
    void everyRowMovesInTheExpectedDirection() {
        var failures = new ArrayList<String>();
        for (Row r : ROWS) {
            double lo = r.out().applyAsDouble(r.lowHigh().apply(0.1));
            double hi = r.out().applyAsDouble(r.lowHigh().apply(0.9));
            double diff = hi - lo;
            if (Math.signum(diff) != r.sign()) {
                failures.add(String.format("%s -> %s expected %+d, got %.4f -> %.4f", r.input(), r.output(), r.sign(), lo, hi));
            }
        }
        assertThat(failures).isEmpty();
    }
}
