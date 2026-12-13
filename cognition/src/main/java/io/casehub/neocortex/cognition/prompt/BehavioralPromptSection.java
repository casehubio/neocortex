package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.gut.GutFeeling;
import io.casehub.neocortex.cognition.gut.GutFeelingParticipant;
import io.casehub.neocortex.cognition.habit.ArousalContext;
import io.casehub.neocortex.cognition.habit.HabitConfig;
import io.casehub.neocortex.cognition.habit.HabitReliabilityComputer;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class BehavioralPromptSection implements CognitionPromptRenderer {

    private final           MindMapStore          mindMapStore;
    private final @Nullable GutFeelingParticipant gutFeelingParticipant;
    private final @Nullable PromptRenderingConfig config;
    private final @Nullable BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor;
    private final @Nullable BiFunction<String, String, Optional<ArousalContext>> arousalAccessor;
    private final @Nullable Supplier<Map<String, Set<String>>> competitionGroupAccessor;
    private final           HabitConfig habitConfig;
    private final @Nullable BiFunction<String, String, io.casehub.neocortex.cognitive.index.HabitDefaults> habitDefaultsAccessor;
    private final java.util.function.Function<String, @Nullable String> descriptions;


    public BehavioralPromptSection(MindMapStore mindMapStore) {
        this(mindMapStore, null, null);
    }

    public BehavioralPromptSection(MindMapStore mindMapStore,
                                   @Nullable GutFeelingParticipant gutFeelingParticipant) {
        this(mindMapStore, gutFeelingParticipant, null);
    }

    public BehavioralPromptSection(MindMapStore mindMapStore,
                                   @Nullable GutFeelingParticipant gutFeelingParticipant,
                                   @Nullable PromptRenderingConfig config) {
        this(mindMapStore, gutFeelingParticipant, config, null, null, null, HabitConfig.defaults());
    }

    public BehavioralPromptSection(MindMapStore mindMapStore,
                                   @Nullable GutFeelingParticipant gutFeelingParticipant,
                                   @Nullable PromptRenderingConfig config,
                                   @Nullable BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor,
                                   @Nullable BiFunction<String, String, Optional<ArousalContext>> arousalAccessor,
                                   @Nullable Supplier<Map<String, Set<String>>> competitionGroupAccessor,
                                   HabitConfig habitConfig) {
        this(mindMapStore, gutFeelingParticipant, config, classificationAccessor, arousalAccessor,
             competitionGroupAccessor, habitConfig, null);
    }

    public BehavioralPromptSection(MindMapStore mindMapStore,
                                   @Nullable GutFeelingParticipant gutFeelingParticipant,
                                   @Nullable PromptRenderingConfig config,
                                   @Nullable BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor,
                                   @Nullable BiFunction<String, String, Optional<ArousalContext>> arousalAccessor,
                                   @Nullable Supplier<Map<String, Set<String>>> competitionGroupAccessor,
                                   HabitConfig habitConfig,
                                   @Nullable BiFunction<String, String, io.casehub.neocortex.cognitive.index.HabitDefaults> habitDefaultsAccessor) {
        this(mindMapStore, gutFeelingParticipant, config, classificationAccessor, arousalAccessor,
             competitionGroupAccessor, habitConfig, habitDefaultsAccessor, null);
    }

    /**
     * As above, with {@code descriptions}: the plain-language description of a CAPS node id (the topology's
     * node descriptions), or null when it has none. Behaviour and situation ids are rendered through it; an
     * id with no description is rendered as words (underscores as spaces). Raw ids, and the attractor's
     * node name that joins two of them ({@code situation_selection-social_threat}), are never printed (A9).
     */
    public BehavioralPromptSection(MindMapStore mindMapStore,
                                   @Nullable GutFeelingParticipant gutFeelingParticipant,
                                   @Nullable PromptRenderingConfig config,
                                   @Nullable BiFunction<String, String, Optional<Map<String, Double>>> classificationAccessor,
                                   @Nullable BiFunction<String, String, Optional<ArousalContext>> arousalAccessor,
                                   @Nullable Supplier<Map<String, Set<String>>> competitionGroupAccessor,
                                   HabitConfig habitConfig,
                                   @Nullable BiFunction<String, String, io.casehub.neocortex.cognitive.index.HabitDefaults> habitDefaultsAccessor,
                                   java.util.function.@Nullable Function<String, @Nullable String> descriptions) {
        this.descriptions             = descriptions != null ? descriptions : id -> null;
        this.mindMapStore             = mindMapStore;
        this.gutFeelingParticipant    = gutFeelingParticipant;
        this.config                   = config;
        this.classificationAccessor   = classificationAccessor;
        this.arousalAccessor          = arousalAccessor;
        this.competitionGroupAccessor = competitionGroupAccessor;
        this.habitConfig              = habitConfig;
        this.habitDefaultsAccessor    = habitDefaultsAccessor;
    }


    private double minStrength()         {return config != null ? config.behavioralMinStrength() : 0.1;}

    private double deepRootedThreshold() {return config != null ? config.behavioralDeepRootedThreshold() : 0.7;}

    private double noticeableThreshold() {return config != null ? config.behavioralNoticeableThreshold() : 0.4;}

    private double trendDelta()          {return config != null ? config.behavioralTrendDelta() : 0.05;}

    private HabitConfig effectiveHabitConfig(String agentId, String tenantId) {
        if (habitDefaultsAccessor == null) {return habitConfig;}
        var overrides = habitDefaultsAccessor.apply(agentId, tenantId);
        return habitConfig.withOverrides(overrides);
    }


    private void renderHabitPath(CognitionRenderContext context, Map<String, Double> currentVector,
                                 List<MindMapNode> tendencyNodes, StringBuilder sb, Set<String> renderedCapsNodeIds) {
        HabitConfig effectiveConfig = effectiveHabitConfig(context.agentId(), context.tenantId());
        List<String> dominantInputs = new java.util.ArrayList<>();
        currentVector.entrySet().stream()
                     .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                     .forEach(e -> {
                         if (dominantInputs.isEmpty() || e.getValue() > 0.5) {
                             dominantInputs.add(e.getKey());
                         }
                     });
        if (dominantInputs.isEmpty()) {return;}

        ArousalContext arousal = arousalAccessor != null
                                 ? arousalAccessor.apply(context.agentId(), context.tenantId()).orElse(new ArousalContext(0, 0))
                                 : new ArousalContext(0, 0);

        List<MindMapNode> habitCandidates = new java.util.ArrayList<>();
        for (String dominantInput : dominantInputs) {
            habitCandidates.addAll(mindMapStore.search(
                                                       MindMapQuery.of(context.tenantId(), 100)
                                                                   .withType(SubgraphTypes.BEHAVIORAL)
                                                                   .withPropertyFilter("agent-id", context.agentId())
                                                                   .withPropertyFilter("dominant-input", dominantInput))
                                               .stream()
                                               .filter(n -> n.traits().contains("CapsGenerated"))
                                               .toList());
        }

        Map<String, Double>      reliabilities = new LinkedHashMap<>();
        Map<String, MindMapNode> bestByOutput  = new LinkedHashMap<>();

        for (MindMapNode node : habitCandidates) {
            String capsNodeId  = node.property("caps-node-id").orElse("");
            int    sourceCount = parseInt(node, "source-count");
            double strength    = parseDouble(node, "strength");
            String fingerprint = node.property(
                                             io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase.SITUATION_FINGERPRINT)
                                     .orElse(null);

            double contextOutcomeEma = node.property("context-outcome-ema")
                    .map(Double::parseDouble).orElse(1.0);
            double reliability = HabitReliabilityComputer.compute(
                    currentVector, fingerprint, sourceCount, strength, arousal, effectiveConfig, contextOutcomeEma);

            if (reliability >= effectiveConfig.pullBand()) {
                Double existing = reliabilities.get(capsNodeId);
                if (existing == null || reliability > existing) {
                    reliabilities.put(capsNodeId, reliability);
                    bestByOutput.put(capsNodeId, node);
                }
            }
        }

        Map<String, Set<String>> groups = competitionGroupAccessor != null
                                          ? competitionGroupAccessor.get() : Map.of();

        for (var entry : bestByOutput.entrySet()) {
            String capsNodeId  = entry.getKey();
            double reliability = reliabilities.get(capsNodeId);

            boolean capped = isCompetitionCapped(capsNodeId, groups, tendencyNodes);
            if (capped) {
                reliability = Math.min(reliability, effectiveConfig.automaticBand() - 0.01);
            }

            Optional<IntentionMatch> intention = findMatchingIntention(context, capsNodeId, dominantInputs, entry.getValue());
            if (intention.isPresent()) {
                if (!sb.isEmpty()) {sb.append(" ");}
                sb.append(renderIntentionOverride(capsNodeId, reliability, intention.get()));
                renderedCapsNodeIds.add(capsNodeId);
                continue;
            }

            if (!sb.isEmpty()) {sb.append(" ");}
            sb.append(renderHabitEntry(capsNodeId, reliability, capped, groups, tendencyNodes));
            renderedCapsNodeIds.add(capsNodeId);
        }
    }

    private boolean isCompetitionCapped(String capsNodeId, Map<String, Set<String>> groups,
                                        List<MindMapNode> tendencyNodes) {
        Set<String> rivals = groups.getOrDefault(capsNodeId, Set.of());
        if (rivals.isEmpty()) {return false;}
        for (MindMapNode tendency : tendencyNodes) {
            String tendencyCapsId = tendency.property("caps-node-id").orElse("");
            if (rivals.contains(tendencyCapsId)
                && "true".equals(tendency.property(
                                                 io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase.PROMPT_ELIGIBLE)
                                         .orElse(null))) {
                return true;
            }
        }
        return false;
    }

    private String renderHabitEntry(String capsNodeId, double reliability, boolean capped,
                                    Map<String, Set<String>> groups, List<MindMapNode> tendencyNodes) {
        String response = describe(capsNodeId);
        if (reliability >= habitConfig.automaticBand()) {
            return "Without thinking, you find yourself " + response
                   + " — this is automatic, a pattern from many similar moments.";
        }
        if (capped) {
            String winner = findCompetitionWinner(capsNodeId, groups, tendencyNodes);
            return "You feel a pull toward " + response
                   + ", though your stronger tendency is toward " + describe(winner) + ".";
        }
        return "You feel a familiar pull toward " + response + " — you've been here before.";
    }

    private String findCompetitionWinner(String capsNodeId, Map<String, Set<String>> groups,
                                         List<MindMapNode> tendencyNodes) {
        Set<String> rivals = groups.getOrDefault(capsNodeId, Set.of());
        return tendencyNodes.stream()
                            .filter(n -> rivals.contains(n.property("caps-node-id").orElse("")))
                            .filter(n -> "true".equals(n.property(
                                                                io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase.PROMPT_ELIGIBLE)
                                                        .orElse(null)))
                            .max(Comparator.comparingDouble(n -> parseDouble(n, "strength")))
                            .map(n -> n.property("caps-node-id").orElse(""))
                            .orElse("");
    }

    private static int parseInt(MindMapNode node, String property) {
        return node.property(property).map(Integer::parseInt).orElse(0);
    }


    @Override
    public @Nullable String render(CognitionRenderContext context) {
        var tendencyNodes = mindMapStore.search(
                                             // the owner is part of the query: the limit counts this agent's nodes only
                                             MindMapQuery.of(context.tenantId(), 100)
                                                         .withType(SubgraphTypes.BEHAVIORAL)
                                                         .withTraits(java.util.Set.of("CapsGenerated"))
                                                         .withPropertyFilter("agent-id", context.agentId()))
                                     .stream()
                                     .filter(n -> n.traits().contains("CapsGenerated"))
                                     .filter(n -> context.agentId().equals(n.property("agent-id").orElse(null)))
                                     .filter(n -> parseDouble(n, "strength") > minStrength())
                                     .filter(n -> !"false".equals(n.property(io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase.PROMPT_ELIGIBLE).orElse(null)))
                                     .sorted(Comparator.<MindMapNode, Integer>comparing(n -> {
                                                           String cat = n.property("category").orElse("");
                                                           return context.isDriveActivated(cat) ? 0 : 1;
                                                       })
                                                       .thenComparing(Comparator.comparingDouble(
                                                               (MindMapNode n) -> parseDouble(n, "strength")).reversed()))
                                     .toList();

        var sb = new StringBuilder();
        Set<String> renderedCapsNodeIds = new HashSet<>();

        if (habitConfig.enabled() && classificationAccessor != null) {
            classificationAccessor.apply(context.agentId(), context.tenantId())
                .ifPresent(currentVector -> renderHabitPath(context, currentVector, tendencyNodes, sb, renderedCapsNodeIds));
        }

        for (MindMapNode attractor : tendencyNodes) {
            String capsNodeId = attractor.property("caps-node-id").orElse("");
            if (renderedCapsNodeIds.contains(capsNodeId)) continue;
            if (!sb.isEmpty()) sb.append(" ");
            sb.append(renderAttractor(attractor));
        }

        if (gutFeelingParticipant != null) {
            gutFeelingParticipant.currentResult(context.agentId(), context.tenantId())
                                 .ifPresent(gut -> {
                                     if (!sb.isEmpty()) {sb.append(" ");}
                                     sb.append(renderGutFeeling(gut));
                                 });
        }

        return sb.isEmpty() ? null : sb.toString();
    }

    private String renderAttractor(MindMapNode node) {
        double  strength    = parseDouble(node, "strength");
        boolean oscillating = "oscillation".equals(node.property("convergence-type").orElse(null));

        String sourceContext = "";
        var    sourceNames   = node.property("source-names");
        if (sourceNames.isPresent() && !sourceNames.get().isBlank()) {
            sourceContext = " — rooted in " + sourceNames.get();
        }

        // The attractor is described by its CAPS output and the situation it formed in (its node name joins
        // the two ids and is not printed); no producer sets a separate personality label.
        String situation = situation(node);
        String attractorName = behaviour(node) + (situation != null ? " in moments of " + situation : "");

        if (oscillating) {
            return String.format(
                    "You feel a competing pull toward %s%s — this ambivalence is real and it is not settled.",
                    attractorName, sourceContext);
        }

        String label = strength > deepRootedThreshold() ? "deeply ingrained"
                                                        : strength > noticeableThreshold() ? "noticeable"
                                                                                           : "emerging";

        String trend       = "";
        var    previousOpt = node.property("previous-strength");
        if (previousOpt.isPresent()) {
            double previous = Double.parseDouble(previousOpt.get());
            if (strength > previous + trendDelta()) {
                trend = " that's been strengthening";
            } else if (strength < previous - trendDelta()) {trend = " but it's fading";}
        }

        return String.format("You have %s %s pull toward %s%s%s.",
                             label.startsWith("e") ? "an" : "a", label, attractorName, trend, sourceContext);
    }

    private static String renderGutFeeling(GutFeeling gut) {
        String feeling = switch (gut.valence()) {
            case APPROACH -> "you feel drawn to engage";
            case AVOID -> "you feel like pulling back";
            case CAUTIOUS -> "you feel a cautious wariness";
        };
        String resonance = gut.resonanceDescription() != null
                           ? "This situation resonates with " + gut.resonanceDescription() + " — "
                           : "Something about this situation — ";
        return resonance + feeling + " (transient, may not apply here).";
    }


    /** The plain-language description of a CAPS node id, or the id as words. */
    String describe(String id) {
        String d = null;
        try {
            d = descriptions.apply(id);
        } catch (RuntimeException ignored) {
            // a host description source that fails falls back to the id as words
        }
        if (d != null && !d.isBlank()) {return d.strip();}
        return id.replace('_', ' ');
    }

    /** The situation an attractor formed in, described, lower-cased at the start; null when none. */
    private @Nullable String situation(MindMapNode node) {
        String input = node.property("dominant-input").orElse("");
        if (input.isBlank()) {return null;}
        String d = describe(input);
        return d.isEmpty() ? null : Character.toLowerCase(d.charAt(0)) + d.substring(1);
    }

    /** What an attractor node is a tendency toward: its CAPS output described, or its name as words. */
    private String behaviour(MindMapNode node) {
        String capsId = node.property("caps-node-id").orElse("");
        if (capsId.isBlank()) {return node.name() == null ? "" : node.name().replace('_', ' ');}
        return describe(capsId);
    }

    private static double parseDouble(MindMapNode node, String property) {
        return node.property(property).map(Double::parseDouble).orElse(0.0);
    }

    private record IntentionMatch(String replacementBehavior, String sourceGoalId) {}

    private Optional<IntentionMatch> findMatchingIntention(
            CognitionRenderContext context, String capsNodeId,
            List<String> dominantInputs, MindMapNode behavioralNode) {
        var goals = mindMapStore.search(
                MindMapQuery.of(context.tenantId(), 50)
                            .withType(SubgraphTypes.GOAL)
                            .withPropertyFilter("intention-suppress", capsNodeId));

        for (MindMapNode goal : goals) {
            // An intention is the agent's own commitment (or one the host marked public for everyone):
            // another agent's goal, or one with no owner, never replaces this agent's behaviour.
            if (!io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(goal, context.agentId())) {continue;}
            if (!isActiveGoal(goal)) {continue;}
            String trigger = goal.property("intention-trigger").orElse(null);
            String replace = goal.property("intention-replace").orElse(null);
            if (trigger == null || replace == null || replace.isBlank()) {continue;}
            if (triggerMatches(trigger, dominantInputs)) {
                return Optional.of(new IntentionMatch(replace, goal.id()));
            }
        }

        var edges = mindMapStore.neighbors(behavioralNode.id(), "blocks", context.tenantId());
        for (var edge : edges) {
            if (!edge.targetNodeId().equals(behavioralNode.id())) {continue;}
            var sourceNode = mindMapStore.getNode(edge.sourceNodeId(), context.tenantId());
            if (sourceNode == null) {continue;}
            if (!SubgraphTypes.GOAL.equals(sourceNode.subgraphType())) {continue;}
            if (!io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(sourceNode, context.agentId())) {continue;}
            if (!isActiveGoal(sourceNode)) {continue;}
            String replace = sourceNode.name();
            if (replace == null || replace.isBlank()) {continue;}
            return Optional.of(new IntentionMatch(replace, sourceNode.id()));
        }

        return Optional.empty();
    }

    private static boolean isActiveGoal(MindMapNode goal) {
        String status = goal.property("status").orElse("active");
        return !status.equals("completed") && !status.equals("abandoned") && !status.equals("dormant");
    }

    private static boolean triggerMatches(String trigger, List<String> dominantInputs) {
        for (String part : trigger.split("\\|")) {
            if (dominantInputs.contains(part.trim())) {return true;}
        }
        return false;
    }

    private String renderIntentionOverride(String capsNodeId, double reliability, IntentionMatch match) {
        String response = describe(capsNodeId);
        if (reliability >= habitConfig.automaticBand()) {
            return "You feel a strong automatic pull toward " + response
                   + ", but you've committed to " + match.replacementBehavior() + " — it takes effort.";
        }
        return "You feel the pull toward " + response
               + ", but your commitment to " + match.replacementBehavior() + " kicks in.";
    }


}
