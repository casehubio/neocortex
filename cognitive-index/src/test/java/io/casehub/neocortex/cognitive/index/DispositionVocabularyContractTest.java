package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.RecurringThoughtConfig;
import io.casehub.neocortex.cognitive.index.DispositionVocabulary.Axis;
import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static io.casehub.neocortex.cognitive.index.DispositionVocabulary.Axis.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every canonical eidos term must change the output of every derivation that reads its axis,
 * unless it is the documented neutral midpoint. The neutral baseline is all midpoints with
 * social orientation unset (social orientation is nominal and has no midpoint).
 */
class DispositionVocabularyContractTest {

    private static final List<PersonalityFacet> NEUTRAL_FACETS =
            List.of(new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.5, "t"));

    static final DispositionAxes NEUTRAL = new DispositionAxes(null, "principled", "measured", "semi-autonomous", "compromising");

    record Pathway(Set<Axis> reads, Function<DispositionAxes, Object> derive) {}

    static Map<String, Pathway> pathways() {
        var p = new LinkedHashMap<String, Pathway>();
        p.put("moodBaseline", new Pathway(EnumSet.of(SOCIAL_ORIENT, RISK_APPETITE, AUTONOMY),
                a -> CognitiveDerivationEngine.deriveMoodBaseline(a, NEUTRAL_FACETS)));
        p.put("curiosity", new Pathway(EnumSet.of(SOCIAL_ORIENT, RULE_FOLLOWING, AUTONOMY),
                a -> CognitiveDerivationEngine.deriveCuriosity(a, List.of(), NEUTRAL_FACETS)));
        p.put("cbrStrategy", new Pathway(EnumSet.of(RULE_FOLLOWING, RISK_APPETITE),
                a -> CognitiveDerivationEngine.deriveCbrStrategy(a, NEUTRAL_FACETS)));
        p.put("socialCognition", new Pathway(EnumSet.of(SOCIAL_ORIENT, CONFLICT_MODE),
                a -> CognitiveDerivationEngine.deriveSocialCognition(a, NEUTRAL_FACETS)));
        p.put("appraisalWeights", new Pathway(EnumSet.of(SOCIAL_ORIENT, RULE_FOLLOWING, RISK_APPETITE),
                a -> CognitiveDerivationEngine.deriveAppraisalWeights(List.of(), a, NEUTRAL_FACETS)));
        p.put("habituation", new Pathway(EnumSet.of(RULE_FOLLOWING, RISK_APPETITE, AUTONOMY),
                a -> CognitiveDerivationEngine.deriveHabituationConfig(a, List.of(), NEUTRAL_FACETS)));
        p.put("regulation", new Pathway(EnumSet.allOf(Axis.class),
                a -> CognitiveDerivationEngine.deriveRegulationDefaults(a, NEUTRAL_FACETS)));
        p.put("coping", new Pathway(EnumSet.of(RULE_FOLLOWING),
                a -> CognitiveDerivationEngine.deriveCopingDefaults(a, NEUTRAL_FACETS)));
        p.put("recurringThought", new Pathway(EnumSet.of(RULE_FOLLOWING),
                a -> CognitiveDerivationEngine.deriveRecurringThoughtConfig(NEUTRAL_FACETS, a)));
        p.put("searchBudget", new Pathway(EnumSet.of(RULE_FOLLOWING),
                a -> CognitiveDerivationEngine.deriveSearchBudgetDefaults(NEUTRAL_FACETS, a, 0.5)));
        p.put("resourcePool", new Pathway(EnumSet.of(RULE_FOLLOWING),
                a -> CognitiveDerivationEngine.derivePoolConfig(NEUTRAL_FACETS, a)));
        return p;
    }

    @Test
    void everyNonMidpointCanonicalTermChangesEveryPathwayThatReadsItsAxis() {
        var failures = new ArrayList<String>();
        for (var e : pathways().entrySet()) {
            Object neutral = e.getValue().derive().apply(NEUTRAL);
            for (Axis axis : e.getValue().reads()) {
                for (String term : DispositionVocabulary.canonicalTerms(axis)) {
                    if (DispositionVocabulary.midpoint(axis).map(term::equals).orElse(false)) {continue;}
                    Object out = e.getValue().derive().apply(axis.with(NEUTRAL, term));
                    if (neutral.equals(out)) {failures.add(e.getKey() + " ignores " + axis.field() + "=" + term);}
                }
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    void midpointProfileYieldsDocumentedDefaults() {
        assertThat(CognitiveDerivationEngine.deriveMoodBaseline(NEUTRAL, NEUTRAL_FACETS)).isEqualTo(new MoodBaseline(0, 0, 0));
        assertThat(CognitiveDerivationEngine.deriveCbrStrategy(NEUTRAL, NEUTRAL_FACETS)).isEqualTo(CbrStrategyDefaults.defaults());
        assertThat(CognitiveDerivationEngine.deriveSocialCognition(NEUTRAL, NEUTRAL_FACETS)).isEqualTo(SocialCognitionDefaults.defaults());
        assertThat(CognitiveDerivationEngine.deriveHabituationConfig(NEUTRAL, List.of(), NEUTRAL_FACETS)).isEqualTo(HabituationConfig.defaults());
        assertThat(CognitiveDerivationEngine.deriveAppraisalWeights(List.of(), NEUTRAL, NEUTRAL_FACETS)).isEqualTo(AppraisalWeights.NEUTRAL);
        assertThat(CognitiveDerivationEngine.deriveRegulationDefaults(NEUTRAL, NEUTRAL_FACETS)).isEqualTo(new RegulationDefaults(0.5, 0.5, 0.3, 0.5));
        assertThat(CognitiveDerivationEngine.deriveCopingDefaults(NEUTRAL, NEUTRAL_FACETS))
                .isEqualTo(new CopingDefaults(0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5));
        assertThat(CognitiveDerivationEngine.deriveRecurringThoughtConfig(NEUTRAL_FACETS, NEUTRAL)).isEqualTo(RecurringThoughtConfig.defaults());
        assertThat(CognitiveDerivationEngine.deriveCuriosity(NEUTRAL, List.of(), NEUTRAL_FACETS).categoryWeights())
                .containsEntry("STRUCTURAL", 1.0).containsEntry("QUALITY", 1.0).containsEntry("CENTRALITY", 1.0);
    }
}
