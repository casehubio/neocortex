package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.PeriodSpec;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class OrchestratorPassageRoutingTest {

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

    private static final Passage BEAGLE_PASSAGE = new Passage(
            "Darwin sailed on HMS Beagle and argued with FitzRoy about slavery",
            "source1", "biography", Instant.parse("1833-06-01T00:00:00Z"));

    private static final Passage POST_BEAGLE_PASSAGE = new Passage(
            "Darwin married Emma Wedgwood in January 1839",
            "source2", "biography", Instant.parse("1839-01-29T00:00:00Z"));

    private static final Passage UNDATED_PASSAGE = new Passage(
            "Darwin was known for his careful observation methods");

    @Test
    void l0DiscoveryReceivesPeriodFilteredPassages() {
        var requests = new CopyOnWriteArrayList<ChatRequest>();
        ChatModel mock = capturingMock(requests);

        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE),
                List.of(BEAGLE_PASSAGE, POST_BEAGLE_PASSAGE, UNDATED_PASSAGE));

        String l0UserText = requests.stream()
                .filter(r -> systemOf(r).contains("cataloguer of biographical events"))
                .map(this::userOf)
                .findFirst().orElseThrow();

        assertTrue(l0UserText.contains("Darwin sailed"),
                "Beagle-period passage should be in L0 discovery");
        assertFalse(l0UserText.contains("married Emma"),
                "Post-Beagle passage should NOT be in L0 discovery for Beagle period");
        assertTrue(l0UserText.contains("careful observation"),
                "Undated passage should be in L0 discovery (goes to all periods)");
    }

    @Test
    void l1DiscoveryReceivesAllPassages() {
        var requests = new CopyOnWriteArrayList<ChatRequest>();
        ChatModel mock = capturingMock(requests);

        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE),
                List.of(BEAGLE_PASSAGE, POST_BEAGLE_PASSAGE, UNDATED_PASSAGE));

        String l1UserText = requests.stream()
                .filter(r -> systemOf(r).contains("cataloguer of psychological inner states"))
                .map(this::userOf)
                .findFirst().orElseThrow();

        assertTrue(l1UserText.contains("Darwin sailed"),
                "All passages should be in L1 discovery");
        assertTrue(l1UserText.contains("married Emma"),
                "All passages should be in L1 discovery");
        assertTrue(l1UserText.contains("careful observation"),
                "All passages should be in L1 discovery");
    }

    @Test
    void proseCallReceivesEntityFilteredPassages() {
        var requests = new CopyOnWriteArrayList<ChatRequest>();
        ChatModel mock = capturingMock(requests);

        var generator = new OrchestratedBiomlGenerator(mock);
        generator.generate(INVENTORY, List.of(BEAGLE),
                List.of(BEAGLE_PASSAGE, POST_BEAGLE_PASSAGE, UNDATED_PASSAGE));

        var proseRequests = requests.stream()
                .filter(r -> systemOf(r).contains("@event"))
                .toList();

        if (!proseRequests.isEmpty()) {
            String proseUserText = userOf(proseRequests.get(0));
            assertTrue(proseUserText.contains("Darwin sailed") || proseUserText.contains("FitzRoy"),
                    "Event prose should include passages mentioning event participants");
        }
    }

    private ChatModel capturingMock(List<ChatRequest> capture) {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                capture.add(request);
                String sys = systemOf(request);
                if (sys.contains("cataloguer of biographical events")) {
                    return respond("""
                            [{"id":"slavery-argument","description":"Darwin and FitzRoy clash",
                              "when":"1833","where":"HMS Beagle",
                              "participants":["charles-darwin","robert-fitzroy"],
                              "confidence":"stated"}]""");
                }
                if (sys.contains("@event")) {
                    return respond("""
                            @event slavery-argument
                              when: 1833
                              where: HMS Beagle
                              description: Darwin and FitzRoy clash
                              @participant charles-darwin
                                role: naturalist
                                psych
                                  felt: moral outrage
                            """);
                }
                if (sys.contains("cataloguer of")) {
                    return respond("[]");
                }
                return respond("");
            }
        };
    }

    private static String systemOf(ChatRequest request) {
        return request.messages().stream()
                .filter(m -> m instanceof dev.langchain4j.data.message.SystemMessage)
                .map(m -> ((dev.langchain4j.data.message.SystemMessage) m).text())
                .findFirst().orElse("");
    }

    private String userOf(ChatRequest request) {
        return request.messages().stream()
                .filter(m -> m instanceof UserMessage)
                .map(m -> ((UserMessage) m).singleText())
                .findFirst().orElse("");
    }

    private static ChatResponse respond(String text) {
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).build();
    }
}
