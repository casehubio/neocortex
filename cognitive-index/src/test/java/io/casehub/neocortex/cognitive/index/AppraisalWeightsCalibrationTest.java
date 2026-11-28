package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

import static io.casehub.neocortex.cognitive.index.PersonalityFacet.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Appraisal weights are dominated by the traits the literature ties to each appraisal; Jungian
 * function terms are a small modifier; every weight is bounded to [0.5, 1.5].
 */
class AppraisalWeightsCalibrationTest {

    private static final List<String> FUNCTIONS = List.of("ni", "ne", "si", "se", "ti", "te", "fi", "fe");
    private static final List<String> APPRAISAL_FACETS = List.of(
            ANXIOUSNESS, EMOTIONAL_LABILITY, DEPRESSIVITY, RISK_TAKING, IMPULSIVITY, CALLOUSNESS,
            SEPARATION_INSECURITY, WITHDRAWAL, RIGID_PERFECTIONISM, IRRESPONSIBILITY, HOSTILITY, SUSPICIOUSNESS);
    private static final DispositionAxes MID = DispositionVocabularyContractTest.NEUTRAL;

    private static List<WeightedTerm> single(String fn) {return List.of(new WeightedTerm(fn, 1.0));}

    private static List<PersonalityFacet> facet(String name, double score) {
        return List.of(new PersonalityFacet(name, score, "t"));
    }

    private static AppraisalWeights derive(List<WeightedTerm> profile, DispositionAxes axes, List<PersonalityFacet> facets) {
        return CognitiveDerivationEngine.deriveAppraisalWeights(profile, axes, facets);
    }

    @Test
    void anxiousSensorIsFrightenedMoreEasilyThanCalmIntuitive() {
        var anxiousSensor = derive(single("se"), MID, facet(ANXIOUSNESS, 0.9));
        var calmIntuitive = derive(single("ni"), MID, facet(ANXIOUSNESS, 0.1));
        // Lower threshold = fear fires sooner.
        assertThat(anxiousSensor.fearOnsetThreshold()).isLessThan(calmIntuitive.fearOnsetThreshold());
    }

    @Test
    void fearThresholdIsDominatedByAnxiousnessNotCognitiveFunction() {
        double functionSpread = spread(FUNCTIONS.stream().map(fn -> derive(single(fn), MID, facet(ANXIOUSNESS, 0.5))).toList(),
                                       AppraisalWeights::fearOnsetThreshold);
        double anxSpread = derive(single("ni"), MID, facet(ANXIOUSNESS, 0.1)).fearOnsetThreshold()
                           - derive(single("ni"), MID, facet(ANXIOUSNESS, 0.9)).fearOnsetThreshold();
        assertThat(functionSpread).isLessThanOrEqualTo(0.1 + 1e-9);
        assertThat(anxSpread).isGreaterThan(3 * functionSpread);
    }

    @Test
    void angerLikeOtherBlameIsDominatedByHostility() {
        double functionSpread = spread(FUNCTIONS.stream().map(fn -> derive(single(fn), MID, facet(HOSTILITY, 0.5))).toList(),
                                       AppraisalWeights::otherStandardsStrictness);
        double hostility = derive(single("fe"), MID, facet(HOSTILITY, 0.9)).otherStandardsStrictness()
                           - derive(single("fe"), MID, facet(HOSTILITY, 0.1)).otherStandardsStrictness();
        assertThat(functionSpread).isLessThanOrEqualTo(0.1 + 1e-9);
        assertThat(hostility).isGreaterThan(0.25);
    }

