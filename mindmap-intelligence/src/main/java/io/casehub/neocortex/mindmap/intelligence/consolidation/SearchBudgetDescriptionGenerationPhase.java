package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.SearchBudgetConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.session.ParallelLlmExecutor;
import io.casehub.platform.agent.session.SessionPipeline;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consolidation phase that generates LLM prose describing an agent's default
 * cognitive search disposition. Crystallises to MindMap COGNITIVE subgraph
 * nodes with the {@value #GENERATED_TRAIT} trait.
 * <p>
 * Runs at {@code @Priority(28)} — after DriveDescriptionGenerationPhase (22)
 * and PrioritySignatureDerivationPhase (27), before CommunitySummaryPhase (30).
 * <p>
 * Rendering style grounded in Anthropic "Functional Emotions" (2026):
 * cognitive state descriptions causally influence LLM behavior.
 */
@ApplicationScoped
@Priority(28)
public class SearchBudgetDescriptionGenerationPhase implements ConsolidationPhase {

    private static final Logger LOG = Logger.getLogger(
            SearchBudgetDescriptionGenerationPhase.class.getName());

    static final String GENERATED_TRAIT = "SearchBudgetGenerated";

    private static final String SYSTEM_PROMPT = """
            You describe an agent's default cognitive search disposition — how they \
            naturally approach exploration and problem-solving, shaped by their personality.

            Given the search budget parameters (breadth, laterality, depth, convergence) \
            and personality context, write a 2-3 sentence description of what this agent's \
            default exploration style FEELS LIKE from the inside. Use second person ("you").

            Do not name the parameters. Do not give instructions. Describe the felt \
            cognitive state — what naturally draws attention, what satisfies, what feels \
            incomplete, how quickly synthesis arrives.

            Respond with JSON only: {"description": "..."}""";

    private static final String SYSTEM_PROMPT_WITH_EXTREME = """
            You describe an agent's cognitive search disposition — how they \
            naturally approach exploration and problem-solving, shaped by their personality.

            Given the search budget parameters, write TWO descriptions of 2-3 sentences \
            each, both in second person ("you"):

            1. **Normal range** — how they naturally explore under moderate motivation.
            2. **Extreme intensity** — how their exploration changes under extreme \
            motivation pressure (past their tolerance peak). What degrades first and \
            what holds? Does pressure sharpen their focus or scatter it?

            Do not name the parameters. Do not give instructions. Describe the felt \
            cognitive state.

            Respond with JSON only: {"normal": "...", "extreme": "..."}""";

    private final MindMapStore store;
    private final CognitiveDefaultsRegistry defaultsRegistry;
    private final @Nullable SessionPipeline sessionPipeline;

    @Inject
    public SearchBudgetDescriptionGenerationPhase(
            MindMapStore store,
            CognitiveDefaultsRegistry defaultsRegistry,
            Instance<SessionPipeline> sessionPipelineInstance) {
        this.store = store;
        this.defaultsRegistry = defaultsRegistry;
        this.sessionPipeline = sessionPipelineInstance != null && sessionPipelineInstance.isResolvable()
                ? sessionPipelineInstance.get() : null;
    }

    SearchBudgetDescriptionGenerationPhase(
            MindMapStore store,
            CognitiveDefaultsRegistry defaultsRegistry,
            @Nullable SessionPipeline sessionPipeline) {
        this.store = store;
        this.defaultsRegistry = defaultsRegistry;
        this.sessionPipeline = sessionPipeline;
    }

    @Override
    public String name() {
        return "search-budget-description";
    }

    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        var tasks = new ArrayList<java.util.function.Consumer<AgentSession>>();
        var agentConfigs = new ArrayList<Map.Entry<String, SearchBudgetConfig>>();

        for (CognitiveDefaults defaults : defaultsRegistry.allProfiles()) {
            if (defaults.tenantId() != null && !tenantId.equals(defaults.tenantId())) continue;
            if (defaults.searchBudgetConfig() == null) continue;

            String agentId = defaults.agentId();
            SearchBudgetConfig config = defaults.searchBudgetConfig();

            boolean hasExtremeFeatures = config.extremeInteraction() != null || config.fatigue() != null;

            if (sessionPipeline != null) {
                agentConfigs.add(Map.entry(agentId, config));
                tasks.add(session -> {
                    String userPrompt = buildUserPrompt(agentId, config);
                    try {
                        var responseText = new StringBuilder();
                        session.query(userPrompt).subscribe().asStream()
                               .filter(e -> e instanceof AgentEvent.TextDelta)
                               .map(e -> ((AgentEvent.TextDelta) e).text())
                               .forEach(responseText::append);
                        if (hasExtremeFeatures) {
                            String normal = extractField(responseText.toString(), "normal");
                            String extreme = extractField(responseText.toString(), "extreme");
                            if (normal == null) normal = generateFallback(config);
                            if (extreme == null) extreme = generateExtremeFallback(config);
                            crystallise(agentId, tenantId, normal, extreme);
                        } else {
                            String description = extractDescription(responseText.toString());
                            if (description == null) description = generateFallback(config);
                            crystallise(agentId, tenantId, description, null);
                        }
                    } catch (Exception e) {
                        LOG.log(Level.FINE, "LLM call failed for " + agentId, e);
                        crystallise(agentId, tenantId, generateFallback(config),
                                hasExtremeFeatures ? generateExtremeFallback(config) : null);
                    }
                });
            } else {
                crystallise(agentId, tenantId, generateFallback(config),
                        hasExtremeFeatures ? generateExtremeFallback(config) : null);
            }
        }

        if (!tasks.isEmpty() && sessionPipeline != null) {
            boolean anyExtreme = agentConfigs.stream()
                    .anyMatch(e -> e.getValue().extremeInteraction() != null || e.getValue().fatigue() != null);
            try {
                ParallelLlmExecutor.execute(sessionPipeline, "consolidation", 6,
                        anyExtreme ? SYSTEM_PROMPT_WITH_EXTREME : SYSTEM_PROMPT,
                        "search-budget-description", tasks);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "LLM search budget description generation failed", e);
                for (var entry : agentConfigs) {
                    boolean extreme = entry.getValue().extremeInteraction() != null || entry.getValue().fatigue() != null;
                    crystallise(entry.getKey(), tenantId, generateFallback(entry.getValue()),
                            extreme ? generateExtremeFallback(entry.getValue()) : null);
                }
            }
        }
    }

    private void crystallise(String agentId, String tenantId, String description, @Nullable String extremeDescription) {
        var existing = store.search(MindMapQuery.of(tenantId, 10)
                        .withTraits(Set.of(GENERATED_TRAIT)))
                .stream()
                .filter(n -> n.traits().contains(GENERATED_TRAIT))
                .filter(n -> agentId.equals(n.property("agent-id").orElse(null)))
                .findFirst();

        var props = new java.util.HashMap<String, String>();
        props.put("description", description);
        if (extremeDescription != null) {
            props.put("extreme-description", extremeDescription);
        }

        if (existing.isPresent()) {
            store.updateNode(existing.get().id(),
                    NodeUpdate.empty().withPropertiesToSet(props),
                    tenantId);
        } else {
            props.put("agent-id", agentId);
            store.addNode(
                    NodeInput.of("search-budget-" + agentId, SubgraphTypes.COGNITIVE)
                            .withTraits(Set.of(GENERATED_TRAIT))
                            .withProperties(props),
                    tenantId);
        }
    }

    private String buildUserPrompt(String agentId, SearchBudgetConfig config) {
        var sb = new StringBuilder();
        sb.append(String.format(
                "Agent: %s\nBreadth steepness: %.1f, midpoint: %.2f\n"
                        + "Laterality steepness: %.1f, midpoint: %.2f, threat floor: %.2f\n"
                        + "Depth steepness: %.1f, midpoint: %.2f\n"
                        + "Convergence steepness: %.1f, midpoint: %.2f\n"
                        + "Pathological threshold: %.2f",
                agentId,
                config.breadthSteepness(), config.breadthMidpoint(),
                config.lateralitySteepness(), config.lateralityMidpoint(), config.lateralityThreatFloor(),
                config.depthSteepness(), config.depthMidpoint(),
                config.convergenceSteepness(), config.convergenceMidpoint(),
                config.pathologicalThreshold()));
        if (config.channelModulation() != null) {
            var mod = config.channelModulation();
            sb.append(String.format(
                    "\nChannel tendencies:\n"
                            + "- Specific focus depth boost: %.2f\n"
                            + "- Diversive breadth boost: %.2f\n"
                            + "- Deprivation convergence boost: %.2f\n"
                            + "- Low comprehension laterality boost: %.2f\n"
                            + "- High comprehension convergence boost: %.2f",
                    mod.specificDepthBoost(), mod.diversiveBreadthBoost(),
                    mod.deprivationConvergenceBoost(),
                    mod.lowComprehensionLateralityBoost(),
                    mod.highComprehensionConvergenceBoost()));
        }
        if (config.extremeInteraction() != null || config.fatigue() != null) {
            sb.append(String.format("\nExtreme peak tolerance: %.2f", config.extremePeak()));
        }
        if (config.fatigue() != null) {
            var f = config.fatigue();
            sb.append(String.format(
                    "\nFatigue effects: depth=%.2f, breadth=%.2f, laterality=%.2f, convergence=%.2f, maxTicks=%d",
                    f.depthEffect(), f.breadthEffect(), f.lateralityEffect(), f.convergenceEffect(), f.maxTicks()));
        }
        return sb.toString();
    }

    private static @Nullable String extractDescription(String response) {
        if (response == null || !response.contains("\"description\"")) return null;
        int start = response.indexOf("\"description\"");
        int valueStart = response.indexOf("\"", start + 14) + 1;
        int valueEnd = response.indexOf("\"", valueStart);
        if (valueEnd > valueStart) return response.substring(valueStart, valueEnd);
        return null;
    }

    private static @Nullable String extractField(String response, String field) {
        if (response == null || !response.contains("\"" + field + "\"")) {return null;}
        int start      = response.indexOf("\"" + field + "\"");
        int valueStart = response.indexOf("\"", start + field.length() + 2) + 1;
        int valueEnd   = response.indexOf("\"", valueStart);
        if (valueEnd > valueStart) {return response.substring(valueStart, valueEnd);}
        return null;
    }

    static String generateExtremeFallback(SearchBudgetConfig config) {
        var sb = new StringBuilder();
        if (config.fatigue() != null) {
            var f = config.fatigue();
            if (f.depthEffect() > -0.05) {
                sb.append("Pressure sharpens you. Your focus narrows to essential threads and holds there. ");
            } else {
                sb.append("High pressure overwhelms your capacity to sustain threads. ");
            }
            if (f.convergenceEffect() > 0) {
                sb.append("Fatigue, when it comes, takes breadth first — you stop scanning for alternatives and commit to the line you're on.");
            } else {
                sb.append("Your convergence stutters — you know you should synthesise, but uncertainty prevents commitment.");
            }
        } else {
            sb.append("Under extreme motivation, your exploration narrows. What held your attention broadens or contracts depending on what you can sustain.");
        }
        return sb.toString().trim();
    }


    // Calibrated empirically — personality profile classification thresholds
    static String generateFallback(SearchBudgetConfig config) {
        boolean broadExplorer = config.breadthSteepness() > 6.0 || config.breadthMidpoint() < 0.45;
        boolean deepDiver = config.depthMidpoint() < 0.45;
        boolean quickConverter = config.convergenceMidpoint() < 0.45;
        boolean fixationProne = config.pathologicalThreshold() < 1.2;

        var sb = new StringBuilder();
        if (broadExplorer) {
            sb.append("Multiple angles present themselves naturally — single explanations rarely satisfy. ");
        } else {
            sb.append("You tend toward focused investigation rather than broad scanning. ");
        }

        if (deepDiver) {
            sb.append("Threads pull you deeper before you're ready to surface. ");
        }

        if (quickConverter) {
            sb.append("Synthesis arrives early — you move from exploration to conclusion without lingering.");
        } else if (fixationProne) {
            sb.append("When something grips your attention, letting go doesn't come easily.");
        } else {
            sb.append("You balance exploration and conclusion at a steady pace.");
        }

        if (config.channelModulation() != null) {
            var mod = config.channelModulation();
            var d = io.casehub.neocortex.cognitive.ChannelModulationConfig.defaults();
            if (mod.specificDepthBoost() > d.specificDepthBoost() + 0.02) {
                sb.append(" When a specific question grips you, the world narrows and depth pulls you in.");
            }
            if (mod.diversiveBreadthBoost() > d.diversiveBreadthBoost() + 0.02) {
                sb.append(" Broad curiosity fans out quickly — angles multiply before convergence arrives.");
            }
            if (mod.deprivationConvergenceBoost() > d.deprivationConvergenceBoost() + 0.02) {
                sb.append(" Unresolved gaps create pressure — you feel the pull to close them.");
            }
        }

        return sb.toString().trim();
    }
}
