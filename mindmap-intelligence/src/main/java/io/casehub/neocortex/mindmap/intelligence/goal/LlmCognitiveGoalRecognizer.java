package io.casehub.neocortex.mindmap.intelligence.goal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.mindmap.CognitiveGoalRecognizer;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.RecognizedGoal;
import io.casehub.platform.agent.session.SessionPipeline;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Recognises goals that experiences express or imply (goal recognition from behaviour and
 * statements; Schank &amp; Abelson 1977, plan and goal understanding) with one LLM call over the
 * batch of experience text the {@code GoalRecognitionPhase} collects.
 *
 * <p>Displaces the mindmap module's no-op default when mindmap-intelligence is on the classpath
 * (opt out with {@code casehub.mindmap.goals.llm.enabled=false}). Without a {@link SessionPipeline},
 * either as a bean or forwarded by the consolidation scheduler, it recognises nothing, exactly like
 * the no-op. Any LLM or parse failure yields an empty list.
 */
@ApplicationScoped
@IfBuildProperty(name = "casehub.mindmap.goals.llm.enabled", stringValue = "true", enableIfMissing = true)
public class LlmCognitiveGoalRecognizer implements CognitiveGoalRecognizer, SessionPipelineAware {

    private static final Logger LOG = Logger.getLogger(LlmCognitiveGoalRecognizer.class.getName());
    private static final ObjectMapper JSON = new ObjectMapper();
    static final Set<String> HORIZONS = Set.of("immediate", "short", "medium", "long", "aspirational");

    static final Set<String> CONTENT_DOMAINS = io.casehub.neocortex.mindmap.GoalVocabulary.CONTENT_DOMAINS;
    static final Set<String> MOTIVATION_ORIGINS = io.casehub.neocortex.mindmap.GoalVocabulary.MOTIVATION_ORIGINS;
    static final Set<String> STATUSES = Set.of("active", "blocked", "completed", "abandoned", "dormant");

    static final String SYSTEM_PROMPT = """
        Identify goals that the text states or clearly implies the speaker holds.
        Existing goals are listed; do not repeat them.

        Respond with JSON only:
        {"goals": [{"description": "short goal phrase", "origin": "explicit|implicit", \
        "horizon": "immediate|short|medium|long|aspirational", "confidence": 0.0, \
        "content_domain": "mastery-and-competence|social-relating|health|family|morality-and-virtue|religion-and-spirituality|self-actualisation|avoidance|financial-and-occupational", \
        "content_subdomain": "optional finer classification", \
        "motivation_origin": "intrinsic|identified|introjected|external", \
        "status": "active|blocked|completed|abandoned|dormant"}]}""";

    private volatile SessionPipeline sessionPipeline;

    @Inject
    public LlmCognitiveGoalRecognizer(Instance<SessionPipeline> sessionPipeline) {
        this.sessionPipeline = sessionPipeline != null && sessionPipeline.isResolvable() ? sessionPipeline.get() : null;
    }

    public LlmCognitiveGoalRecognizer(SessionPipeline sessionPipeline) {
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
    public List<RecognizedGoal> recognize(String conversationText, List<MindMapNode> existingGoals, String tenantId) {
        if (conversationText == null || conversationText.isBlank() || !available()) {return List.of();}
        String response = invoke(SYSTEM_PROMPT, userPrompt(conversationText, existingGoals));
        return parse(response);
    }

    /** One LLM call; overridable so tests can supply a canned response. */
    protected String invoke(String systemPrompt, String userPrompt) {
        return LlmGoalInvoker.invoke(sessionPipeline, "goal-recognition", systemPrompt, userPrompt);
    }

    static String userPrompt(String text, List<MindMapNode> existingGoals) {
        var sb = new StringBuilder();
        if (existingGoals != null && !existingGoals.isEmpty()) {
            sb.append("Existing goals:\n");
            for (MindMapNode g : existingGoals) {
                sb.append("- ").append(g.property("description").orElse(g.name())).append('\n');
            }
            sb.append('\n');
        }
        sb.append("Text:\n").append(text);
        return sb.toString();
    }

    /** Parses the response; malformed entries are skipped and a malformed document gives an empty list. */
    static List<RecognizedGoal> parse(String response) {
        String json = LlmGoalInvoker.jsonObject(response);
        if (json == null) {return List.of();}
        try {
            JsonNode goals = JSON.readTree(json).get("goals");
            if (goals == null || !goals.isArray()) {return List.of();}
            List<RecognizedGoal> result = new ArrayList<>();
            for (JsonNode g : goals) {
                String description = text(g, "description");
                if (description == null) {continue;}
                String origin = text(g, "origin");
                String horizon = text(g, "horizon");
                if (horizon != null) {horizon = horizon.toLowerCase();}
                double confidence = g.path("confidence").isNumber() ? g.get("confidence").asDouble() : 0.5;
                String contentDomain = text(g, "content_domain");
                if (contentDomain != null) {contentDomain = contentDomain.toLowerCase();}
                String contentSubdomain = text(g, "content_subdomain");
                if (contentSubdomain != null) {contentSubdomain = contentSubdomain.toLowerCase();}
                String motivOrigin = text(g, "motivation_origin");
                if (motivOrigin != null) {motivOrigin = motivOrigin.toLowerCase();}
                String status = text(g, "status");
                if (status != null) {status = status.toLowerCase();}
                result.add(new RecognizedGoal(description,
                        origin != null ? origin.toLowerCase() : "implicit",
                        horizon != null && HORIZONS.contains(horizon) ? horizon : null,
                        Math.max(0.0, Math.min(1.0, confidence)),
                        contentDomain != null && CONTENT_DOMAINS.contains(contentDomain) ? contentDomain : null,
                        contentSubdomain,
                        motivOrigin != null && MOTIVATION_ORIGINS.contains(motivOrigin) ? motivOrigin : null,
                        status != null && STATUSES.contains(status) ? status : null));
            }
            return List.copyOf(result);
        } catch (Exception e) {
            LOG.log(Level.FINE, "Goal recognition response was not valid JSON", e);
            return List.of();
        }
    }

    static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || !v.isTextual()) {return null;}
        String s = v.asText().strip();
        return s.isEmpty() ? null : s;
    }
}
