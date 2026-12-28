package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.orchestrator.LlmEvalSupport.PsychStats;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.logging.Logger;

import static io.casehub.neocortex.generation.orchestrator.LlmEvalSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Compares orchestrated generation quality with and without condensed
 * prior-layer context in the discovery briefs. When the L1 discovery
 * receives condensed L0 events, its inner-state output should be richer
 * than when L1 runs blind (without event context).
 *
 * <p>This demonstrates the value of the layered architecture: each layer
 * builds on previous layers' discoveries.
 *
 * <p>Tagged llm-eval: requires real LLM access and ANTHROPIC_API_KEY.
 */
@Tag("llm-eval")
class LayerDependencyQualityTest {

    private static final Logger LOG = Logger.getLogger(LayerDependencyQualityTest.class.getName());

    @Test
    void priorLayerContextImprovesQuality() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        // --- (a) Normal orchestrated: L1/L2 get condensed prior-layer context ---
        LOG.info("Running orchestrated generation WITH prior-layer context...");
        var orchestrator = new OrchestratedBiomlGenerator(chatModel);
        String withContext = orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        // --- (b) Context-stripped: L1/L2 discovery prompts have event context replaced ---
        LOG.info("Running orchestrated generation WITHOUT prior-layer context...");
        ChatModel stripping = stripPriorLayerContext(chatModel);
        var strippedOrchestrator = new OrchestratedBiomlGenerator(stripping);
        String withoutContext = strippedOrchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        // --- Compare ---
        PsychStats withStats = countPsychStats(withContext);
        PsychStats withoutStats = countPsychStats(withoutContext);

        LOG.info("\n========== LAYER DEPENDENCY QUALITY ==========");
        logStats(LOG, "(a) With prior-layer context", withStats);
        logStats(LOG, "(b) Without prior-layer context", withoutStats);

        LOG.info(String.format("""

                --- Delta (with - without) ---
                Felt: %+d | Mechanism: %+d | Pattern: %+d
                Goals: %+d | Beliefs: %+d | Fears: %+d
                Total richness: %+d""",
                withStats.feltItems() - withoutStats.feltItems(),
                withStats.mechanisms() - withoutStats.mechanisms(),
                withStats.patterns() - withoutStats.patterns(),
                withStats.goals() - withoutStats.goals(),
                withStats.beliefs() - withoutStats.beliefs(),
                withStats.fears() - withoutStats.fears(),
                withStats.totalRichness() - withoutStats.totalRichness()));
        LOG.info("===============================================\n");

        var dir = outputDir("layer-dependency");
        Files.writeString(dir.resolve("with-context.bioml"), withContext);
        Files.writeString(dir.resolve("without-context.bioml"), withoutContext);

        assertTrue(withStats.totalRichness() >= withoutStats.totalRichness(),
                "Output with prior-layer context should be at least as rich: with="
                        + withStats.totalRichness() + " without=" + withoutStats.totalRichness());
    }

    /**
     * Wraps a ChatModel to strip condensed event/inner-state context from
     * L1 and L2 discovery prompts, simulating generation without layer
     * dependency. The stripping removes the "Events discovered so far"
     * and "Inner states" sections from user prompts sent to inner-state
     * and reflection/relationship discovery calls.
     */
    private static ChatModel stripPriorLayerContext(ChatModel delegate) {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                String sys = request.messages().stream()
                        .filter(m -> m instanceof SystemMessage)
                        .map(m -> ((SystemMessage) m).text())
                        .findFirst().orElse("");

                boolean isL1Discovery = sys.contains("cataloguer of psychological inner states");
                boolean isL2Discovery = sys.contains("cataloguer of meta-cognitive")
                        || sys.contains("cataloguer of significant interpersonal");

                if (isL1Discovery || isL2Discovery) {
                    String userText = request.messages().stream()
                            .filter(m -> m instanceof UserMessage)
                            .map(m -> ((UserMessage) m).singleText())
                            .findFirst().orElse("");

                    String stripped = stripContextSections(userText);
                    var newRequest = ChatRequest.builder()
                            .messages(List.of(
                                    SystemMessage.from(sys),
                                    UserMessage.from(stripped)))
                            .build();
                    return delegate.doChat(newRequest);
                }
                return delegate.doChat(request);
            }
        };
    }

    private static String stripContextSections(String userPrompt) {
        String result = userPrompt;
        int eventsIdx = result.indexOf("\n\nEvents discovered so far:");
        if (eventsIdx >= 0) {
            int nextSection = result.indexOf("\n\nEntity inventory:", eventsIdx + 1);
            if (nextSection >= 0) {
                result = result.substring(0, eventsIdx) + result.substring(nextSection);
            }
        }
        int eventsIdx2 = result.indexOf("\n\nEvents:");
        if (eventsIdx2 >= 0) {
            int nextSection = result.indexOf("\n\nEntity inventory:", eventsIdx2 + 1);
            if (nextSection < 0) {
                nextSection = result.indexOf("\n\nSource passages:", eventsIdx2 + 1);
            }
            if (nextSection >= 0) {
                result = result.substring(0, eventsIdx2) + result.substring(nextSection);
            }
        }
        int innerIdx = result.indexOf("\n\nInner states:");
        if (innerIdx >= 0) {
            int nextSection = result.indexOf("\n\nEntity inventory:", innerIdx + 1);
            if (nextSection < 0) {
                nextSection = result.indexOf("\n\nSource passages:", innerIdx + 1);
            }
            if (nextSection >= 0) {
                result = result.substring(0, innerIdx) + result.substring(nextSection);
            }
        }
        return result;
    }
}
