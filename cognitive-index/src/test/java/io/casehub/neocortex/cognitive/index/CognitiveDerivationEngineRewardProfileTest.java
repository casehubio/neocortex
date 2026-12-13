package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CognitiveDerivationEngineRewardProfileTest {

    @Test
    void boldFlexible_fastFeedback_highNovelty_moderateMastery() {
        var axes = new DispositionAxes("collaborative", "flexible",
                "bold", "autonomous", "competing");
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, List.of());
        assertEquals(FeedbackSpeed.FAST, rp.feedbackSpeed());
        assertEquals(NoveltyDemand.HIGH, rp.noveltyDemand());
        assertEquals(MasterySatisfaction.MODERATE, rp.masterySatisfaction());
    }

    @Test
    void conservativeStrict_slowFeedback_lowNovelty_highMastery() {
        var axes = new DispositionAxes("facilitative", "strict",
                "conservative", "autonomous", "collaborating");
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, List.of());
        assertEquals(FeedbackSpeed.SLOW, rp.feedbackSpeed());
        assertEquals(NoveltyDemand.LOW, rp.noveltyDemand());
        assertEquals(MasterySatisfaction.HIGH, rp.masterySatisfaction());
    }

    @Test
    void measuredPrincipled_allModerate() {
        var axes = new DispositionAxes("collaborative", "principled",
                "measured", "semi-autonomous", "accommodating");
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, List.of());
        assertEquals(FeedbackSpeed.MODERATE, rp.feedbackSpeed());
        assertEquals(NoveltyDemand.MODERATE, rp.noveltyDemand());
        assertEquals(MasterySatisfaction.MODERATE, rp.masterySatisfaction());
    }

    @Test
    void nullAxes_returnsNull() {
        assertNull(CognitiveDerivationEngine.deriveRewardProfile(null, List.of()));
    }

    @Test
    void impulsivityShiftsFeedbackSpeedUp() {
        var axes = new DispositionAxes("collaborative", "principled",
                                       "measured", "semi-autonomous", "accommodating");
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.9, null),
                new PersonalityFacet(PersonalityFacet.RISK_TAKING, 0.9, null));
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, facets);
        assertEquals(FeedbackSpeed.FAST, rp.feedbackSpeed());
    }

    @Test
    void rigidPerfectionismShiftsMasterySatisfactionUp() {
        var axes = new DispositionAxes("collaborative", "principled",
                                       "measured", "semi-autonomous", "accommodating");
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.RIGID_PERFECTIONISM, 0.9, null));
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, facets);
        assertEquals(MasterySatisfaction.HIGH, rp.masterySatisfaction());
    }

    @Test
    void withdrawalShiftsNoveltyDemandDown() {
        var axes = new DispositionAxes("collaborative", "principled",
                                       "measured", "semi-autonomous", "accommodating");
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.WITHDRAWAL, 0.9, null),
                new PersonalityFacet(PersonalityFacet.ANXIOUSNESS, 0.9, null));
        var rp = CognitiveDerivationEngine.deriveRewardProfile(axes, facets);
        assertEquals(NoveltyDemand.LOW, rp.noveltyDemand());
    }
}
