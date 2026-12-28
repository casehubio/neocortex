package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.Passage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RelationshipBriefAssemblerTest {

    private static final String INVENTORY = """
            {
              "subject": "charles-darwin",
              "entities": [
                {"id": "charles-darwin", "name": "Charles Darwin", "type": "PERSON",
                 "aliases": ["Darwin"], "relationships": [
                    {"target": "robert-fitzroy", "type": "captain-of"}
                 ]},
                {"id": "robert-fitzroy", "name": "Robert FitzRoy", "type": "PERSON",
                 "aliases": ["FitzRoy", "Captain FitzRoy"], "relationships": [
                    {"target": "charles-darwin", "type": "captain-of"}
                 ]},
                {"id": "susannah-darwin", "name": "Susannah Darwin", "type": "PERSON",
                 "aliases": [], "relationships": [
                    {"target": "charles-darwin", "type": "mother-of"}
                 ]}
              ]
            }""";

    private static final String CONDENSED_EVENTS = """
            event:ev-slavery-argument | 1833 | Darwin and FitzRoy clash over slavery
              participants: charles-darwin (participant), robert-fitzroy (participant)
              psych: felt:moral outrage, disgust""";

    private static final String CONDENSED_INNER_STATES = """
            belief:slavery-abomination | Slavery is a moral abomination | holder:charles-darwin | scope:life
            goal:naval-discipline | Maintain ship discipline | holder:robert-fitzroy | scope:life""";

    @Test
    void includesInteractionHistory() {
        var skeleton = new RelationshipSkeleton("charles-darwin", "robert-fitzroy",
                "captain-subordinate", List.of("ev-slavery-argument"),
                "Collaboration deteriorating into conflict");

        ContentBrief brief = RelationshipBriefAssembler.assemble(
                skeleton, CONDENSED_EVENTS, CONDENSED_INNER_STATES, INVENTORY, List.of());

        assertTrue(brief.userPrompt().contains("Darwin and FitzRoy clash over slavery"));
    }

    @Test
    void includesInnerStatesForBothEntities() {
        var skeleton = new RelationshipSkeleton("charles-darwin", "robert-fitzroy",
                "captain-subordinate", List.of(), "Collaboration into conflict");

        ContentBrief brief = RelationshipBriefAssembler.assemble(
                skeleton, CONDENSED_EVENTS, CONDENSED_INNER_STATES, INVENTORY, List.of());

        assertTrue(brief.userPrompt().contains("holder:charles-darwin"));
        assertTrue(brief.userPrompt().contains("holder:robert-fitzroy"));
    }

    @Test
    void relationshipWithoutEventsStillAssembles() {
        var skeleton = new RelationshipSkeleton("charles-darwin", "susannah-darwin",
                "mother-child", List.of(),
                "Early loss shaped Darwin's emotional landscape");

        ContentBrief brief = RelationshipBriefAssembler.assemble(
                skeleton, "", "", INVENTORY, List.of());

        assertEquals("relationship", brief.contentType());
        assertTrue(brief.userPrompt().contains("Charles Darwin"));
        assertTrue(brief.userPrompt().contains("Susannah Darwin"));
        assertTrue(brief.userPrompt().contains("mother-child"));
        assertTrue(brief.userPrompt().contains("Early loss shaped"));
    }

    @Test
    void includesRelevantPassages() {
        var skeleton = new RelationshipSkeleton("charles-darwin", "robert-fitzroy",
                "captain-subordinate", List.of(), "Conflict");
        var relevant = new Passage("Darwin and FitzRoy had a fierce argument");
        var irrelevant = new Passage("The geological formations were fascinating");

        ContentBrief brief = RelationshipBriefAssembler.assemble(
                skeleton, "", "", INVENTORY, List.of(relevant, irrelevant));

        assertTrue(brief.userPrompt().contains("fierce argument"));
        assertFalse(brief.userPrompt().contains("geological formations"));
    }
}
