package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.PeriodSpec;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PassageRouterTest {

    private static final PeriodSpec BEAGLE = new PeriodSpec("beagle",
            LocalDate.of(1831, 12, 27), LocalDate.of(1836, 10, 2), "Beagle voyage");

    @Test
    void routesPassagesByTemporalOverlap() {
        var inRange = new Passage("Darwin sailed south", null, null,
                Instant.parse("1833-06-01T00:00:00Z"));
        var outOfRange = new Passage("Darwin married Emma", null, null,
                Instant.parse("1839-01-29T00:00:00Z"));
        var undated = new Passage("Background about Darwin");

        List<Passage> routed = PassageRouter.forPeriod(
                List.of(inRange, outOfRange, undated), BEAGLE);

        assertEquals(2, routed.size());
        assertTrue(routed.contains(inRange));
        assertTrue(routed.contains(undated));
        assertFalse(routed.contains(outOfRange));
    }

    @Test
    void undatedPassagesGoToAllPeriods() {
        var undated = new Passage("General background");
        var downHouse = new PeriodSpec("down-house",
                LocalDate.of(1842, 1, 1), LocalDate.of(1882, 4, 19), "Down House");

        List<Passage> beagleRouted = PassageRouter.forPeriod(List.of(undated), BEAGLE);
        List<Passage> downHouseRouted = PassageRouter.forPeriod(List.of(undated), downHouse);

        assertEquals(1, beagleRouted.size());
        assertEquals(1, downHouseRouted.size());
    }

    @Test
    void proseCallPassagesFilteredByEntityCooccurrence() {
        var mentionsDarwin = new Passage("Charles Darwin observed the geology");
        var mentionsFitzRoy = new Passage("Captain FitzRoy disagreed strongly");
        var mentionsNeither = new Passage("The weather was pleasant that day");

        List<Passage> routed = PassageRouter.forItem(
                List.of(mentionsDarwin, mentionsFitzRoy, mentionsNeither),
                List.of("Charles Darwin"),
                List.of("Darwin", "CD"));

        assertEquals(1, routed.size());
        assertTrue(routed.contains(mentionsDarwin));
        assertFalse(routed.contains(mentionsFitzRoy));
        assertFalse(routed.contains(mentionsNeither));
    }

    @Test
    void aliasMatchingWorks() {
        var mentionsAlias = new Passage("Darwin wrote to Henslow about his findings");

        List<Passage> routed = PassageRouter.forItem(
                List.of(mentionsAlias),
                List.of("Charles Robert Darwin"),
                List.of("Darwin", "CD"));

        assertEquals(1, routed.size());
    }

    @Test
    void emptyEntityListReturnsEmpty() {
        var passage = new Passage("Some text");
        List<Passage> routed = PassageRouter.forItem(
                List.of(passage), List.of(), List.of());
        assertTrue(routed.isEmpty());
    }
}
