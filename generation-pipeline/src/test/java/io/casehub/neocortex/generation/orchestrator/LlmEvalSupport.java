package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatModel;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.PeriodSpec;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Shared fixtures and utilities for llm-eval tests.
 */
class LlmEvalSupport {

    private static final Logger LOG = Logger.getLogger(LlmEvalSupport.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final PeriodSpec BEAGLE_SA = new PeriodSpec(
            "beagle-sa", LocalDate.of(1832, 2, 28), LocalDate.of(1835, 9, 7),
            "Beagle voyage — South America");

    static Path projectRoot() {
        return Path.of("").toAbsolutePath().getParent();
    }

    static Path darwinInventoryPath() {
        return projectRoot().resolve("biographies/darwin/inventory-entity-focused.json");
    }

    static Path darwinBiomlPath() {
        return projectRoot().resolve("biographies/darwin/darwin-cognitive.bioml");
    }

    static Path darwinPassagesPath() {
        return projectRoot().resolve("biographies/darwin/corpus/passages.json");
    }

    static String loadInventory() throws Exception {
        return Files.readString(darwinInventoryPath());
    }

    static List<Passage> loadBeaglePassages() throws Exception {
        Path path = darwinPassagesPath();
        if (!Files.exists(path)) return List.of();

        JsonNode root = MAPPER.readTree(Files.readString(path));
        JsonNode passages = root.path("passages");
        var result = new ArrayList<Passage>();
        for (JsonNode p : passages) {
            String section = p.path("section").asText("");
            String text = p.path("text").asText("");
            if (text.isBlank()) continue;
            boolean beagleRelevant = section.contains("1831") || section.contains("1832")
                    || section.contains("1836") || section.contains("Beagle")
                    || section.contains("FitzRoy") || section.contains("South America");
            if (beagleRelevant) {
                result.add(new Passage(text, "corpus", "biography", null));
            }
        }
        return result;
    }

    static ChatModel createChatModel() {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        if (apiKey == null || apiKey.isBlank()) return null;
        try {
            var clazz = Class.forName("io.casehub.platform.agent.claude.AnthropicNativeChatModel");
            var clientClass = Class.forName("com.anthropic.client.AnthropicClient");
            var okHttpClass = Class.forName("com.anthropic.client.okhttp.AnthropicOkHttpClient");

            var builder = okHttpClass.getMethod("builder");
            var builderObj = builder.invoke(null);
            builderObj.getClass().getMethod("apiKey", String.class).invoke(builderObj, apiKey);
            var client = builderObj.getClass().getMethod("build").invoke(builderObj);

            var ctor = clazz.getConstructor(clientClass, String.class);
            return (ChatModel) ctor.newInstance(client, "claude-sonnet-4-20250514");
        } catch (Exception e) {
            LOG.info("Cannot create ChatModel: " + e.getMessage());
            return null;
        }
    }

    record PsychStats(int psychBlocks, int feltItems, int mechanisms, int patterns,
                       int participants, int events, int goals, int beliefs,
                       int fears, int reflections, int relationships) {

        int totalRichness() {
            return feltItems + mechanisms + patterns;
        }
    }

    static PsychStats countPsychStats(String bioml) {
        if (bioml == null || bioml.isBlank()) {
            return new PsychStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        String[] lines = bioml.split("\n");
        int psychBlocks = 0, feltItems = 0, mechanisms = 0, patterns = 0;
        int participants = 0, events = 0, goals = 0, beliefs = 0;
        int fears = 0, reflections = 0, relationships = 0;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("@event ")) events++;
            if (trimmed.startsWith("@participant ")) participants++;
            if (trimmed.startsWith("@goal ")) goals++;
            if (trimmed.startsWith("@belief ")) beliefs++;
            if (trimmed.startsWith("@fear ")) fears++;
            if (trimmed.startsWith("@reflection ")) reflections++;
            if (trimmed.startsWith("@relationship ")) relationships++;
            if (trimmed.equals("psych")) psychBlocks++;
            if (trimmed.startsWith("felt:")) {
                feltItems += trimmed.substring(5).split(",").length;
            }
            if (trimmed.startsWith("mechanism:")) mechanisms++;
            if (trimmed.startsWith("pattern:")) patterns++;
        }
        return new PsychStats(psychBlocks, feltItems, mechanisms, patterns,
                participants, events, goals, beliefs, fears, reflections, relationships);
    }

    static void logStats(Logger log, String label, PsychStats stats) {
        log.info(String.format("""

                --- %s ---
                Events: %d | Participants: %d | Psych blocks: %d
                Felt items: %d | Mechanisms: %d | Patterns: %d
                Goals: %d | Beliefs: %d | Fears: %d
                Reflections: %d | Relationships: %d
                Total richness (felt+mechanism+pattern): %d""",
                label, stats.events, stats.participants, stats.psychBlocks,
                stats.feltItems, stats.mechanisms, stats.patterns,
                stats.goals, stats.beliefs, stats.fears,
                stats.reflections, stats.relationships, stats.totalRichness()));
    }

    static Path outputDir(String testName) throws Exception {
        Path dir = projectRoot().resolve("biographies/darwin/eval-" + testName);
        Files.createDirectories(dir);
        return dir;
    }
}
