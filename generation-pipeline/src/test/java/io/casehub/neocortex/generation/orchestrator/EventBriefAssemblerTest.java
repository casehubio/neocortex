package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.SituationBrief;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventBriefAssemblerTest {

    private static final String DARWIN_INVENTORY = """
            {
              "subject": "charles-darwin",
              "entities": [
                {
                  "id": "charles-darwin",
                  "name": "Charles Darwin",
                  "type": "PERSON",
                  "aliases": ["Darwin", "CD"],
                  "relationships": [
                    {"target": "robert-fitzroy", "type": "captain-of"}
                  ]
                },
                {
                  "id": "robert-fitzroy",
                  "name": "Robert FitzRoy",
                  "type": "PERSON",
                  "aliases": ["FitzRoy", "Captain FitzRoy"],
                  "relationships": [
                    {"target": "charles-darwin", "type": "captain-of"}
                  ]
                },
                {
                  "id": "hms-beagle",
                  "name": "HMS Beagle",
                  "type": "PLACE",
                  "aliases": ["the Beagle"],
                  "relationships": []
                }
              ]
            }""";

    @Test
    void assemblesFromSkeletonAndInventory() {
        var skeleton = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash over slavery", "1833", "HMS Beagle",
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        SituationBrief brief = EventBriefAssembler.assemble(
                skeleton, DARWIN_INVENTORY, List.of(), List.of());

        assertEquals("Charles Darwin", brief.subjectName());
        assertEquals("slavery-argument", brief.eventId());
        assertEquals("Darwin and FitzRoy clash over slavery", brief.eventDescription());
        assertEquals("1833", brief.when());
        assertEquals("HMS Beagle", brief.where());
        assertEquals(2, brief.participants().size());
    }

    @Test
    void participantRelationshipsResolvedFromInventory() {
        var skeleton = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash", "1833", "HMS Beagle",
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        SituationBrief brief = EventBriefAssembler.assemble(
                skeleton, DARWIN_INVENTORY, List.of(), List.of());

        var fitzroy = brief.participants().stream()
                .filter(p -> p.entityName().contains("FitzRoy")).findFirst().orElseThrow();
        assertNotNull(fitzroy.relationshipToSubject());
        assertTrue(fitzroy.relationshipToSubject().contains("captain-of"));
    }

    @Test
    void priorEventsFromSamePeriodIncluded() {
        var priorEvent = new EventSkeleton("beagle-departure",
                "Beagle departs Plymouth", "1831", "Plymouth",
                List.of("charles-darwin", "robert-fitzroy"), "stated");
        var targetEvent = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash", "1833", "HMS Beagle",
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        SituationBrief brief = EventBriefAssembler.assemble(
                targetEvent, DARWIN_INVENTORY, List.of(priorEvent), List.of());

        var fitzroy = brief.participants().stream()
                .filter(p -> p.entityName().contains("FitzRoy")).findFirst().orElseThrow();
        assertNotNull(fitzroy.priorEmotionalContext());
        assertTrue(fitzroy.priorEmotionalContext().contains("beagle-departure"));
    }

    @Test
    void passageRoutedByEntityCooccurrence() {
        var skeleton = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash", "1833", null,
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        var relevant = new Passage("Darwin argued with FitzRoy about slavery");
        var irrelevant = new Passage("The geology of Patagonia was remarkable");

        SituationBrief brief = EventBriefAssembler.assemble(
                skeleton, DARWIN_INVENTORY, List.of(), List.of(relevant, irrelevant));

        assertTrue(brief.contextNarrative().contains("Darwin argued"));
        assertFalse(brief.contextNarrative().contains("geology of Patagonia"));
    }

    @Test
    void renderedBriefFollowsGoldenPattern() {
        var skeleton = new EventSkeleton("slavery-argument",
                "Darwin and FitzRoy clash over slavery", "1833", "HMS Beagle",
                List.of("charles-darwin", "robert-fitzroy"), "stated");

        SituationBrief brief = EventBriefAssembler.assemble(
                skeleton, DARWIN_INVENTORY, List.of(), List.of());

        String rendered = brief.render();
        assertTrue(rendered.contains("What happened:"));
        assertTrue(rendered.contains("Participants:"));
        assertTrue(rendered.contains("Charles Darwin"));
        assertTrue(rendered.contains("Robert FitzRoy"));
    }

    @Test
    void unknownParticipantUsesIdAsName() {
        var skeleton = new EventSkeleton("meeting",
                "Meeting with unknown person", "1834", null,
                List.of("charles-darwin", "mysterious-stranger"), "speculated");

        SituationBrief brief = EventBriefAssembler.assemble(
                skeleton, DARWIN_INVENTORY, List.of(), List.of());

        assertEquals(2, brief.participants().size());
        var stranger = brief.participants().stream()
                .filter(p -> p.entityName().contains("mysterious-stranger")).findFirst().orElseThrow();
        assertEquals("mysterious-stranger", stranger.entityName());
    }
}
