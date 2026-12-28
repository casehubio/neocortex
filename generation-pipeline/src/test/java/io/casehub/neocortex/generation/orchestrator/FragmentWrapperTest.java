package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.bioml.BiomlParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FragmentWrapperTest {

    private static final String EVENT_FRAGMENT = """
            @event slavery-argument
              when: 1833
              where: HMS Beagle
              description: Darwin and FitzRoy clash over slavery
              @participant charles-darwin
                role: naturalist
                psych
                  felt: moral outrage, disgust
              @participant robert-fitzroy
                role: captain
                psych
                  felt: indignation, authority""";

    @Test
    void wrapAndUnwrapRoundTrips() {
        String wrapped = FragmentWrapper.wrap(EVENT_FRAGMENT, "charles-darwin");
        String unwrapped = FragmentWrapper.unwrap(wrapped);
        assertEquals(EVENT_FRAGMENT, unwrapped);
    }

    @Test
    void wrappedEventFragmentParsesWithBiomlParser() {
        String wrapped = FragmentWrapper.wrap(EVENT_FRAGMENT, "charles-darwin");
        var doc = BiomlParser.parse(wrapped);
        assertNotNull(doc);
        assertEquals(1, doc.periods().size());
        assertEquals(1, doc.periods().get(0).events().size());
        assertEquals("slavery-argument", doc.periods().get(0).events().get(0).id());
    }

    @Test
    void wrappedFragmentPassesValidation() {
        String wrapped = FragmentWrapper.wrap(EVENT_FRAGMENT, "charles-darwin");
        var result = BiomlParser.validate(wrapped);
        assertTrue(result.valid());
    }

    @Test
    void unwrapNonWrappedReturnsAsIs() {
        String plain = "@event test\n  when: 1833";
        assertEquals(plain, FragmentWrapper.unwrap(plain));
    }

    @Test
    void wrapRejectsBlankFragment() {
        assertThrows(IllegalArgumentException.class,
                () -> FragmentWrapper.wrap("  ", "subject"));
    }

    @Test
    void wrapRejectsBlankSubject() {
        assertThrows(IllegalArgumentException.class,
                () -> FragmentWrapper.wrap("@event x", "  "));
    }

    @Test
    void wrappedGoalFragmentParsesWithBiomlParser() {
        String goalFragment = """
                @goal earn-approval
                  content: Earn father's approval through scientific achievement
                  holder: charles-darwin
                  confidence: inferred""";
        String wrapped = FragmentWrapper.wrap(goalFragment, "charles-darwin");
        var doc = BiomlParser.parse(wrapped);
        assertNotNull(doc);
        assertEquals(1, doc.cognitiveEntries().size());
        assertEquals("goal", doc.cognitiveEntries().get(0).kind());
        assertEquals("earn-approval", doc.cognitiveEntries().get(0).id());
    }
}
