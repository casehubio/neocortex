package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AffinityProfileYamlTest {

    @Test
    void parsesAffinityProfileFromYaml() throws Exception {
        var registry = CognitiveDefaultsRegistry.loadFromClasspath(
                "cognitive-profiles/", getClass().getClassLoader());
        var defaults = registry.forAgent("affinity-test").orElseThrow();
        var ap = defaults.affinityProfile();
        assertNotNull(ap);
        assertEquals(2, ap.seeded().size());
        assertEquals("mastery-and-competence", ap.seeded().get(0).domain());
        assertEquals("intellectual-competence", ap.seeded().get(0).subdomain());
        assertEquals(0.8, ap.seeded().get(0).strength());
        assertEquals("creative-expression", ap.seeded().get(1).domain());
        assertEquals(0.6, ap.seeded().get(1).strength());
        assertEquals("Express ideas through unconventional formats",
                ap.seeded().get(1).content());
        assertNotNull(ap.rewardProfile());
        assertEquals(FeedbackSpeed.FAST, ap.rewardProfile().feedbackSpeed());
        assertEquals(NoveltyDemand.HIGH, ap.rewardProfile().noveltyDemand());
        assertEquals(MasterySatisfaction.HIGH,
                ap.rewardProfile().masterySatisfaction());
    }

    @Test
    void existingProfilesWithoutAffinitiesParseWithNull() throws Exception {
        var registry = CognitiveDefaultsRegistry.loadFromClasspath(
                "cognitive-profiles/", getClass().getClassLoader());
        var defaults = registry.forAgent("alice").orElseThrow();
        assertNull(defaults.affinityProfile());
    }
}
