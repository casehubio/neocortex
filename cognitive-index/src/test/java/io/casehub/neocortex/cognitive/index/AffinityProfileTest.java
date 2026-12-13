package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AffinityProfileTest {

    @Test
    void seededAffinityValidatesStrengthBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new SeededAffinity("domain", null, 1.5, null));
        assertThrows(IllegalArgumentException.class,
                () -> new SeededAffinity("domain", null, -0.1, null));
    }

    @Test
    void seededAffinityRequiresDomain() {
        assertThrows(NullPointerException.class,
                () -> new SeededAffinity(null, null, 0.5, null));
    }

    @Test
    void seededAffinityAcceptsValidValues() {
        var affinity = new SeededAffinity("mastery-and-competence",
                "intellectual-competence", 0.8, null);
        assertEquals("mastery-and-competence", affinity.domain());
        assertEquals("intellectual-competence", affinity.subdomain());
        assertEquals(0.8, affinity.strength());
        assertNull(affinity.content());
    }

    @Test
    void affinityProfileDefensiveCopiesSeeded() {
        var list = new ArrayList<SeededAffinity>();
        list.add(new SeededAffinity("test", null, 0.5, null));
        var profile = new AffinityProfile(list, null);
        assertEquals(1, profile.seeded().size());
        list.clear();
        assertEquals(1, profile.seeded().size());
    }

    @Test
    void affinityProfileEmptyConstant() {
        assertEquals(0, AffinityProfile.EMPTY.seeded().size());
        assertNull(AffinityProfile.EMPTY.rewardProfile());
    }

    @Test
    void rewardProfileUsesEnums() {
        var rp = new RewardProfile(FeedbackSpeed.FAST,
                NoveltyDemand.HIGH, MasterySatisfaction.HIGH);
        assertEquals(FeedbackSpeed.FAST, rp.feedbackSpeed());
    }

    @Test
    void behavioralDefaultsCarriesAffinityProfile() {
        var affinity = new AffinityProfile(
                List.of(new SeededAffinity("test", null, 0.5, null)),
                null);
        var bd = new BehavioralDefaults(null, null, null, null, null, affinity, null);
        assertEquals(affinity, bd.affinityProfile());
    }

    @Test
    void behavioralDefaultsMergePreservesExplicitAffinity() {
        var explicit = new BehavioralDefaults(null, null, null, null, null,
                new AffinityProfile(List.of(
                        new SeededAffinity("art", null, 0.9, null)), null), null);
        var derived = new BehavioralDefaults(null, null, null, null, null,
                new AffinityProfile(List.of(
                        new SeededAffinity("science", null, 0.5, null)), null), null);
        var merged = explicit.mergeWith(derived);
        assertEquals("art", merged.affinityProfile().seeded().get(0).domain());
    }

    @Test
    void behavioralDefaultsEmptyHasNullAffinity() {
        assertNull(BehavioralDefaults.empty().affinityProfile());
    }

    @Test
    void cognitiveDefaultsLeafAccessor() {
        var affinity = new AffinityProfile(
                List.of(new SeededAffinity("test", null, 0.5, null)), null);
        var defaults = CognitiveDefaults.empty("agent1")
                .withBehavioralDefaults(new BehavioralDefaults(
                        null, null, null, null, null, affinity, null));
        assertEquals(affinity, defaults.affinityProfile());
    }

    @Test
    void cognitiveDefaultsLeafAccessorNullSafe() {
        var defaults = CognitiveDefaults.empty("agent1");
        assertNull(defaults.affinityProfile());
    }
}
