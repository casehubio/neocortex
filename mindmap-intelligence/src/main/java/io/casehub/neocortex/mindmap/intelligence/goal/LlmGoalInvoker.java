package io.casehub.neocortex.mindmap.intelligence.goal;

import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.session.ParallelLlmExecutor;
import io.casehub.platform.agent.session.SessionPipeline;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/** One blocking LLM call through a {@link SessionPipeline}; null on any failure. */
final class LlmGoalInvoker {

    private static final Logger LOG = Logger.getLogger(LlmGoalInvoker.class.getName());

    private LlmGoalInvoker() {}

    static String invoke(SessionPipeline pipeline, String sessionKey, String systemPrompt, String userPrompt) {
        if (pipeline == null) {return null;}
        AtomicReference<String> out = new AtomicReference<>();
        try {
            ParallelLlmExecutor.execute(pipeline, "consolidation", 1, systemPrompt, sessionKey, List.of(session -> {
                try {
                    var buf = new StringBuilder();
                    session.query(userPrompt).subscribe().asStream()
                           .filter(e -> e instanceof AgentEvent.TextDelta)
                           .map(e -> ((AgentEvent.TextDelta) e).text())
                           .forEach(buf::append);
                    out.set(buf.toString());
                } catch (Exception e) {
                    LOG.log(Level.WARNING, sessionKey + " LLM call failed", e);
                }
            }));
        } catch (Exception e) {
            LOG.log(Level.WARNING, sessionKey + " execution failed", e);
            return null;
        }
        return out.get();
    }

    /** The outermost JSON object in {@code text} (models sometimes wrap it in prose or fences). */
    static String jsonObject(String text) {
        if (text == null) {return null;}
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        return start >= 0 && end > start ? text.substring(start, end + 1) : null;
    }
}
