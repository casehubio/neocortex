package io.casehub.neocortex.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("llm-eval")
class DarwinInventorySpikeTest {

    @Test
    void inventorySpike() throws Exception {
        ChatModel chatModel = createChatModelOrSkip();
        assumeTrue(chatModel != null, "No ANTHROPIC_API_KEY — skipping");

        System.out.println("=== Running Darwin Inventory Spike ===");
        System.out.println("Invoking LLM for entity inventory...");

        String response = invokeLlm(chatModel,
                EntityFirstGenerator.INVENTORY_PROMPT,
                "Produce a complete entity inventory for: Charles Darwin\n\n"
                + "Be exhaustive. Include every person, place, event, organisation, "
                + "concept, project, and goal from his entire life. This is a completeness "
                + "test — gaps are permanent.");

        assumeTrue(response != null, "LLM returned null response");

        String json = extractJson(response);
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(json);

        JsonNode entities = root.get("entities");
        JsonNode relationships = root.get("relationships");

        System.out.println("\n=== Inventory Results ===");
        System.out.printf("Entities: %d%n", entities.size());
        System.out.printf("Relationships: %d%n", relationships != null ? relationships.size() : 0);

        Map<String, Set<String>> byType = new LinkedHashMap<>();
        for (JsonNode entity : entities) {
            String type = entity.has("type") ? entity.get("type").asText() : "UNKNOWN";
            String name = entity.has("name") ? entity.get("name").asText() : entity.get("id").asText();
            byType.computeIfAbsent(type, k -> new LinkedHashSet<>()).add(name);
        }

        System.out.println("\n--- By Type ---");
        for (var entry : byType.entrySet()) {
            System.out.printf("%s (%d):%n", entry.getKey(), entry.getValue().size());
            for (String name : entry.getValue()) {
                System.out.printf("  - %s%n", name);
            }
        }

        Set<String> inventoryNames = new LinkedHashSet<>();
        for (JsonNode entity : entities) {
            inventoryNames.add(entity.has("name") ? entity.get("name").asText() : entity.get("id").asText());
        }

        Path baselinePath = Path.of("biographies/darwin/generation-v2-multipass-extraction-only.json");
        if (Files.exists(baselinePath)) {
            compareWithExtraction(inventoryNames, baselinePath, mapper);
        }

        Path projectRoot = Path.of(System.getProperty("user.dir")).getParent();
        Path outputPath = projectRoot.resolve("biographies/darwin/inventory-spike.json");
        if (Files.exists(outputPath.getParent())) {
            Files.writeString(outputPath, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root));
            System.out.println("\nInventory written to: " + outputPath);
        }

        System.out.println("\n=== Spike Complete ===");
    }

    private void compareWithExtraction(Set<String> inventoryNames, Path baselinePath,
                                        ObjectMapper mapper) throws Exception {
        System.out.println("\n--- Comparison with v2-multipass extraction ---");
        JsonNode baseline = mapper.readTree(Files.readString(baselinePath));

        int extractionEntities = baseline.at("/preGestation/entitiesExtracted").asInt(0);
        int extractionNodes = baseline.at("/preGestation/nodes").asInt(0);
        int extractionEdges = baseline.at("/preGestation/edges").asInt(0);
        double extractionOrphans = baseline.at("/preGestation/orphanRatio").asDouble(0);

        System.out.printf("Extraction: %d entities extracted, %d nodes, %d edges, %.1f%% orphan ratio%n",
                extractionEntities, extractionNodes, extractionEdges, extractionOrphans * 100);
        System.out.printf("Inventory:  %d entities%n", inventoryNames.size());
        System.out.printf("Delta:      %+d entities%n", inventoryNames.size() - extractionEntities);
    }

    private static String extractJson(String response) {
        String trimmed = response.strip();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.strip();
    }

    private String invokeLlm(ChatModel chatModel, String systemPrompt, String userPrompt) {
        try {
            var response = chatModel.chat(ChatRequest.builder()
                    .messages(List.of(SystemMessage.from(systemPrompt), UserMessage.from(userPrompt)))
                    .build());
            String text = response.aiMessage().text();
            return text == null || text.isEmpty() ? null : text;
        } catch (Exception e) {
            System.err.println("LLM invocation failed: " + e.getMessage());
            return null;
        }
    }

    private ChatModel createChatModelOrSkip() {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        if (apiKey == null || apiKey.isBlank()) return null;

        return AnthropicChatModel.builder()
                .apiKey(apiKey)
                .modelName("claude-sonnet-4-20250514")
                .maxTokens(8192) // LangChain4j's default of 1024 cuts extraction replies short
                .cacheSystemMessages(true)
                .cacheTools(true)
                .build();
    }
}
