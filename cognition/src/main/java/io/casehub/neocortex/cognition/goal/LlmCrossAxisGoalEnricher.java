package io.casehub.neocortex.cognition.goal;

import io.casehub.neocortex.cognition.narrative.DerivedTheme;
import io.casehub.neocortex.cognition.narrative.NarrativeState;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.SessionPipeline;
import org.jspecify.annotations.Nullable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LlmCrossAxisGoalEnricher implements CrossAxisGoalEnricher {

    private static final Logger LOG = Logger.getLogger(LlmCrossAxisGoalEnricher.class.getName());

    private static final String SYSTEM_PROMPT =
            "You are a goal formation analyst. Generate a concise, specific "
            + "compound goal description that combines the given drive axes. "
            + "Respond with a single sentence only.";

    private final @Nullable SessionPipeline sessionPipeline;

    public LlmCrossAxisGoalEnricher(@Nullable SessionPipeline sessionPipeline) {
        this.sessionPipeline = sessionPipeline;
    }

    @Override
    public @Nullable DriveGoalProposal enrich(String agentId,
                                              DriveGoalProposal heuristic,
                                              NarrativeState narrative,
                                              DerivedTheme sourceTheme) {
        String prompt = buildPrompt(heuristic, narrative, sourceTheme);
        String text   = invokeText(prompt, agentId);
        if (text == null) {return null;}

        return new DriveGoalProposal(heuristic.axis(), heuristic.goalName(),
                                     text.trim(),
                                     "LLM-enriched cross-axis: " + sourceTheme.label(),
                                     heuristic.driveIntensity(), heuristic.suggestedPriority(),
                                     heuristic.proposalAttributes());
    }

    private @Nullable String invokeText(String userPrompt, String agentId) {
        var pipeline = this.sessionPipeline;
        if (pipeline == null) {return null;}
        try {
            var session      = pipeline.openSession("cross-axis-enrichment-" + agentId, AgentSessionInit.of(SYSTEM_PROMPT));
            var responseText = new StringBuilder();
            session.query(userPrompt).subscribe().asStream()
                   .filter(e -> e instanceof AgentEvent.TextDelta)
                   .map(e -> ((AgentEvent.TextDelta) e).text())
                   .forEach(responseText::append);
            var text = responseText.toString();
            return text.isBlank() ? null : text;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Agent invocation failed for cross-axis goal enrichment", e);
            return null;
        }
    }

    private String buildPrompt(DriveGoalProposal proposal, NarrativeState narrative,
                                DerivedTheme theme) {
        var sb = new StringBuilder();
        sb.append("Theme: ").append(theme.label())
          .append(" (salience: ").append(String.format(java.util.Locale.ROOT, "%.2f", theme.salience())).append(")\n");
        // In key order and to two decimals: the weights are an unordered map, and its toString printed
        // them in a JVM-dependent order with full precision.
        sb.append("Axes: ").append(theme.axisModulationWeights().entrySet().stream()
                .sorted(java.util.Comparator.comparing(e -> e.getKey().name()))
                .map(e -> e.getKey().name() + " " + String.format(java.util.Locale.ROOT, "%.2f", e.getValue()))
                .collect(java.util.stream.Collectors.joining(", "))).append("\n");
        sb.append("Current goal: ").append(proposal.goalDescription()).append("\n");
        var episodes = narrative.episodes();
        if (!episodes.isEmpty()) {
            sb.append("Recent episodes:\n");
            episodes.stream().limit(3).forEach(e ->
                    sb.append("- ").append(e.description()).append("\n"));
        }
        sb.append("\nGenerate a single sentence describing a compound goal that combines these axes.");
        return sb.toString();
    }
}
