package io.casehub.neocortex.mindmap.intelligence.goal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.mindmap.CognitiveGoalDecomposer;
import io.casehub.neocortex.mindmap.GoalDecompositionResult;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.platform.agent.session.SessionPipeline;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Decomposes a goal into sub-goals and their dependencies (hierarchical goal structure; Carver
 * &amp; Scheier 1998, means-ends analysis Newell &amp; Simon 1972) with one LLM call.
 *
 * <p>Displaces the mindmap module's no-op default when mindmap-intelligence is on the classpath
 * (opt out with {@code casehub.mindmap.goals.llm.enabled=false}). Without a {@link SessionPipeline}
 * it returns {@link GoalDecompositionResult#EMPTY}, exactly like the no-op; so does any LLM or parse
 * failure. Relationships are kept only between the goal and its sub-goals and only with the goal
 * vocabulary's edge types.
 */
@ApplicationScoped
@IfBuildProperty(name = "casehub.mindmap.goals.llm.enabled", stringValue = "true", enableIfMissing = true)
public class LlmCognitiveGoalDecomposer implements CognitiveGoalDecomposer, SessionPipelineAware {

    private static final Logger LOG = Logger.getLogger(LlmCognitiveGoalDecomposer.class.getName());
    private static final ObjectMapper JSON = new ObjectMapper();
    static final Set<String> EDGE_TYPES = Set.of("enables", "blocks", "requires", "contributes-to", "decomposes-into");

    static final String SYSTEM_PROMPT = """
        Break the goal into the sub-goals needed to reach it, and state how they relate.
        Use "goal" to refer to the goal itself in relationships.

        Respond with JSON only:
        {"subGoals": [{"description": "short sub-goal phrase", \
        "horizon": "immediate|short|medium|long|aspirational"}], \
        "relationships": [{"source": "description or goal", "target": "description or goal", \
        "type": "decomposes-into|enables|blocks|requires|contributes-to"}]}""";

    private volatile SessionPipeline sessionPipeline;

    @Inject
    public LlmCognitiveGoalDecomposer(Instance<SessionPipeline> sessionPipeline) {
        this.sessionPipeline = sessionPipeline != null && sessionPipeline.isResolvable() ? sessionPipeline.get() : null;
    }

    public LlmCognitiveGoalDecomposer(SessionPipeline sessionPipeline) {
        this.sessionPipeline = sessionPipeline;
    }

    @Override
    public void setSessionPipeline(SessionPipeline pipeline) {
        if (pipeline != null) {this.sessionPipeline = pipeline;}
    }

    protected boolean available() {
        return sessionPipeline != null;
    }

    @Override
    public GoalDecompositionResult decompose(String goalDescription, List<MindMapNode> contextNodes, String tenantId) {
        if (goalDescription == null || goalDescription.isBlank() || !available()) {return GoalDecompositionResult.EMPTY;}
        return parse(invoke(SYSTEM_PROMPT, userPrompt(goalDescription, contextNodes)), goalDescription);
    }

    /** One LLM call; overridable so tests can supply a canned response. */
    protected String invoke(String systemPrompt, String userPrompt) {
        return LlmGoalInvoker.invoke(sessionPipeline, "goal-decomposition", systemPrompt, userPrompt);
    }

    static String userPrompt(String goal, List<MindMapNode> contextNodes) {
        var sb = new StringBuilder("Goal: ").append(goal).append('\n');
        if (contextNodes != null && !contextNodes.isEmpty()) {
            sb.append("\nOther goals:\n");
            for (MindMapNode n : contextNodes) {
                sb.append("- ").append(n.property("description").orElse(n.name())).append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * Parses the response. "goal" in a relationship stands for {@code goalDescription}, which is
     * how {@code GoalResolutionPhase} names the parent; relationships naming anything else are dropped.
     */
    static GoalDecompositionResult parse(String response, String goalDescription) {
        String json = LlmGoalInvoker.jsonObject(response);
        if (json == null) {return GoalDecompositionResult.EMPTY;}
        try {
            JsonNode root = JSON.readTree(json);
            Map<String, GoalDecompositionResult.SubGoal> subGoals = new LinkedHashMap<>();
            JsonNode subs = root.get("subGoals");
            if (subs != null && subs.isArray()) {
                for (JsonNode s : subs) {
                    String d = LlmCognitiveGoalRecognizer.text(s, "description");
                    if (d == null || d.equalsIgnoreCase(goalDescription) || subGoals.containsKey(d)) {continue;}
                    String h = LlmCognitiveGoalRecognizer.text(s, "horizon");
                    if (h != null) {h = h.toLowerCase();}
                    subGoals.put(d, new GoalDecompositionResult.SubGoal(d,
                            h != null && LlmCognitiveGoalRecognizer.HORIZONS.contains(h) ? h : null, Map.of()));
                }
            }
            if (subGoals.isEmpty()) {return GoalDecompositionResult.EMPTY;}

            Set<String> known = new HashSet<>(subGoals.keySet());
            known.add(goalDescription);
            List<GoalDecompositionResult.GoalRelationship> rels = new ArrayList<>();
            JsonNode relNodes = root.get("relationships");
            if (relNodes != null && relNodes.isArray()) {
                for (JsonNode r : relNodes) {
                    String src = resolve(LlmCognitiveGoalRecognizer.text(r, "source"), goalDescription);
                    String tgt = resolve(LlmCognitiveGoalRecognizer.text(r, "target"), goalDescription);
                    String type = LlmCognitiveGoalRecognizer.text(r, "type");
                    if (src == null || tgt == null || type == null || src.equals(tgt)) {continue;}
                    type = type.toLowerCase();
                    if (!EDGE_TYPES.contains(type) || !known.contains(src) || !known.contains(tgt)) {continue;}
                    rels.add(new GoalDecompositionResult.GoalRelationship(src, tgt, type));
                }
            }
            // Every sub-goal hangs under the goal even if the model omitted that edge.
            for (String d : subGoals.keySet()) {
                boolean linked = rels.stream().anyMatch(rel -> rel.edgeType().equals("decomposes-into")
                        && rel.sourceDescription().equals(goalDescription) && rel.targetDescription().equals(d));
                if (!linked) {
                    rels.add(new GoalDecompositionResult.GoalRelationship(goalDescription, d, "decomposes-into"));
                }
            }
            return new GoalDecompositionResult(List.copyOf(subGoals.values()), rels);
        } catch (Exception e) {
            LOG.log(Level.FINE, "Goal decomposition response was not valid JSON", e);
            return GoalDecompositionResult.EMPTY;
        }
    }

    private static String resolve(String name, String goalDescription) {
        if (name == null) {return null;}
        return name.equalsIgnoreCase("goal") || name.equalsIgnoreCase(goalDescription) ? goalDescription : name;
    }
}
