package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.mindmap.*;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceRecorded;
import io.casehub.neocortex.memory.experience.Outcome;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class ActionAppraisalObserver {

    private static final Logger LOG = Logger.getLogger(ActionAppraisalObserver.class.getName());

    private final MindMapStore store;
    private final ActionAppraisal appraisal;
    private final EffectiveCognitiveDefaults registry;
    /** Where the emotions an appraisal returns go; resolved when used, so no sink is built before it is needed. */
    private final Iterable<ActionEmotionSink> sinks;

    @Inject
    public ActionAppraisalObserver(Instance<MindMapStore> store,
                                    Instance<ActionAppraisal> appraisal,
                                    Instance<EffectiveCognitiveDefaults> registry,
                                    Instance<ActionEmotionSink> sinks) {
        this.store     = store.isResolvable() ? store.get() : null;
        this.appraisal = appraisal.isResolvable() ? appraisal.get() : null;
        this.registry  = registry.isResolvable() ? registry.get() : null;
        this.sinks     = sinks;
    }

    ActionAppraisalObserver(MindMapStore store, ActionAppraisal appraisal,
                             EffectiveCognitiveDefaults registry) {
        this(store, appraisal, registry, null);
    }

    /**
     * For a host that assembles the pipeline in code: it constructs the observer and calls
     * {@link #onExperienceRecorded} for each experience it records.
     *
     * @param sink where the emotions the appraisal returns go (the cognition module's
     *             {@code ActionEmotionMoodBridge}), or null to appraise without passing them on
     */
    public ActionAppraisalObserver(MindMapStore store, ActionAppraisal appraisal,
                                    EffectiveCognitiveDefaults registry, ActionEmotionSink sink) {
        this.store     = store;
        this.appraisal = appraisal;
        this.registry  = registry;
        this.sinks     = sink != null ? java.util.List.of(sink) : java.util.List.of();
    }

    public void onExperienceRecorded(@Observes ExperienceRecorded event) {
        if (store == null || appraisal == null) return;
        if (!(event.event() instanceof Outcome outcome)) return;

        try {
            String agentId = outcome.agentId();
            String tenantId = outcome.tenantId();

            ActionOutcome actionOutcome = mapOutcome(outcome);
            double goalRelevance = computeGoalRelevance(outcome, tenantId, actionOutcome);
            AppraisalWeights weights = lookupWeights(tenantId, agentId);

            var selfContext = new ActionContext(
                    agentId, agentId, tenantId, outcome.turnId(),
                    outcome.description(), outcome.capability(), actionOutcome,
                    goalRelevance, PadProjection.NEUTRAL, weights, outcome.timestamp());
            deliver(selfContext, appraisal.appraise(selfContext));

            String targetAgent = outcome.metadata().get(ExperienceAttributeKeys.TARGET_AGENT);
            if (targetAgent != null && !targetAgent.equals(agentId)) {
                var otherContext = new ActionContext(
                        targetAgent, agentId, tenantId, outcome.turnId(),
                        outcome.description(), outcome.capability(), actionOutcome,
                        goalRelevance, PadProjection.NEUTRAL, weights, outcome.timestamp());
                deliver(otherContext, appraisal.appraise(otherContext));
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Action appraisal failed for event " + event.memoryId(), e);
        }
    }

    /**
     * Hands the emotions one appraisal returned to every sink, once. In both contexts they belong to
     * {@code context.apprasingAgentId()}, the agent whose outcome was recorded: the second context is that
     * agent's appraisal of the target agent's action, not the target's own. An empty result is not delivered.
     */
    private void deliver(ActionContext context, java.util.List<io.casehub.neocortex.cognitive.CognitiveEmotion> emotions) {
        if (emotions == null || emotions.isEmpty() || sinks == null) return;
        var delivered = java.util.List.copyOf(emotions);
        for (ActionEmotionSink sink : sinks) {
            sink.onActionEmotions(context, delivered);
        }
    }

    ActionOutcome mapOutcome(Outcome outcome) {
        String explicit = outcome.metadata().get(ExperienceAttributeKeys.OUTCOME_STATUS);
        if (explicit != null) {
            return switch (explicit.toLowerCase()) {
                case "success" -> ActionOutcome.SUCCESS;
                case "failure" -> ActionOutcome.FAILURE;
                default -> ActionOutcome.NEUTRAL;
            };
        }
        Double confidence = outcome.confidence();
        if (confidence != null) {
            if (confidence >= 0.7) return ActionOutcome.SUCCESS;
            if (confidence <= 0.3) return ActionOutcome.FAILURE;
        }
        return ActionOutcome.NEUTRAL;
    }

    double computeGoalRelevance(Outcome outcome, String tenantId, ActionOutcome actionOutcome) {
        String goalSgId = findGoalSubgraph(tenantId);
        if (goalSgId == null) return 0.0;

        double maxRelevance = 0.0;
        String capability = outcome.capability();

        for (MindMapNode node : store.nodesIn(goalSgId, tenantId)) {
            String status = node.property("status").orElse("active");
            if (!"active".equals(status)) continue;
            // A tenant holds many agents' goals in one subgraph. A goal marked with another agent's
            // agent-id is not the acting agent's; an unmarked goal counts for every agent, the rule
            // CognitiveGoalOrchestrator applies to the same subgraph.
            String owner = node.property("agent-id").orElse(null);
            if (owner != null && !owner.equals(outcome.agentId())) continue;

            boolean matches = false;
            if (capability != null) {
                String goalName = node.name().toLowerCase();
                String capLower = capability.toLowerCase();
                if (goalName.contains(capLower) || capLower.contains(goalName)) {
                    matches = true;
                }
                String goalCapability = node.property("capability").orElse("");
                if (!goalCapability.isEmpty() && goalCapability.equalsIgnoreCase(capability)) {
                    matches = true;
                }
            }

            if (matches) {
                double priority = node.property("priority")
                        .map(v -> {
                            try { return Double.parseDouble(v); }
                            catch (NumberFormatException e) { return 0.5; }
                        })
                        .orElse(0.5);
                double relevance = priority;
                if (actionOutcome == ActionOutcome.FAILURE) relevance = -relevance;
                if (Math.abs(relevance) > Math.abs(maxRelevance)) {
                    maxRelevance = relevance;
                }
            }
        }
        return maxRelevance;
    }

    private String findGoalSubgraph(String tenantId) {
        for (MindMapSubgraph sg : store.listSubgraphs(tenantId)) {
            if (SubgraphTypes.GOAL.equals(sg.type())) {
                return sg.id();
            }
        }
        return null;
    }

    private AppraisalWeights lookupWeights(String tenantId, String agentId) {
        if (registry == null) return AppraisalWeights.NEUTRAL;
        var defaults = registry.forAgentOrDefaults(tenantId, agentId);
        var w = defaults.appraisalWeights();
        return w != null ? w : AppraisalWeights.NEUTRAL;
    }
}
