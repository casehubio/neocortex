package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventDiscoverySkeletonParserTest {

    @Test
    void parsesWellFormedSkeleton() {
        String json = """
                [{"id":"slavery-argument","description":"Darwin and FitzRoy clash over slavery",
                  "when":"1833","where":"HMS Beagle",
                  "participants":["charles-darwin","robert-fitzroy"],
                  "confidence":"stated"}]""";
        List<EventSkeleton> events = DiscoveryParser.parseEvents(json);
        assertEquals(1, events.size());
        EventSkeleton e = events.get(0);
        assertEquals("slavery-argument", e.id());
        assertEquals("Darwin and FitzRoy clash over slavery", e.description());
        assertEquals("1833", e.when());
        assertEquals("HMS Beagle", e.where());
        assertEquals(List.of("charles-darwin", "robert-fitzroy"), e.participantRefs());
        assertEquals("stated", e.confidence());
    }

    @Test
    void parsesMultipleEventsFromOnePeriod() {
        String json = """
                [
                  {"id":"ev-1","description":"First event","participants":[]},
                  {"id":"ev-2","description":"Second event","participants":[]},
                  {"id":"ev-3","description":"Third event","participants":[]}
                ]""";
        List<EventSkeleton> events = DiscoveryParser.parseEvents(json);
        assertEquals(3, events.size());
        assertEquals("ev-1", events.get(0).id());
        assertEquals("ev-2", events.get(1).id());
        assertEquals("ev-3", events.get(2).id());
    }

    @Test
    void handlesParticipantsNotInInventory() {
        String json = """
                [{"id":"ev-1","description":"Meeting with unknown person",
                  "participants":["charles-darwin","unknown-person-xyz"]}]""";
        List<EventSkeleton> events = DiscoveryParser.parseEvents(json);
        assertEquals(1, events.size());
        assertTrue(events.get(0).participantRefs().contains("unknown-person-xyz"));
    }

    @Test
    void rejectsMalformedSkeleton() {
        String json = """
                [{"description":"no id field","participants":[]}]""";
        assertThrows(DiscoveryParseException.class,
                () -> DiscoveryParser.parseEvents(json));
    }

    @Test
    void emptyResponseReturnsEmptyList() {
        assertEquals(List.of(), DiscoveryParser.parseEvents("[]"));
    }

    @Test
    void defaultsConfidenceToInferred() {
        String json = """
                [{"id":"ev-1","description":"An event","participants":[]}]""";
        List<EventSkeleton> events = DiscoveryParser.parseEvents(json);
        assertEquals("inferred", events.get(0).confidence());
    }

    @Test
    void optionalFieldsDefaultToNull() {
        String json = """
                [{"id":"ev-1","description":"An event","participants":[]}]""";
        List<EventSkeleton> events = DiscoveryParser.parseEvents(json);
        assertNull(events.get(0).when());
        assertNull(events.get(0).where());
    }
}
