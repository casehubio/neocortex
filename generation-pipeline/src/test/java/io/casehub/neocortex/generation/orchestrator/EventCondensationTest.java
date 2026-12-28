package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventCondensationTest {

    @Test
    void condensesEventToExpectedFormat() {
        var skeleton = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash over slavery",
                "1833", "HMS Beagle",
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        String prose = """
                @event slavery-argument
                  when: 1833
                  where: HMS Beagle
                  description: Darwin and FitzRoy clash over slavery
                  @participant charles-darwin
                    role: naturalist
                    psych
                      felt: moral outrage, disgust, determination
                      pattern: values-driven confrontation
                      mechanism: moral-conviction → direct-challenge
                  @participant robert-fitzroy
                    role: captain
                    psych
                      felt: anger, indignation, authority-threatened
                """;

        String condensed = EventCondenser.condense(skeleton, prose);
        assertTrue(condensed.contains("event:slavery-argument"));
        assertTrue(condensed.contains("1833"));
        assertTrue(condensed.contains("Darwin and FitzRoy clash"));
        assertTrue(condensed.contains("charles-darwin"));
        assertTrue(condensed.contains("robert-fitzroy"));
        assertTrue(condensed.contains("felt:"));
    }

    @Test
    void selectsTopFeltByDocumentOrder() {
        var skeleton = new EventSkeleton("ev-1", "An event", "1833", null,
                List.of("darwin"), "stated");

        String prose = """
                @event ev-1
                  when: 1833
                  description: An event
                  @participant darwin
                    role: observer
                    psych
                      felt: curiosity, excitement, unease, wonder, isolation
                      pattern: exploratory-drive
                """;

        String condensed = EventCondenser.condense(skeleton, prose);
        assertTrue(condensed.contains("curiosity"));
        assertTrue(condensed.contains("excitement"));
        assertTrue(condensed.contains("unease"));
        assertFalse(condensed.contains("wonder"));
        assertFalse(condensed.contains("isolation"));
    }

    @Test
    void handlesProseWithNoPsych() {
        var skeleton = new EventSkeleton("ev-1", "An event", "1833", null,
                List.of("darwin"), "stated");

        String prose = """
                @event ev-1
                  when: 1833
                  description: An event
                """;

        String condensed = EventCondenser.condense(skeleton, prose);
        assertTrue(condensed.contains("event:ev-1"));
        assertFalse(condensed.contains("felt:"));
    }
}
