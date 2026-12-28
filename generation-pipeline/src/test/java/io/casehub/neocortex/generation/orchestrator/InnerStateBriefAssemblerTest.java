package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.Passage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InnerStateBriefAssemblerTest {

    private static final String INVENTORY = """
            {
              "subject": "charles-darwin",
              "entities": [
                {"id": "charles-darwin", "name": "Charles Darwin", "type": "PERSON",
                 "aliases": ["Darwin", "CD"], "relationships": []},
                {"id": "robert-fitzroy", "name": "Robert FitzRoy", "type": "PERSON",
                 "aliases": ["FitzRoy"], "relationships": []}
              ]
            }""";

    private static final String CONDENSED_EVENTS = """
            event:ev-beagle-departure | 1831 | Beagle departs Plymouth
              participants: charles-darwin (participant), robert-fitzroy (participant)
              psych: felt:excitement, anxiety, determination
            event:ev-origin-publication | 1859 | Origin of Species published
              participants: charles-darwin (participant)
              psych: felt:vindication, fear, relief""";

    @Test
    void assemblesGoalBriefWithMotivatingEvents() {
        var skeleton = new InnerStateSkeleton("earn-father-approval", "goal",
                "Earn father's approval", "charles-darwin", "life", null,
                List.of("ev-beagle-departure", "ev-origin-publication"));

        ContentBrief brief = InnerStateBriefAssembler.assemble(
                skeleton, CONDENSED_EVENTS, INVENTORY, List.of());

        assertEquals("goal", brief.contentType());
        assertTrue(brief.userPrompt().contains("earn-father-approval"));
        assertTrue(brief.userPrompt().contains("Earn father's approval"));
        assertTrue(brief.userPrompt().contains("Beagle departs Plymouth"));
        assertTrue(brief.userPrompt().contains("Origin of Species published"));
    }

    @Test
    void holderContextResolvedFromInventory() {
        var skeleton = new InnerStateSkeleton("slavery-belief", "belief",
                "Slavery is a moral abomination", "charles-darwin", "life", null, List.of());

        ContentBrief brief = InnerStateBriefAssembler.assemble(
                skeleton, "", INVENTORY, List.of());

        assertTrue(brief.userPrompt().contains("Charles Darwin"));
        assertTrue(brief.userPrompt().contains("charles-darwin"));
    }

    @Test
    void includesRelevantPassages() {
        var skeleton = new InnerStateSkeleton("slavery-belief", "belief",
                "Slavery is abomination", "charles-darwin", "life", null, List.of());
        var relevant = new Passage("Darwin was horrified by the treatment of enslaved people");
        var irrelevant = new Passage("The geology of South America was diverse");

        ContentBrief brief = InnerStateBriefAssembler.assemble(
                skeleton, "", INVENTORY, List.of(relevant, irrelevant));

        assertTrue(brief.userPrompt().contains("Darwin was horrified"));
        assertFalse(brief.userPrompt().contains("geology of South America"));
    }
}
