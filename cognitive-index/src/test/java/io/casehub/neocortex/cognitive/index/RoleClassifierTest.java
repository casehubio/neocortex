package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RoleClassifierTest {

    private static RoleClassifier classifier;

    @BeforeAll
    static void setup() {
        classifier = new RoleClassifier(RoleHierarchy.instance());
    }

    @Test
    void stickiness_currentRoleHeldAgainstLateralMove() {
        String result = classifier.classify("ally", 0.6, 0.0, 0.5, 0.0);
        assertThat(result).isEqualTo("ally");
    }

    @Test
    void upgrade_allyToBelovedWhenIntimacyRises() {
        String result = classifier.classify("ally", 0.6, 0.8, 0.0, 0.0);
        assertThat(result).isEqualTo("beloved");
    }

    @Test
    void strangerToAllyAtHighTrust() {
        String result = classifier.classify("stranger", 0.6, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("ally");
    }

    @Test
    void strangerToThreatAtLowTrust() {
        String result = classifier.classify("stranger", -0.5, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("threat");
    }

    @Test
    void hysteresis_marginalChangeDoesNotSwitch() {
        String result = classifier.classify("stranger", 0.49, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("stranger");
    }

    @Test
    void multiSignal_highTrustHighIntimacy_beloved() {
        String result = classifier.classify("stranger", 0.7, 0.8, 0.0, 0.0);
        assertThat(result).isEqualTo("beloved");
    }

    @Test
    void classificationFallback_authoritySignalsNoLeafMatch() {
        String result = classifier.classify("stranger", 0.3, 0.0, 0.0, 0.4);
        assertThat(result).isEqualTo("authority-figure");
    }

    @Test
    void tagProximity_belovedLosingIntimacy_toAllyNotStranger() {
        String result = classifier.classify("beloved", 0.6, 0.3, 0.0, 0.0);
        assertThat(result).isEqualTo("ally");
    }

    @Test
    void recoveryConstraint_adversarialToStrangerFirst() {
        String result = classifier.classify("obstacle", 0.6, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("stranger");
    }

    @Test
    void recoveryConstraint_threatToStrangerFirst() {
        String result = classifier.classify("threat", 0.6, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("stranger");
    }

    @Test
    void strangerToRivalAtLowTrustHighUtility() {
        String result = classifier.classify("stranger", -0.1, 0.0, 0.5, 0.0);
        assertThat(result).isEqualTo("rival");
    }

    @Test
    void strangerToMentorWithTrustUtilityPower() {
        String result = classifier.classify("stranger", 0.5, 0.0, 0.5, 0.5);
        assertThat(result).isEqualTo("mentor");
    }

    @Test
    void personalityModifier_highManipulativeness_toolOverAlly() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.MANIPULATIVENESS, 0.8, "test"));
        var overrides = PersonalityRoleModifier.adjust(RoleHierarchy.instance(), facets);
        String result = classifier.classify("stranger", 0.4, 0.0, 0.5, 0.0, overrides);
        assertThat(result).isEqualTo("tool");
    }

    @Test
    void personalityModifier_highCallousness_resistsBeloved() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.CALLOUSNESS, 0.8, "test"));
        var overrides = PersonalityRoleModifier.adjust(RoleHierarchy.instance(), facets);
        String result = classifier.classify("stranger", 0.6, 0.8, 0.0, 0.0, overrides);
        assertThat(result).isNotEqualTo("beloved");
    }

    @Test
    void noPersonalityModifier_noOverrides() {
        var overrides = PersonalityRoleModifier.adjust(RoleHierarchy.instance(), List.of());
        assertThat(overrides).isEmpty();
    }

    @Test
    void strangerToWardWithLowPowerAsymmetry() {
        String result = classifier.classify("stranger", 0.5, 0.0, 0.0, -0.5);
        assertThat(result).isEqualTo("ward");
    }

    @Test
    void strangerToFamilyWithTrustAndIntimacy() {
        String result = classifier.classify("stranger", 0.5, 0.6, 0.0, 0.0);
        assertThat(result).isEqualTo("family");
    }

    @Test
    void currentRoleUnchangedWhenNoConditionsMatch() {
        String result = classifier.classify("ally", 0.6, 0.0, 0.0, 0.0);
        assertThat(result).isEqualTo("ally");
    }
}
