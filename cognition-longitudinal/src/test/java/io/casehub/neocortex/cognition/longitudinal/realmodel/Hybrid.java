package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.appraisal.AppraisalContext;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.longitudinal.ScriptedModel;
import io.casehub.neocortex.cognitive.tck.RealModel;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionInit;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Test-only wiring that lets the REAL {@code LlmAppraisalStrategy} (its own prompt, its own parser, unchanged)
 * talk to a real model while every other model call of the pipeline stays scripted.
 *
 * <p>{@link #install} replaces the {@link ScriptedModel}'s session pipeline (before the {@code LongRunPipeline}
 * is built from it) with one that routes each session by its system prompt: the appraisal system prompt
 * ("You are a character's subconscious") goes to the {@code appraiser} (normally {@link RealModel#call});
 * everything else (regulation, coping, BDI extraction, ...) goes to the scripted model exactly as before.
 * The narrowest interface the strategy takes is {@code SessionPipeline}; it is built with
 * {@code StubPipelines.create}, the same factory the scripted model uses.
 *
 * <p>{@link Tap} wraps the participant's strategy to record the context it was given and the strategy's own
 * result (before prospect emotions, habituation and the reactivity gain), and optionally hides personality
 * from the strategy's prompt (disposition axes, facets, appraisal weights) without touching what the
 * participant applies mechanically.
 */
public final class Hybrid {

    private Hybrid() {}

    public static final String APPRAISAL_MARKER = "You are a character's subconscious";

    /** Every appraisal exchange seen by one hybrid pipeline. */
    public record Exchange(String user, String reply) {}

    /** The hybrid session pipeline; {@code appraiser} gets (system, user) and returns the reply text or null. */
    public static List<Exchange> install(ScriptedModel model, BiFunction<String, String, String> appraiser) {
        var exchanges = Collections.synchronizedList(new ArrayList<Exchange>());
        Method scripted;
        try {
            scripted = ScriptedModel.class.getDeclaredMethod("session", AgentSessionInit.class);
            scripted.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
        var pipeline = StubPipelines.create(init -> {
            String system = init.systemPrompt() != null ? init.systemPrompt() : "";
            if (system.startsWith(APPRAISAL_MARKER)) {
                return new AgentSession() {
                    @Override public Multi<AgentEvent> query(String prompt) {
                        return Multi.createFrom().<AgentEvent>emitter(em -> {
                            String reply = appraiser.apply(system, prompt);
                            exchanges.add(new Exchange(prompt, reply));
                            if (reply != null) {em.emit(new AgentEvent.TextDelta(reply));}
                            em.complete();
                        });
                    }

                    @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

                    @Override public void close(Duration timeout) {}
                };
            }
            try {
                return (AgentSession) scripted.invoke(model, init);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        setField(model, "pipeline", pipeline);
        return exchanges;
    }

    /** The real model with a fixed trial salt. */
    public static BiFunction<String, String, String> real(String salt) {
        return (system, user) -> RealModel.shared().call(system, user, salt);
    }

    /** Records each appraisal context and the strategy's raw result; optionally blanks personality in the prompt. */
    public static final class Tap implements AppraisalStrategy {
        public record Entry(AppraisalContext context, AppraisalResult raw) {}

        private final AppraisalStrategy delegate;
        private final boolean hidePersonality;
        public final List<Entry> entries = Collections.synchronizedList(new ArrayList<>());

        Tap(AppraisalStrategy delegate, boolean hidePersonality) {
            this.delegate = delegate;
            this.hidePersonality = hidePersonality;
        }

        @Override
        public AppraisalResult appraise(AppraisalContext c) {
            var sent = hidePersonality
                       ? new AppraisalContext(c.agentId(), c.situation(), c.drives(), null, c.habituationConfig(),
                                              c.habituation(), c.currentMood(), null, c.targetSchema(), null,
                                              c.situationalMode(), c.interactionContext(), c.standingContext(),
                                              c.partnerStanding())
                       : c;
            var r = delegate.appraise(sent);
            entries.add(new Entry(c, r));
            return r;
        }

        @Override
        public boolean readsRelationship(AppraisalContext context) {
            return delegate.readsRelationship(context);
        }

        public Entry last() {return entries.isEmpty() ? null : entries.get(entries.size() - 1);}
    }

    public static Tap tap(AppraisalTickParticipant participant, boolean hidePersonality) {
        var current = (AppraisalStrategy) getField(participant, "appraisalStrategy");
        var tap = new Tap(current, hidePersonality);
        setField(participant, "appraisalStrategy", tap);
        return tap;
    }

    static Object getField(Object target, String name) {
        try {
            Field f = findField(target.getClass(), name);
            f.setAccessible(true);
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void setField(Object target, String name, Object value) {
        try {
            Field f = findField(target.getClass(), name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field findField(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                return k.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // superclass
            }
        }
        throw new IllegalArgumentException("no field " + name + " on " + c);
    }
}
