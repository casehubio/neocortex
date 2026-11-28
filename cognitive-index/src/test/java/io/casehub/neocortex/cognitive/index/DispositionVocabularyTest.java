package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.index.DispositionVocabulary.Axis;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DispositionVocabularyTest {

    @Test
    void everyCanonicalTermCanonicalisesToItself() {
        for (Axis axis : Axis.values()) {
            for (String term : DispositionVocabulary.canonicalTerms(axis)) {
                assertThat(DispositionVocabulary.canonical(axis, term)).as(axis + "=" + term).contains(term);
                assertThat(DispositionVocabulary.canonical(axis, term.toUpperCase())).contains(term);
            }
        }
    }

    @Test
    void canonicalVocabularyMatchesEidos() {
        assertThat(DispositionVocabulary.canonicalTerms(Axis.SOCIAL_ORIENT))
                .containsExactlyInAnyOrder("collaborative", "independent", "facilitative");
        assertThat(DispositionVocabulary.canonicalTerms(Axis.CONFLICT_MODE))
                .containsExactlyInAnyOrder("competing", "collaborating", "compromising", "avoiding", "accommodating");
    }

    @Test
    void eidosAliasesAndLegacyTermsCanonicalise() {
        assertThat(DispositionVocabulary.canonical(Axis.SOCIAL_ORIENT, "supportive")).contains("facilitative");
        assertThat(DispositionVocabulary.canonical(Axis.SOCIAL_ORIENT, "cooperative")).contains("collaborative");
        assertThat(DispositionVocabulary.canonical(Axis.CONFLICT_MODE, "cooperative")).contains("collaborating");
        assertThat(DispositionVocabulary.canonical(Axis.CONFLICT_MODE, "deferring")).contains("accommodating");
        assertThat(DispositionVocabulary.canonical(Axis.CONFLICT_MODE, "competitive")).contains("competing");
        assertThat(DispositionVocabulary.canonical(Axis.RISK_APPETITE, "calculated")).contains("measured");
        assertThat(DispositionVocabulary.canonical(Axis.RISK_APPETITE, "cautious")).contains("conservative");
        assertThat(DispositionVocabulary.canonical(Axis.AUTONOMY, "low")).contains("directed");
        assertThat(DispositionVocabulary.canonical(Axis.AUTONOMY, "high")).contains("autonomous");
        assertThat(DispositionVocabulary.canonical(Axis.RULE_FOLLOWING, "moderate")).contains("principled");
    }

    @Test
    void synonymsAreAxisScoped() {
        // "independent" is a social orientation, not an autonomy level.
        assertThat(DispositionVocabulary.canonical(Axis.AUTONOMY, "independent")).isEmpty();
        assertThat(DispositionVocabulary.canonical(Axis.SOCIAL_ORIENT, "independent")).contains("independent");
    }

    @Test
    void unknownTermIsReportedNotSilentlyNeutral() {
        var axes     = new DispositionAxes("collaborative", "strict", "reckless", "semi-autonomous", "avoiding");
        var reported = new ArrayList<String>();
        var result   = DispositionVocabulary.canonicalise(axes, (axis, term) -> reported.add(axis.field() + "=" + term));
        assertThat(reported).containsExactly("riskAppetite=reckless");
        assertThat(result.riskAppetite()).isNull();
        assertThat(result.ruleFollowing()).isEqualTo("strict");
        assertThat(DispositionVocabulary.unknownTerms(axes)).containsExactly("riskAppetite=reckless");
    }

    @Test
    void legacyDescriptorDerivesSameAsCanonical() {
        var legacy    = new DispositionAxes("cooperative", "rule-bound", "cautious", "low", "deferring");
        var canonical = new DispositionAxes("collaborative", "strict", "conservative", "directed", "accommodating");
        var facets    = List.of(new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.5, "t"));
        assertThat(CognitiveDerivationEngine.deriveMoodBaseline(legacy, facets))
                .isEqualTo(CognitiveDerivationEngine.deriveMoodBaseline(canonical, facets));
        assertThat(CognitiveDerivationEngine.deriveRegulationDefaults(legacy, facets))
                .isEqualTo(CognitiveDerivationEngine.deriveRegulationDefaults(canonical, facets));
        assertThat(CognitiveDerivationEngine.deriveSocialCognition(legacy, facets))
                .isEqualTo(CognitiveDerivationEngine.deriveSocialCognition(canonical, facets));
    }
}
