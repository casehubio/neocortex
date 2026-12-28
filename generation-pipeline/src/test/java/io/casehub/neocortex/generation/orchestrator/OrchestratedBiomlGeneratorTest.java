package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.PeriodSpec;
import io.casehub.neocortex.generation.bioml.BiomlParser;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class OrchestratedBiomlGeneratorTest {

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
               "aliases": ["FitzRoy"], "relationships": [
                 {"target": "charles-darwin", "type": "naturalist"}
               ]}
            ]}""";

    private static final String L0_DISCOVERY = """
            [{"id":"slavery-argument","description":"Darwin and FitzRoy clash over slavery",
              "when":"1833","where":"HMS Beagle",
              "participants":["charles-darwin","robert-fitzroy"],
              "confidence":"stated"}]""";

    private static final String L0_EVENT_PROSE = """
            @event slavery-argument
              when: 1833
              where: HMS Beagle
              description: Darwin and FitzRoy clash over slavery
              @participant charles-darwin
                role: naturalist
                psych
                  felt: moral outrage, disgust, fear of confrontation
                  pattern: idealism challenged by authority
                  mechanism: deep moral conviction clashing with social deference
              @participant robert-fitzroy
                role: captain
                psych
                  felt: indignation, wounded authority
                  pattern: authority challenged by subordinate
            """;

    private static final String L1_DISCOVERY = """
            [{"id":"earn-approval","type":"goal","content":"Earn father's approval",
              "holder":"charles-darwin","scope":"life","periodRef":null,
              "relatedEventIds":["slavery-argument"]}]""";

    private static final String L1_GOAL_PROSE = """
            @goal earn-approval
              content: Earn father's approval through scientific achievement
              holder: charles-darwin
              confidence: inferred
              evidence-weight: strong
            """;

    private static final String L2_REFLECTION_DISCOVERY = """
            [{"id":"moral-courage","patternDescription":"Standing up despite social cost",
              "relatedEventIds":["slavery-argument"],
              "relatedInnerStateIds":["earn-approval"]}]""";

    private static final String L2_RELATIONSHIP_DISCOVERY = """
            [{"entityA":"charles-darwin","entityB":"robert-fitzroy",
              "type":"captain-companion",
              "keyEventIds":["slavery-argument"],
              "arcDescription":"Collaboration to conflict"}]""";

    private static final String L2_REFLECTION_PROSE = """
            @reflection moral-courage
              content: Standing up for moral convictions despite social cost
              holder: charles-darwin
              evidence-weight: moderate
            """;

    private static final String L2_RELATIONSHIP_PROSE = """
            @relationship charles-darwin
              target: robert-fitzroy
              type: captain-companion
              description: Collaboration evolving into conflict
              psych
                felt: gratitude, anxiety about moods, intellectual respect
                pattern: warm companionship to sudden eruptions
                mechanism: mutual dependence exposed irreconcilable differences
            """;

    @Test
    void endToEndWithCannedResponses() {
        ChatModel mock = cannedResponseModel();
        var generator = new OrchestratedBiomlGenerator(mock);
        String bioml = generator.generate(INVENTORY, List.of(BEAGLE), List.of());
        var validation = BiomlParser.validate(bioml);
        assertTrue(validation.valid(), "Merged document must be valid BioML: " + validation);
        var doc = BiomlParser.parse(bioml);
        assertNotNull(doc);
        assertEquals("charles-darwin", doc.header().subject());
        assertFalse(doc.periods().isEmpty());
        assertFalse(doc.periods().get(0).events().isEmpty());
        assertFalse(doc.cognitiveEntries().isEmpty());
    }

    @Test
    void layerOrderingEnforced() {
        var requests = new ArrayList<ChatRequest>();
        ChatModel mock = requestCapturingModel(requests);
        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE), List.of());

        assertTrue(requests.size() >= 6, "Expected at least 6 calls (3 discovery + 3 prose)");

        String firstDiscovery = extractUserText(requests.get(0));
        assertTrue(firstDiscovery.contains("enumerate") || firstDiscovery.contains("event"),
                "First call should be L0 discovery");

        boolean l1SeesCondensedEvents = requests.stream()
                .map(this::extractUserText)
                .filter(t -> t.contains("goal") || t.contains("belief") || t.contains("fear"))
                .anyMatch(t -> t.contains("slavery-argument"));
        assertTrue(l1SeesCondensedEvents, "L1 discovery should see condensed L0 events");
    }

    @Test
    void discoveryCallUsesAnalyticalSystemPrompt() {
        var requests = new ArrayList<ChatRequest>();
        ChatModel mock = requestCapturingModel(requests);
        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE), List.of());

        String systemText = requests.get(0).messages().stream()
                .filter(m -> m instanceof dev.langchain4j.data.message.SystemMessage)
                .map(m -> ((dev.langchain4j.data.message.SystemMessage) m).text())
                .findFirst().orElseThrow();
        assertTrue(systemText.contains("enumerate"), "Discovery system prompt should use analytical framing");
    }

    @Test
    void proseCallUsesNarrativeSystemPrompt() {
        var requests = new ArrayList<ChatRequest>();
        ChatModel mock = requestCapturingModel(requests);
        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE), List.of());

        boolean anyProseHasBioml = requests.stream()
                .skip(1)
                .map(r -> r.messages().stream()
                        .filter(m -> m instanceof dev.langchain4j.data.message.SystemMessage)
                        .map(m -> ((dev.langchain4j.data.message.SystemMessage) m).text())
                        .findFirst().orElse(""))
                .anyMatch(s -> s.contains("BioML") || s.contains("psych"));
        assertTrue(anyProseHasBioml, "Prose calls should reference BioML format");
    }

    @Test
    void eachProseCallIsStateless() {
        var requests = new ArrayList<ChatRequest>();
        ChatModel mock = requestCapturingModel(requests);
        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE), List.of());

        for (ChatRequest req : requests) {
            assertEquals(2, req.messages().size(),
                    "Each call should have exactly 1 system + 1 user message");
        }
    }

    @Test
    void retryOnEmptyResponse() {
        var callCount = new AtomicInteger(0);
        ChatModel mock = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                int n = callCount.incrementAndGet();
                String userText = extractUserTextFromRequest(request);
                if (userText.contains("enumerate") && userText.contains("event")) {
                    if (n == 1) return respond("");
                    return respond(L0_DISCOVERY);
                }
                return respondToRequest(request);
            }
        };
        var generator = new OrchestratedBiomlGenerator(mock);
        String bioml = generator.generate(INVENTORY, List.of(BEAGLE), List.of());
        assertNotNull(bioml);
        assertTrue(callCount.get() > 6, "Should have retried the empty response");
    }

    @Test
    void maxRetriesExhaustedSkipsItem() {
        ChatModel mock = new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                String userText = extractUserTextFromRequest(request);
                if (userText.contains("enumerate") && userText.contains("event")) {
                    return respond(L0_DISCOVERY);
                }
                if (userText.contains("Generate BioML @event") || userText.contains("slavery-argument")) {
                    return respond("invalid garbage");
                }
                return respondToRequest(request);
            }
        };
        var generator = new OrchestratedBiomlGenerator(mock);
        String bioml = generator.generate(INVENTORY, List.of(BEAGLE), List.of());
        assertNotNull(bioml, "Should still produce a document even with skipped items");
    }

    @Test
    void noDevDimensionsInOutput() {
        ChatModel mock = cannedResponseModel();
        var generator = new OrchestratedBiomlGenerator(mock);
        String bioml = generator.generate(INVENTORY, List.of(BEAGLE), List.of());
        assertFalse(bioml.contains("@wound"));
        assertFalse(bioml.contains("@tension"));
        assertFalse(bioml.contains("@drive"));
        assertFalse(bioml.contains("@muse"));
    }

    private ChatModel cannedResponseModel() {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                return respondToRequest(request);
            }
        };
    }

    private ChatModel requestCapturingModel(List<ChatRequest> capture) {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                capture.add(request);
                return respondToRequest(request);
            }
        };
    }

    private static ChatResponse respondToRequest(ChatRequest request) {
        String userText = extractUserTextFromRequest(request);
        String systemText = request.messages().stream()
                .filter(m -> m instanceof dev.langchain4j.data.message.SystemMessage)
                .map(m -> ((dev.langchain4j.data.message.SystemMessage) m).text())
                .findFirst().orElse("");

        if (systemText.contains("cataloguer of biographical events")) {
            return respond(L0_DISCOVERY);
        }
        if (systemText.contains("cataloguer of psychological inner states")) {
            return respond(L1_DISCOVERY);
        }
        if (systemText.contains("cataloguer of meta-cognitive")) {
            return respond(L2_REFLECTION_DISCOVERY);
        }
        if (systemText.contains("cataloguer of significant interpersonal")) {
            return respond(L2_RELATIONSHIP_DISCOVERY);
        }
        if (systemText.contains("@event")) {
            return respond(L0_EVENT_PROSE);
        }
        if (systemText.contains("@goal")) {
            return respond(L1_GOAL_PROSE);
        }
        if (systemText.contains("@reflection")) {
            return respond(L2_REFLECTION_PROSE);
        }
        if (systemText.contains("@relationship")) {
            return respond(L2_RELATIONSHIP_PROSE);
        }
        return respond("");
    }

    private static ChatResponse respond(String text) {
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).build();
    }

    private static String extractUserTextFromRequest(ChatRequest request) {
        return request.messages().stream()
                .filter(m -> m instanceof UserMessage)
                .map(m -> ((UserMessage) m).singleText())
                .findFirst().orElse("");
    }

    private String extractUserText(ChatRequest request) {
        return extractUserTextFromRequest(request);
    }
}
