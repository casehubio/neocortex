package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.bioml.BiomlParser;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReferenceValidatorTest {

    private static final String VALID_DOC = """
            @bioml
              version: 1
              subject: charles-darwin
              sources: test

            @period beagle (1831 to 1836)
              description: Beagle voyage
              @event slavery-argument
                when: 1833
                description: Darwin and FitzRoy clash
                @participant charles-darwin
                  role: naturalist
                @participant robert-fitzroy
                  role: captain

            @goal earn-approval
              content: Earn father's approval
              holder: charles-darwin

            @belief gradualism
              content: Geological change is gradual
              holder: charles-darwin
              confidence: stated
              @period beagle (1831 to 1836)
                psych
                  felt: intellectual excitement
            """;

    private static final Set<String> ENTITY_IDS = Set.of("charles-darwin", "robert-fitzroy");
    private static final Set<String> EVENT_IDS = Set.of("slavery-argument");
    private static final Set<String> PERIOD_IDS = Set.of("beagle");

    @Test
    void entityRefsResolveToInventory() {
        var doc = BiomlParser.parse(VALID_DOC);
        var unresolved = ReferenceValidator.validate(doc, ENTITY_IDS, EVENT_IDS, PERIOD_IDS);
        assertTrue(unresolved.isEmpty(), "All refs should resolve: " + unresolved);
    }

    @Test
    void unresolvedEntityRefDetected() {
        var doc = BiomlParser.parse(VALID_DOC);
        var unresolved = ReferenceValidator.validate(doc,
                Set.of("charles-darwin"), EVENT_IDS, PERIOD_IDS);
        assertFalse(unresolved.isEmpty());
        assertTrue(unresolved.stream().anyMatch(r ->
                r.refType().equals("entity") && r.refValue().equals("robert-fitzroy")));
    }

    @Test
    void unresolvedPeriodRefDetected() {
        var doc = BiomlParser.parse(VALID_DOC);
        var unresolved = ReferenceValidator.validate(doc,
                ENTITY_IDS, EVENT_IDS, Set.of("other-period"));
        assertFalse(unresolved.isEmpty());
        assertTrue(unresolved.stream().anyMatch(r ->
                r.refType().equals("period") && r.refValue().equals("beagle")));
    }

    @Test
    void unresolvedRefsCollectedNotThrown() {
        var doc = BiomlParser.parse(VALID_DOC);
        var unresolved = ReferenceValidator.validate(doc,
                Set.of(), Set.of(), Set.of());
        assertFalse(unresolved.isEmpty());
        assertTrue(unresolved.size() >= 3);
    }

    @Test
    void unresolvedHolderEntityDetected() {
        String docWithUnknownHolder = """
                @bioml
                  version: 1
                  subject: test
                  sources: test

                @goal earn-approval
                  content: Earn approval
                  holder: unknown-entity
                """;
        var doc = BiomlParser.parse(docWithUnknownHolder);
        var unresolved = ReferenceValidator.validate(doc,
                Set.of("charles-darwin"), Set.of(), Set.of());
        assertTrue(unresolved.stream().anyMatch(r ->
                r.refType().equals("entity") && r.refValue().equals("unknown-entity")));
    }
}
