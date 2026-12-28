package io.casehub.neocortex.generation.orchestrator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PatternSkeletonParserTest {

    @Test
    void parsesReflectionWithRelatedEventsAndInnerStates() {
        String json = """
                [{"id":"geographical-replacement","patternDescription":"Species replace each other geographically",
                  "relatedEventIds":["ev-galapagos","ev-patagonia"],
                  "relatedInnerStateIds":["species-fixity"]}]""";
        List<ReflectionSkeleton> reflections = DiscoveryParser.parseReflections(json);
        assertEquals(1, reflections.size());
        ReflectionSkeleton r = reflections.get(0);
        assertEquals("geographical-replacement", r.id());
        assertEquals("Species replace each other geographically", r.patternDescription());
        assertEquals(List.of("ev-galapagos", "ev-patagonia"), r.relatedEventIds());
        assertEquals(List.of("species-fixity"), r.relatedInnerStateIds());
    }

    @Test
    void parsesRelationshipWithEntityPairAndArc() {
        String json = """
                [{"entityA":"charles-darwin","entityB":"robert-fitzroy",
                  "type":"captain-subordinate",
                  "keyEventIds":["ev-slavery-argument","ev-beagle-departure"],
                  "arcDescription":"Collaboration deteriorating into conflict over moral values"}]""";
        List<RelationshipSkeleton> rels = DiscoveryParser.parseRelationships(json);
        assertEquals(1, rels.size());
        RelationshipSkeleton rs = rels.get(0);
        assertEquals("charles-darwin", rs.entityA());
        assertEquals("robert-fitzroy", rs.entityB());
        assertEquals("captain-subordinate", rs.type());
        assertEquals(2, rs.keyEventIds().size());
    }

    @Test
    void handlesEmptyRelationshipList() {
        assertEquals(List.of(), DiscoveryParser.parseRelationships("[]"));
    }
}