    @Test
    void eachWeightIsMonotoneInEachOfItsFacets() {
        record M(String facet, ToDoubleFunction<AppraisalWeights> out, int sign) {}
        var rules = List.of(
                new M(ANXIOUSNESS, AppraisalWeights::fearOnsetThreshold, -1),
                new M(EMOTIONAL_LABILITY, AppraisalWeights::fearOnsetThreshold, -1),
                new M(DEPRESSIVITY, AppraisalWeights::fearOnsetThreshold, -1),
                new M(RISK_TAKING, AppraisalWeights::fearOnsetThreshold, +1),
                new M(EMOTIONAL_LABILITY, AppraisalWeights::urgencyWeight, +1),
                new M(IMPULSIVITY, AppraisalWeights::urgencyWeight, +1),
                new M(ANXIOUSNESS, AppraisalWeights::urgencyWeight, +1),
                new M(CALLOUSNESS, AppraisalWeights::relationshipWeight, -1),
                new M(SEPARATION_INSECURITY, AppraisalWeights::relationshipWeight, +1),
                new M(WITHDRAWAL, AppraisalWeights::relationshipWeight, -1),
                new M(RIGID_PERFECTIONISM, AppraisalWeights::selfStandardsStrictness, +1),
                new M(IRRESPONSIBILITY, AppraisalWeights::selfStandardsStrictness, -1),
                new M(HOSTILITY, AppraisalWeights::otherStandardsStrictness, +1),
                new M(RIGID_PERFECTIONISM, AppraisalWeights::otherStandardsStrictness, +1),
                new M(SUSPICIOUSNESS, AppraisalWeights::otherStandardsStrictness, +1));
        for (M m : rules) {
            for (String fn : FUNCTIONS) {
                for (double background : new double[]{0.1, 0.5, 0.9}) {
                    double prev = Double.NaN;
                    for (int i = 0; i <= 10; i++) {
                        var facets = new ArrayList<PersonalityFacet>();
                        for (String f : APPRAISAL_FACETS) {
                            facets.add(new PersonalityFacet(f, f.equals(m.facet()) ? i / 10.0 : background, "t"));
                        }
                        double v = m.out().applyAsDouble(derive(single(fn), MID, facets));
                        if (!Double.isNaN(prev)) {
                            assertThat(m.sign() * (v - prev)).as(m.facet() + " " + fn + " bg=" + background + " step " + i)
                                                            .isGreaterThanOrEqualTo(-1e-12);
                        }
                        prev = v;
                    }
                }
            }
            // strict monotonicity around a neutral background
            double lo = m.out().applyAsDouble(derive(single("ni"), MID, facet(m.facet(), 0.2)));
            double hi = m.out().applyAsDouble(derive(single("ni"), MID, facet(m.facet(), 0.8)));
            assertThat(m.sign() * (hi - lo)).as(m.facet()).isPositive();
        }
    }

    @Test
    void allWeightsBoundedAcrossFunctionProfilesFacetExtremesAndAxes() {
        var axesCorners = List.of(MID,
                new DispositionAxes("collaborative", "strict", "conservative", "directed", "avoiding"),
                new DispositionAxes("independent", "flexible", "bold", "autonomous", "competing"),
                new DispositionAxes("facilitative", "strict", "bold", "directed", "accommodating"));
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        int n = APPRAISAL_FACETS.size();
        for (String fn : FUNCTIONS) {
            for (var axes : axesCorners) {
                for (int mask = 0; mask < (1 << n); mask++) {
                    var facets = new ArrayList<PersonalityFacet>(n);
                    for (int b = 0; b < n; b++) {
                        facets.add(new PersonalityFacet(APPRAISAL_FACETS.get(b), ((mask >> b) & 1) == 1 ? 1.0 : 0.0, "t"));
                    }
                    var w = derive(single(fn), axes, facets);
                    for (double v : new double[]{w.urgencyWeight(), w.relationshipWeight(), w.fearOnsetThreshold(),
                                                 w.selfStandardsStrictness(), w.otherStandardsStrictness()}) {
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                }
            }
        }
        assertThat(min).isGreaterThanOrEqualTo(0.5);
        assertThat(max).isLessThanOrEqualTo(1.5);
    }

    private static double spread(List<AppraisalWeights> ws, ToDoubleFunction<AppraisalWeights> f) {
        double lo = ws.stream().mapToDouble(f).min().orElseThrow();
        double hi = ws.stream().mapToDouble(f).max().orElseThrow();
        return hi - lo;
    }
}
