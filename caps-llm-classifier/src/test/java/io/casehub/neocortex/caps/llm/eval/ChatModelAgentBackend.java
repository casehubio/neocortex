package io.casehub.neocortex.caps.llm.eval;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import io.casehub.platform.agent.AgentBackend;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionConfig;
import io.casehub.platform.agent.AgentSessionInit;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * An {@link AgentBackend} over a LangChain4j {@link ChatModel}, for the evals that go through a
 * {@code SessionPipeline}. Platform no longer has a Claude {@code AgentBackend} of its own.
 *
 * <p>A session keeps its turns, as a real one does; {@link AgentSession#clear()} forgets them. Nothing is sent
 * until the returned {@link Multi} is subscribed to. A turn that fails is not kept.
 */
final class ChatModelAgentBackend implements AgentBackend {

    static final String KEY = "claude";

    private final ChatModel             model;
    private final UnaryOperator<String> modelNames;

    /** @param modelNames turns the model name a caller asks for into the one the provider knows */
    ChatModelAgentBackend(ChatModel model, UnaryOperator<String> modelNames) {
        this.model      = model;
        this.modelNames = modelNames;
    }

    @Override
    public String key() {return KEY;}

    @Override
    public Multi<AgentEvent> invoke(AgentSessionConfig config) {
        return new Session(config.systemPrompt(), config.model()).query(config.userPrompt());
    }

    @Override
    public AgentSession openSession(AgentSessionInit init) {
        return new Session(init.systemPrompt(), init.model());
    }

    private final class Session implements AgentSession {

        private final String            systemPrompt;
        private final String            modelName;
        private final List<ChatMessage> turns = new ArrayList<>();

        Session(String systemPrompt, String modelName) {
            this.systemPrompt = systemPrompt;
            this.modelName    = modelName;
        }

        @Override
        public Multi<AgentEvent> query(String prompt) {
            return Multi.createFrom().deferred(() -> Multi.createFrom().iterable(ask(prompt)));
        }

        private synchronized List<AgentEvent> ask(String prompt) {
            var user     = UserMessage.from(prompt);
            var messages = new ArrayList<ChatMessage>();
            if (!systemPrompt.isBlank()) {messages.add(SystemMessage.from(systemPrompt));}
            messages.addAll(turns);
            messages.add(user);

            var request = ChatRequest.builder().messages(messages);
            if (modelName != null) {request.modelName(modelNames.apply(modelName));}
            long started  = System.nanoTime();
            var  response = model.chat(request.build());
            long millis   = Duration.ofNanos(System.nanoTime() - started).toMillis();

            String text = response.aiMessage().text() == null ? "" : response.aiMessage().text();
            if (!text.isBlank()) {
                turns.add(user);
                turns.add(AiMessage.from(text));
            }
            var usage  = response.tokenUsage();
            int input  = usage == null || usage.inputTokenCount() == null ? 0 : usage.inputTokenCount();
            int output = usage == null || usage.outputTokenCount() == null ? 0 : usage.outputTokenCount();
            return List.of(new AgentEvent.TextDelta(text),
                           new AgentEvent.InvocationComplete(input, output, 0, 0, 0, null, millis, millis,
                                                             null, 1, false, KEY, "default"));
        }

        @Override
        public synchronized void clear() {turns.clear();}

        @Override
        public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

        @Override
        public void close(Duration maxWait) {}
    }
}
