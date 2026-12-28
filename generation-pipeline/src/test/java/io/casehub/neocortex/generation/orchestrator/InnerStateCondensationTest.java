package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InnerStateCondensationTest {

    @Test
    void condensesL1ItemToExpectedFormat() {
        var skeleton = new InnerStateSkeleton("earn-father-approval", "goal",
                "Earn father's approval and respect", "charles-darwin",
                "life", null, List.of("ev-beagle-departure", "ev-origin-publication"));

        String condensed = InnerStateCondenser.condense(skeleton);
        assertTrue(condensed.contains("goal:earn-father-approval"));
        assertTrue(condensed.contains("Earn father's approval"));
        assertTrue(condensed.contains("holder:charles-darwin"));
        assertTrue(condensed.contains("scope:life"));
        assertTrue(condensed.contains("ev-beagle-departure"));
        assertTrue(condensed.contains("ev-origin-publication"));
    }

    @Test
    void emptyRelatedEventsOmitsLine() {
        var skeleton = new InnerStateSkeleton("some-fear", "fear",
                "Fear of failure", "darwin", "life", null, List.of());

        String condensed = InnerStateCondenser.condense(skeleton);
        assertFalse(condensed.contains("related-events"));
    }

    @Test
    void periodBoundShowsScope() {
        var skeleton = new InnerStateSkeleton("collect", "goal",
                "Collect comprehensively", "darwin", "period", "beagle",
                List.of("ev-specimen-collection"));

        String condensed = InnerStateCondenser.condense(skeleton);
        assertTrue(condensed.contains("scope:period"));
    }
}
