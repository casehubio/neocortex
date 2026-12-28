package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.PeriodSpec;
import io.casehub.neocortex.generation.bioml.BiomlParser;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BiomlMergeAssemblerTest {

    private static final PeriodSpec BEAGLE = new PeriodSpec(
            "beagle", LocalDate.of(1831, 12, 27), LocalDate.of(1836, 10, 2),
            "Beagle voyage");

    private static final PeriodSpec DOWN_HOUSE = new PeriodSpec(
            "down-house", LocalDate.of(1842, 1, 1), LocalDate.of(1882, 4, 19),
            "Down House years");

    private static final String EVENT_SLAVERY = """
            @event slavery-argument
              when: 1833
              where: HMS Beagle
              description: Darwin and FitzRoy clash over slavery
              @participant charles-darwin
                role: naturalist
                psych
                  felt: moral outrage, disgust""";

    private static final String EVENT_FOSSILS = """
            @event punta-alta-fossils
              when: 1832
              where: Punta Alta
              description: Darwin discovers giant fossil bones
              @participant charles-darwin
                role: collector
                psych
                  felt: excitement, wonder""";

    private static final String GOAL_FRAGMENT = """
            @goal earn-approval
              content: Earn father's approval through scientific achievement
              holder: charles-darwin
              confidence: inferred""";

    private static final String BELIEF_FRAGMENT = """
            @belief gradualism
              content: Geological change is gradual
              holder: charles-darwin
              confidence: stated""";

    private static final String FEAR_FRAGMENT = """
            @fear public-ridicule
              content: Fear of public ridicule for radical ideas
              holder: charles-darwin""";

    private static final String REFLECTION_FRAGMENT = """
            @reflection geographic-replacement
              content: Species replace each other geographically
              holder: charles-darwin
              evidence-weight: strong""";

    private static final String RELATIONSHIP_FRAGMENT = """
            @relationship charles-darwin
              target: robert-fitzroy
              type: captain-companion
              psych
                felt: gratitude, anxiety about moods""";

    @Test
    void assemblesHeaderPeriodsCognitiveReflectionsRelationships() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of("beagle", List.of(EVENT_SLAVERY)),
                List.of(GOAL_FRAGMENT, BELIEF_FRAGMENT, FEAR_FRAGMENT),
                List.of(REFLECTION_FRAGMENT),
                List.of(RELATIONSHIP_FRAGMENT));
        var doc = BiomlParser.parse(result);
        assertNotNull(doc);
        assertEquals("charles-darwin", doc.header().subject());
        assertEquals(1, doc.periods().size());
        assertTrue(doc.cognitiveEntries().size() >= 3);
        assertTrue(result.contains("pipeline-status: seed: complete"));
    }

    @Test
    void eventsGroupedIntoPeriods() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE, DOWN_HOUSE),
                Map.of("beagle", List.of(EVENT_SLAVERY, EVENT_FOSSILS)),
                List.of(), List.of(), List.of());
        var doc = BiomlParser.parse(result);
        assertEquals(2, doc.periods().size());
        assertEquals(2, doc.periods().get(0).events().size());
        assertEquals(0, doc.periods().get(1).events().size());
    }

    @Test
    void eventsChronologicalWithinPeriod() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of("beagle", List.of(EVENT_SLAVERY, EVENT_FOSSILS)),
                List.of(), List.of(), List.of());
        var doc = BiomlParser.parse(result);
        var events = doc.periods().get(0).events();
        assertEquals(2, events.size());
        assertEquals("punta-alta-fossils", events.get(0).id());
        assertEquals("slavery-argument", events.get(1).id());
    }

    @Test
    void noEntityBlocksInOutput() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of("beagle", List.of(EVENT_SLAVERY)),
                List.of(GOAL_FRAGMENT), List.of(), List.of());
        var doc = BiomlParser.parse(result);
        assertTrue(doc.entities().isEmpty());
    }

    @Test
    void pipelineStatusSetToSeedComplete() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of("beagle", List.of(EVENT_SLAVERY)),
                List.of(), List.of(), List.of());
        assertTrue(result.contains("pipeline-status: seed: complete"));
    }

    @Test
    void emptyPeriodsStillProduceBlocks() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of(),
                List.of(), List.of(), List.of());
        var doc = BiomlParser.parse(result);
        assertEquals(1, doc.periods().size());
        assertTrue(doc.periods().get(0).events().isEmpty());
    }

    @Test
    void passesValidation() {
        String result = BiomlMergeAssembler.merge("charles-darwin",
                List.of(BEAGLE),
                Map.of("beagle", List.of(EVENT_SLAVERY)),
                List.of(GOAL_FRAGMENT),
                List.of(REFLECTION_FRAGMENT),
                List.of(RELATIONSHIP_FRAGMENT));
        var validation = BiomlParser.validate(result);
        assertTrue(validation.valid(), "Merged document must pass validation");
    }
}
