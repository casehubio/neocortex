package io.casehub.neocortex.generation.orchestrator;

import dev.langchain4j.model.chat.ChatModel;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.bioml.BiomlGenerator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.logging.Logger;

import static io.casehub.neocortex.generation.orchestrator.LlmEvalSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Compares orchestrated (layered L0→L1→L2) generation against monolithic
 * (single-call) BiomlGenerator for the Darwin Beagle SA period.
 *
 * <p>Tagged llm-eval: requires real LLM access and ANTHROPIC_API_KEY.
 * Run with {@code mvn test -pl generation-pipeline -Pllm-eval}.
 */
@Tag("llm-eval")
class OrchestratedVsMonolithicComparisonTest {

    private static final Logger LOG = Logger.getLogger(OrchestratedVsMonolithicComparisonTest.class.getName());

    @Test
    void orchestratedProducesRicherEvents() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        // --- Monolithic: single-call BiomlGenerator ---
        LOG.info("Running monolithic generation...");
        String monolithicOutput;
        try {
            var generator = new BiomlGenerator(chatModel);
            monolithicOutput = generator.generateBioml(inventory, "beagle-sa", passages);
        } catch (Exception e) {
            LOG.warning("Monolithic generation failed: " + e.getMessage());
            monolithicOutput = null;
        }

        // --- Orchestrated: layered L0→L1→L2 ---
        LOG.info("Running orchestrated generation...");
        var orchestrator = new OrchestratedBiomlGenerator(chatModel);
        String orchestratedOutput = orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);

        // --- Compare ---
        PsychStats monoStats = countPsychStats(monolithicOutput);
        PsychStats orchStats = countPsychStats(orchestratedOutput);

        LOG.info("\n========== ORCHESTRATED vs MONOLITHIC ==========");
        logStats(LOG, "Monolithic (single-call)", monoStats);
        logStats(LOG, "Orchestrated (L0→L1→L2)", orchStats);

        LOG.info(String.format("""

                --- Delta ---
                Felt: %+d | Mechanism: %+d | Pattern: %+d
                Participants: %+d | Events: %+d
                Total richness: %+d""",
                orchStats.feltItems() - monoStats.feltItems(),
                orchStats.mechanisms() - monoStats.mechanisms(),
                orchStats.patterns() - monoStats.patterns(),
                orchStats.participants() - monoStats.participants(),
                orchStats.events() - monoStats.events(),
                orchStats.totalRichness() - monoStats.totalRichness()));
        LOG.info("================================================\n");

        // Write outputs for inspection
        var dir = outputDir("orch-vs-mono");
        if (monolithicOutput != null) {
            Files.writeString(dir.resolve("monolithic.bioml"), monolithicOutput);
        }
        Files.writeString(dir.resolve("orchestrated.bioml"), orchestratedOutput);

        // Orchestrated should produce measurably richer output
        assertTrue(orchStats.feltItems() > monoStats.feltItems(),
                "Orchestrated should produce more felt items: orch=" + orchStats.feltItems()
                        + " mono=" + monoStats.feltItems());
        assertTrue(orchStats.mechanisms() > monoStats.mechanisms(),
                "Orchestrated should produce more mechanism entries: orch=" + orchStats.mechanisms()
                        + " mono=" + monoStats.mechanisms());
        assertTrue(orchStats.participants() >= monoStats.participants(),
                "Orchestrated should produce at least as many per-participant psych: orch="
                        + orchStats.participants() + " mono=" + monoStats.participants());
    }

    @Test
    void orchestratedProducesCrossCuttingContent() throws Exception {
        assumeTrue(Files.exists(darwinInventoryPath()), "Darwin inventory fixture not found");
        ChatModel chatModel = createChatModel();
        assumeTrue(chatModel != null, "No LLM access — skipping eval");

        String inventory = loadInventory();
        List<Passage> passages = loadBeaglePassages();

        var orchestrator = new OrchestratedBiomlGenerator(chatModel);
        String output = orchestrator.generate(inventory, List.of(BEAGLE_SA), passages);
        PsychStats stats = countPsychStats(output);

        LOG.info("\n========== CROSS-CUTTING CONTENT ==========");
        logStats(LOG, "Orchestrated output", stats);
        LOG.info("============================================\n");

        assertTrue(stats.goals() > 0, "L1 should produce goals");
        assertTrue(stats.beliefs() > 0 || stats.fears() > 0,
                "L1 should produce beliefs or fears");
        assertTrue(stats.reflections() > 0 || stats.relationships() > 0,
                "L2 should produce reflections or relationships");
    }
}
