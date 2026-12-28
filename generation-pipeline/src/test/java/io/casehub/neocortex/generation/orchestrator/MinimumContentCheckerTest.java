package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinimumContentCheckerTest {

    @Test
    void eventWithoutParticipantFails() {
        String fragment = """
                @event darwin-read-malthus
                  when: 1838
                  description: Darwin reads Malthus""";
        var result = MinimumContentChecker.check(fragment, "event");
        assertFalse(result.passed());
        assertTrue(result.reason().contains("no participants"));
    }

    @Test
    void eventParticipantWithoutFeltFails() {
        String fragment = """
                @event darwin-read-malthus
                  when: 1838
                  description: Darwin reads Malthus
                  @participant charles-darwin
                    role: naturalist""";
        var result = MinimumContentChecker.check(fragment, "event");
        assertFalse(result.passed());
        assertTrue(result.reason().contains("felt"));
    }

    @Test
    void validEventPasses() {
        String fragment = """
                @event slavery-argument
                  when: 1833
                  description: Darwin and FitzRoy clash
                  @participant charles-darwin
                    role: naturalist
                    psych
                      felt: moral outrage, disgust""";
        var result = MinimumContentChecker.check(fragment, "event");
        assertTrue(result.passed());
    }

    @Test
    void goalWithoutContentFails() {
        String fragment = """
                @goal earn-approval
                  holder: charles-darwin""";
        var result = MinimumContentChecker.check(fragment, "goal");
        assertFalse(result.passed());
        assertTrue(result.reason().contains("content"));
    }

    @Test
    void validGoalPasses() {
        String fragment = """
                @goal earn-approval
                  content: Earn father's approval through scientific achievement
                  holder: charles-darwin""";
        var result = MinimumContentChecker.check(fragment, "goal");
        assertTrue(result.passed());
    }

    @Test
    void beliefWithoutConfidenceFails() {
        String fragment = """
                @belief lyellian-gradualism
                  content: Geological change is gradual
                  holder: charles-darwin""";
        var result = MinimumContentChecker.check(fragment, "belief");
        assertFalse(result.passed());
        assertTrue(result.reason().contains("confidence"));
    }

    @Test
    void validBeliefPasses() {
        String fragment = """
                @belief lyellian-gradualism
                  content: Geological change is gradual
                  holder: charles-darwin
                  confidence: stated""";
        var result = MinimumContentChecker.check(fragment, "belief");
        assertTrue(result.passed());
    }

    @Test
    void relationshipWithoutFeltFails() {
        String fragment = """
                @relationship charles-darwin
                  target: robert-fitzroy
                  type: captain-companion
                  psych
                    pattern: collaboration to conflict""";
        var result = MinimumContentChecker.check(fragment, "relationship");
        assertFalse(result.passed());
        assertTrue(result.reason().contains("felt"));
    }

    @Test
    void validRelationshipPasses() {
        String fragment = """
                @relationship charles-darwin
                  target: robert-fitzroy
                  type: captain-companion
                  psych
                    felt: gratitude, anxiety about moods
                    pattern: collaboration to conflict""";
        var result = MinimumContentChecker.check(fragment, "relationship");
        assertTrue(result.passed());
    }

    @Test
    void emptyFragmentFails() {
        var result = MinimumContentChecker.check("   ", "event");
        assertFalse(result.passed());
    }
}
