package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InnerStateSkeletonParserTest {

    @Test
    void parsesGoalWithLifeSpanningScope() {
        String json = """
                [{"id":"earn-father-approval","type":"goal",
                  "content":"Earn father's approval and respect",
                  "holder":"charles-darwin","scope":"life",
                  "relatedEventIds":["ev-beagle-departure","ev-origin-publication"]}]""";
        List<InnerStateSkeleton> items = DiscoveryParser.parseInnerStates(json);
        assertEquals(1, items.size());
        InnerStateSkeleton s = items.get(0);
        assertEquals("earn-father-approval", s.id());
        assertEquals("goal", s.type());
        assertEquals("life", s.scope());
        assertNull(s.periodRef());
        assertEquals(2, s.relatedEventIds().size());
    }

    @Test
    void parsesBeliefsWithPeriodBoundScope() {
        String json = """
                [{"id":"species-fixity","type":"belief",
                  "content":"Species are immutable creations",
                  "holder":"charles-darwin","scope":"period",
                  "periodRef":"pre-beagle",
                  "relatedEventIds":["ev-cambridge-studies"]}]""";
        List<InnerStateSkeleton> items = DiscoveryParser.parseInnerStates(json);
        assertEquals("period", items.get(0).scope());
        assertEquals("pre-beagle", items.get(0).periodRef());
    }

    @Test
    void parsesRelatedEventRefs() {
        String json = """
                [{"id":"slavery-abomination","type":"belief",
                  "content":"Slavery is a moral abomination",
                  "holder":"charles-darwin","scope":"life",
                  "relatedEventIds":["ev-slavery-argument","ev-brazil-slavery"]}]""";
        List<InnerStateSkeleton> items = DiscoveryParser.parseInnerStates(json);
        assertEquals(List.of("ev-slavery-argument", "ev-brazil-slavery"),
                items.get(0).relatedEventIds());
    }

    @Test
    void rejectsMissingType() {
        String json = """
                [{"id":"no-type","content":"Something","holder":"darwin"}]""";
        assertThrows(DiscoveryParseException.class,
                () -> DiscoveryParser.parseInnerStates(json));
    }
}
