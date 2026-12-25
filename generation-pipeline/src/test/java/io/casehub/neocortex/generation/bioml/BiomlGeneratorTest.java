package io.casehub.neocortex.generation.bioml;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class BiomlGeneratorTest {

    private static final String VALID_BIOML = """
            @bioml
              version: 1
              subject: test
              subject-name: "Test"
              sources: test-source
            
            @entity darwin
              type: person
              canonical: "Charles Darwin"
              confidence: stated
            """;

    private static final String INVENTORY = """
            {"subject": "test", "entities": [{"id": "darwin", "name": "Charles Darwin", "type": "person"}]}
            """;

    @Test
    void returnsValidBioml() {
        var generator = new BiomlGenerator(stubProvider(VALID_BIOML));
        String result = generator.generateBioml(INVENTORY, "early-life");
        assertNotNull(result);
        assertTrue(result.contains("@bioml"));
    }

    @Test
    void retriesOnEmptyResponseAndThrows() {
        var callCount = new AtomicInteger(0);
        ChatModel provider = replying(() -> {
            callCount.incrementAndGet();
            return "";
        });

        var generator = new BiomlGenerator(provider);
        var ex = assertThrows(BiomlGenerationException.class,
                () -> generator.generateBioml(INVENTORY, "early-life"));
        assertEquals(3, ex.attempts());
        assertFalse(ex.truncated());
        assertEquals(3, callCount.get());
    }

    @Test
    void retriesOnTruncatedResponseAndThrows() {
        // No trailing newline = truncated
        String truncated = "@bioml\n  version: 1\n  subject: test\n  subject-name: \"Test\"\n  sources: test-source\n\n@entity darwin\n  type: person\n  @period early-life\n    @event childhood\n      when: 1820\n      description:\n        Darwin showed early int";

        var callCount = new AtomicInteger(0);
        ChatModel provider = replying(() -> {
            callCount.incrementAndGet();
            return truncated;
        });

        var generator = new BiomlGenerator(provider);
        var ex = assertThrows(BiomlGenerationException.class,
                () -> generator.generateBioml(INVENTORY, "early-life"));
        assertTrue(ex.truncated());
        assertEquals(3, callCount.get());
    }

    @Test
    void neverReturnsNull() {
        var generator = new BiomlGenerator(stubProvider(VALID_BIOML));
        String result = generator.generateBioml(INVENTORY, "early-life");
        assertNotNull(result);
    }

    private static ChatModel stubProvider(String response) {
        return replying(() -> response);
    }

    private static ChatModel replying(Supplier<String> reply) {
        return new ChatModel() {
            @Override public ChatResponse doChat(ChatRequest request) {
                return ChatResponse.builder().aiMessage(AiMessage.from(reply.get())).build();
            }
        };
    }
}
