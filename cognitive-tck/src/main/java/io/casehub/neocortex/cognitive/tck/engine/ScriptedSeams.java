package io.casehub.neocortex.cognitive.tck.engine;

import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.SessionPipeline;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;

import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * What stands in for a language model at the engine's own model seams (appraisal, regulation, coping, goal
 * forming, the rest) while the kit builds an emergent prompt. No model is called. Each call is routed by its
 * system prompt and given a fixed reply that adds nothing of its own: an appraisal that finds the situation of
 * little relevance and gives no narrative, no goals formed, no beliefs. So the prompt the engine then builds
 * shows what the engine holds and computes by itself. A run records these seams as "scripted" ({@code Roles}).
 *
 * <p>The replies are those of the scripted host the first emergent runs were made on (protocol section 32,
 * choices C2 and C3): the prompts are the same text, so their results stand.
 */
public final class ScriptedSeams {

    /** The appraisal of any situation: little relevance, neutral, no narrative. An engineering choice of the stand-in, not a claim about minds. */
    static final String APPRAISAL = "{\"narrative\":\"\",\"dimensions\":{\"relevance\":0.100,\"conduciveness\":0.000,"
                                    + "\"controllability\":0.500,\"novelty\":0.100,\"urgency\":0.000,\"internal-standards\":1.000,"
                                    + "\"external-standards\":1.000,\"self-agency\":0.000,\"other-agency\":0.000}}";

    private final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();
    private final SessionPipeline pipeline = StubPipelines.create(this::session);

    public SessionPipeline pipeline() {return pipeline;}

    /** How many calls each seam received, by seam. */
    public Map<String, Integer> calls() {
        var out = new TreeMap<String, Integer>();
        calls.forEach((k, v) -> out.put(k, v.get()));
        return out;
    }

    private AgentSession session(AgentSessionInit init) {
        String seam = seam(init.systemPrompt() != null ? init.systemPrompt() : "");
        return new AgentSession() {
            @Override public Multi<AgentEvent> query(String prompt) {
                calls.computeIfAbsent(seam, k -> new AtomicInteger()).incrementAndGet();
                return Multi.createFrom().item(new AgentEvent.TextDelta(reply(seam, prompt)));
            }

            @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

            @Override public void close(Duration timeout) {}
        };
    }

    private static String seam(String system) {
        if (system.contains("goal formation process")) {return "goal-formation";}
        if (system.contains("subconscious")) {return "appraisal";}
        if (system.contains("emotion regulation system")) {return "regulation";}
        if (system.contains("coping system")) {return "coping";}
        if (system.contains("Extract mental state signals")) {return "bdi";}
        return "other";
    }

    private static String reply(String seam, String prompt) {
        return switch (seam) {
            case "appraisal" -> APPRAISAL;
            case "goal-formation" -> "[]";
            case "bdi" -> "{\"beliefs\":[],\"desires\":[],\"intentions\":[]}";
            // Neither is reached by the kit's scripts (nothing is appraised as needing regulation or coping).
            case "regulation", "coping" -> throw new IllegalStateException("the scripted stand-in has no reply for the " + seam + " seam: " + prompt);
            default -> "{}";
        };
    }
}
