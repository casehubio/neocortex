package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.casehub.neocortex.cognitive.index.PersonalityFacet.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reactivity: how strongly an appraised event becomes felt emotion, per valence. Derived with the other
 * appraisal weights, in the same form (1 + Σ coefficient × (facet − 0.5)) and clamp [0.5, 1.5].
 */
class ReactivityDerivationTest {

    private static final DispositionAxes MID = DispositionVocabularyContractTest.NEUTRAL;

    private static AppraisalWeights derive(List<PersonalityFacet> facets) {
        return CognitiveDerivationEngine.deriveAppraisalWeights(List.of(), MID, facets);
    }

    private static List<PersonalityFacet> f(String name, double score) {
        return List.of(new PersonalityFacet(name, score, "t"));
    }

    @Test
    void aNeutralProfileHasGainExactlyOne() {
        var neutral = derive(List.of());
        assertThat(neutral.negativeReactivity()).isEqualTo(1.0);
        assertThat(neutral.positiveReactivity()).isEqualTo(1.0);
        var allMid = derive(List.of(new PersonalityFacet(ANXIOUSNESS, 0.5, "t"), new PersonalityFacet(EMOTIONAL_LABILITY, 0.5, "t"),
                                    new PersonalityFacet(HOSTILITY, 0.5, "t"), new PersonalityFacet(DEPRESSIVITY, 0.5, "t"),
                                    new PersonalityFacet(ANHEDONIA, 0.5, "t"), new PersonalityFacet(WITHDRAWAL, 0.5, "t")));
        assertThat(allMid.negativeReactivity()).isEqualTo(1.0);
        assertThat(allMid.positiveReactivity()).isEqualTo(1.0);
        assertThat(AppraisalWeights.NEUTRAL.negativeReactivity()).isEqualTo(1.0);
        assertThat(AppraisalWeights.NEUTRAL.positiveReactivity()).isEqualTo(1.0);
    }

    @Test
    void negativeReactivityRisesMonotonicallyWithNegativeAffectivityFacets() {
        for (var facet : List.of(ANXIOUSNESS, EMOTIONAL_LABILITY, HOSTILITY, DEPRESSIVITY)) {
            double prev = 0.0;
            for (double s = 0.0; s <= 1.0001; s += 0.1) {
                double g = derive(f(facet, s)).negativeReactivity();
                assertThat(g).as(facet + " at " + s).isGreaterThan(prev);
                prev = g;
            }
            assertThat(derive(f(facet, 0.9)).positiveReactivity()).as("negative-affectivity facets leave positive reactivity").isEqualTo(1.0);
        }
    }

    @Test
    void positiveReactivityFallsMonotonicallyWithDetachmentFacets() {
        for (var facet : List.of(ANHEDONIA, WITHDRAWAL)) {
            double prev = Double.MAX_VALUE;
            for (double s = 0.0; s <= 1.0001; s += 0.1) {
                double g = derive(f(facet, s)).positiveReactivity();
                assertThat(g).as(facet + " at " + s).isLessThan(prev);
                prev = g;
            }
            assertThat(derive(f(facet, 0.9)).negativeReactivity()).isEqualTo(1.0);
        }
    }

    @Test
    void reactivityIsBoundedByTheAppraisalClamp() {
        var extreme = derive(List.of(new PersonalityFacet(ANXIOUSNESS, 1.0, "t"), new PersonalityFacet(EMOTIONAL_LABILITY, 1.0, "t"),
                                     new PersonalityFacet(HOSTILITY, 1.0, "t"), new PersonalityFacet(DEPRESSIVITY, 1.0, "t"),
                                     new PersonalityFacet(ANHEDONIA, 0.0, "t"), new PersonalityFacet(WITHDRAWAL, 0.0, "t")));
        var calm = derive(List.of(new PersonalityFacet(ANXIOUSNESS, 0.0, "t"), new PersonalityFacet(EMOTIONAL_LABILITY, 0.0, "t"),
                                  new PersonalityFacet(HOSTILITY, 0.0, "t"), new PersonalityFacet(DEPRESSIVITY, 0.0, "t"),
                                  new PersonalityFacet(ANHEDONIA, 1.0, "t"), new PersonalityFacet(WITHDRAWAL, 1.0, "t")));
        assertThat(extreme.negativeReactivity()).isLessThanOrEqualTo(1.5);
        assertThat(extreme.positiveReactivity()).isLessThanOrEqualTo(1.5);
        assertThat(calm.negativeReactivity()).isGreaterThanOrEqualTo(0.5);
        assertThat(calm.positiveReactivity()).isGreaterThanOrEqualTo(0.5);
    }

    @Test
    void theFiveArgumentConstructorMeansNoReactivityDifference() {
        var w = new AppraisalWeights(1.2, 1.0, 0.8, 1.0, 1.0);
        assertThat(w.negativeReactivity()).isEqualTo(1.0);
        assertThat(w.positiveReactivity()).isEqualTo(1.0);
    }
}
