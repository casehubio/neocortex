package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.generation.Passage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

import static io.casehub.neocortex.generation.orchestrator.LlmEvalSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Verifies that the orchestrator's L0/L1/L2 discovery phases find known
 * Darwin events, goals, and reflections. This tests discovery exhaustiveness,
 * not prose quality.
 *
 * <p>Tagged llm-eval: requires real LLM access and ANTHROPIC_API_KEY.
 */
@Tag("llm-eval")
class OrchestratorDiscoveryExhaustivenessTest {

    private static final Logger LOG = Logger.getLogger(OrchestratorDiscoveryExhaustivenessTest.class.getName());

    // Known events the LLM should find for the Beagle SA period
    private static final List<String> KNOWN_L0_EVENTS = List.of(
            "slavery", "tierra del fuego", "punta alta");

    // Known inner states the LLM should find
    private static final List<String> KNOWN_L1_STATES = List.of(
            "natural", "species", "collect");

    // Known reflections/relationships the LLM should find
    private static final List<String> KNOWN_L2_CONTENT = List.of(
            "fitzroy", "observation");

    @Test
    void l0DiscoveryFindsKnownEvents() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        var responses = new CopyOnWriteArrayList<CapturedResponse>();
        ChatModel capturing = captureAndDelegate(chatModel, responses);

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        var orchestrator = new OrchestratedBiomlGenerator(capturing);
        orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        // Find the L0 discovery response
        String l0Response = responses.stream()
                .filter(r -> r.systemPrompt.contains("cataloguer of biographical events"))
                .map(r -> r.response)
                .findFirst().orElse(null);

        assertNotNull(l0Response, "L0 discovery call should have been made");

        LOG.info("\n========== L0 DISCOVERY EXHAUSTIVENESS ==========");
        LOG.info("L0 response length: " + l0Response.length());

        String l0Lower = l0Response.toLowerCase();
        int found = 0;
        for (String known : KNOWN_L0_EVENTS) {
            boolean present = l0Lower.contains(known);
            LOG.info("  " + known + ": " + (present ? "FOUND" : "MISSING"));
            if (present) found++;
        }
        LOG.info("Found " + found + "/" + KNOWN_L0_EVENTS.size() + " known events");
        LOG.info("=================================================\n");

        var dir = outputDir("discovery-exhaustiveness");
        Files.writeString(dir.resolve("l0-discovery.json"), l0Response);

        assertTrue(found >= 3,
                "L0 should find at least 3 known Darwin events, found " + found);
    }

    @Test
    void l1DiscoveryFindsKnownGoals() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        var responses = new CopyOnWriteArrayList<CapturedResponse>();
        ChatModel capturing = captureAndDelegate(chatModel, responses);

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        var orchestrator = new OrchestratedBiomlGenerator(capturing);
        orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        String l1Response = responses.stream()
                .filter(r -> r.systemPrompt.contains("cataloguer of psychological inner states"))
                .map(r -> r.response)
                .findFirst().orElse(null);

        assertNotNull(l1Response, "L1 discovery call should have been made");

        LOG.info("\n========== L1 DISCOVERY EXHAUSTIVENESS ==========");
        LOG.info("L1 response length: " + l1Response.length());

        String l1Lower = l1Response.toLowerCase();
        int found = 0;
        for (String known : KNOWN_L1_STATES) {
            boolean present = l1Lower.contains(known);
            LOG.info("  " + known + ": " + (present ? "FOUND" : "MISSING"));
            if (present) found++;
        }
        LOG.info("Found " + found + "/" + KNOWN_L1_STATES.size() + " known inner states");
        LOG.info("=================================================\n");

        var dir = outputDir("discovery-exhaustiveness");
        Files.writeString(dir.resolve("l1-discovery.json"), l1Response);

        assertTrue(found >= 2,
                "L1 should find at least 2 known inner state keywords, found " + found);
    }

    @Test
    void l2DiscoveryFindsKnownReflections() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        var responses = new CopyOnWriteArrayList<CapturedResponse>();
        ChatModel capturing = captureAndDelegate(chatModel, responses);

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        var orchestrator = new OrchestratedBiomlGenerator(capturing);
        orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        String l2ReflectionResponse = responses.stream()
                .filter(r -> r.systemPrompt.contains("cataloguer of meta-cognitive"))
                .map(r -> r.response)
                .findFirst().orElse(null);

        String l2RelationshipResponse = responses.stream()
                .filter(r -> r.systemPrompt.contains("cataloguer of significant interpersonal"))
                .map(r -> r.response)
                .findFirst().orElse(null);

        LOG.info("\n========== L2 DISCOVERY EXHAUSTIVENESS ==========");
        String combined = "";
        if (l2ReflectionResponse != null) {
            combined += l2ReflectionResponse;
            LOG.info("L2 reflection response length: " + l2ReflectionResponse.length());
        }
        if (l2RelationshipResponse != null) {
            combined += l2RelationshipResponse;
            LOG.info("L2 relationship response length: " + l2RelationshipResponse.length());
        }

        String l2Lower = combined.toLowerCase();
        int found = 0;
        for (String known : KNOWN_L2_CONTENT) {
            boolean present = l2Lower.contains(known);
            LOG.info("  " + known + ": " + (present ? "FOUND" : "MISSING"));
            if (present) found++;
        }
        LOG.info("Found " + found + "/" + KNOWN_L2_CONTENT.size() + " known L2 content");
        LOG.info("=================================================\n");

        var dir = outputDir("discovery-exhaustiveness");
        if (l2ReflectionResponse != null) {
            Files.writeString(dir.resolve("l2-reflections.json"), l2ReflectionResponse);
        }
        if (l2RelationshipResponse != null) {
            Files.writeString(dir.resolve("l2-relationships.json"), l2RelationshipResponse);
        }

        assertTrue(found >= 1,
                "L2 should find at least 1 known reflection/relationship keyword, found " + found);
    }

    record CapturedResponse(String systemPrompt, String userPrompt, String response) {}

    private static ChatModel captureAndDelegate(ChatModel delegate, List<CapturedResponse> capture) {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                ChatResponse response = delegate.doChat(request);
                String sys = request.messages().stream()
                        .filter(m -> m instanceof SystemMessage)
                        .map(m -> ((SystemMessage) m).text())
                        .findFirst().orElse("");
                String usr = request.messages().stream()
                        .filter(m -> m instanceof UserMessage)
                        .map(m -> ((UserMessage) m).singleText())
                        .findFirst().orElse("");
                capture.add(new CapturedResponse(sys, usr, response.aiMessage().text()));
                return response;
            }
        };
    }
}
