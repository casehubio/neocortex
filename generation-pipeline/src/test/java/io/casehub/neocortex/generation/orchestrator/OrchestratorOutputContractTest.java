package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.generation.PeriodSpec;
import io.casehub.neocortex.generation.bioml.BiomlParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OrchestratorOutputContractTest {

    private static final PeriodSpec BEAGLE = new PeriodSpec(
            "beagle", LocalDate.of(1831, 12, 27), LocalDate.of(1836, 10, 2),
            "Beagle voyage");

    private static final String INVENTORY = """
            {"subject": "charles-darwin", "entities": [
              {"id": "charles-darwin", "name": "Charles Darwin", "type": "person",
               "aliases": ["Darwin"], "relationships": [
                 {"target": "robert-fitzroy", "type": "captain"}
               ]},
              {"id": "robert-fitzroy", "name": "Robert FitzRoy", "type": "person",
               "aliases": ["FitzRoy"], "relationships": []}
            ]}""";

    private static String bioml;

    @BeforeAll
    static void generateOnce() {
        ChatModel mock = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                String systemText = request.messages().stream()
                        .filter(m -> m instanceof dev.langchain4j.data.message.SystemMessage)
                        .map(m -> ((dev.langchain4j.data.message.SystemMessage) m).text())
                        .findFirst().orElse("");

                if (systemText.contains("cataloguer of biographical events")) {
                    return respond("""
                            [{"id":"slavery-argument","description":"Darwin and FitzRoy clash",
                              "when":"1833","where":"HMS Beagle",
                              "participants":["charles-darwin","robert-fitzroy"],
                              "confidence":"stated"}]""");
                }
                if (systemText.contains("@event")) {
                    return respond("""
                            @event slavery-argument
                              when: 1833
                              where: HMS Beagle
                              description: Darwin and FitzRoy clash over slavery
                              @participant charles-darwin
                                role: naturalist
                                psych
                                  felt: moral outrage
                              @participant robert-fitzroy
                                role: captain
                                psych
                                  felt: indignation
                            """);
                }
                if (systemText.contains("cataloguer of psychological inner states")) {
                    return respond("""
                            [{"id":"earn-approval","type":"goal","content":"Earn approval",
                              "holder":"charles-darwin","scope":"life","periodRef":null,
                              "relatedEventIds":["slavery-argument"]}]""");
                }
                if (systemText.contains("@goal")) {
                    return respond("""
                            @goal earn-approval
                              content: Earn father's approval
                              holder: charles-darwin
                              confidence: inferred
                            """);
                }
                if (systemText.contains("cataloguer of meta-cognitive")) {
                    return respond("[]");
                }
                if (systemText.contains("cataloguer of significant interpersonal")) {
                    return respond("[]");
                }
                return respond("");
            }
        };
        var generator = new OrchestratedBiomlGenerator(mock);
        bioml = generator.generate(INVENTORY, List.of(BEAGLE), List.of());
    }

    @Test
    void mergedDocumentPassesBiomlParserValidation() {
        var result = BiomlParser.validate(bioml);
        assertTrue(result.valid(), "Merged document must be valid: " + result);
    }

    @Test
    void mergedDocumentParsesWithoutErrors() {
        assertDoesNotThrow(() -> BiomlParser.parse(bioml));
    }

    @Test
    void noEntityBlocksInOutput() {
        var doc = BiomlParser.parse(bioml);
        assertTrue(doc.entities().isEmpty());
    }

    @Test
    void noDevDimensionsInOutput() {
        var doc = BiomlParser.parse(bioml);
        assertTrue(doc.themes().isEmpty(),
                "No @wound/@tension/@drive/@muse in seed output");
    }

    @Test
    void eventsNestedInsidePeriods() {
        var doc = BiomlParser.parse(bioml);
        assertFalse(doc.periods().isEmpty());
        boolean hasEvents = doc.periods().stream()
                .anyMatch(p -> !p.events().isEmpty());
        assertTrue(hasEvents, "Events should be nested inside periods");
    }

    @Test
    void cognitiveEntriesAreTopLevel() {
        var doc = BiomlParser.parse(bioml);
        assertFalse(doc.cognitiveEntries().isEmpty());
    }

    @Test
    void allEntityRefsResolveToInventory() {
        var doc = BiomlParser.parse(bioml);
        Set<String> entityIds = Set.of("charles-darwin", "robert-fitzroy");
        var unresolved = ReferenceValidator.validate(doc, entityIds,
                Set.of("slavery-argument"), Set.of("beagle"));
        assertTrue(unresolved.isEmpty(),
                "All refs must resolve: " + unresolved);
    }

    private static ChatResponse respond(String text) {
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).build();
    }
}
