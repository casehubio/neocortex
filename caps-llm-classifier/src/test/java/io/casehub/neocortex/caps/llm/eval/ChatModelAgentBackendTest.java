package io.casehub.neocortex.caps.llm.eval;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionConfig;
import io.casehub.platform.agent.AgentSessionInit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The evals' backend, against a scripted model: no model is called. */
class ChatModelAgentBackendTest {

    /** Answers "reply 1", "reply 2", ... and fails when asked to "fail". */
    private static final class ScriptedModel implements ChatModel {
        final List<ChatRequest> requests = new ArrayList<>();

        @Override
        public ChatResponse chat(ChatRequest request) {
            requests.add(request);
            if (request.messages().getLast() instanceof UserMessage u && u.singleText().equals("fail")) {
                throw new IllegalStateException("scripted failure");
            }
            return ChatResponse.builder().aiMessage(AiMessage.from("reply " + requests.size())).build();
        }
    }

    private final ScriptedModel         model   = new ScriptedModel();
    private final ChatModelAgentBackend backend = new ChatModelAgentBackend(model, name -> "full-" + name);

    private static String ask(AgentSession session, String prompt) {
        return session.query(prompt).subscribe().asStream()
                      .filter(AgentEvent.TextDelta.class::isInstance)
                      .map(e -> ((AgentEvent.TextDelta) e).text())
                      .collect(Collectors.joining());
    }

    private static List<String> texts(ChatRequest request) {
        return request.messages().stream().map(ChatModelAgentBackendTest::text).toList();
    }

    private static String text(ChatMessage message) {
        return switch (message) {
            case SystemMessage s -> "system:" + s.text();
            case UserMessage u -> "user:" + u.singleText();
            case AiMessage a -> "ai:" + a.text();
            default -> message.toString();
        };
    }

    @Test
    void aSessionRemembersItsTurnsUntilCleared() {
        var session = backend.openSession(AgentSessionInit.of("be brief"));
        assertThat(ask(session, "one")).isEqualTo("reply 1");
        assertThat(ask(session, "two")).isEqualTo("reply 2");
        assertThat(texts(model.requests.get(1)))
                .containsExactly("system:be brief", "user:one", "ai:reply 1", "user:two");

        session.clear();
        ask(session, "three");
        assertThat(texts(model.requests.get(2))).containsExactly("system:be brief", "user:three");
    }

    @Test
    void sessionsDoNotShareTurns() {
        ask(backend.openSession(AgentSessionInit.of("a")), "one");
        ask(backend.openSession(AgentSessionInit.of("b")), "two");
        assertThat(texts(model.requests.get(1))).containsExactly("system:b", "user:two");
    }

    @Test
    void aFailedTurnReachesTheCallerAndIsNotRemembered() {
        var session = backend.openSession(AgentSessionInit.of("be brief"));
        assertThatThrownBy(() -> ask(session, "fail")).hasStackTraceContaining("scripted failure");
        ask(session, "after");
        assertThat(texts(model.requests.get(1))).containsExactly("system:be brief", "user:after");
    }

    @Test
    void nothingIsSentUntilSubscribed() {
        backend.invoke(AgentSessionConfig.of("s", "u"));
        assertThat(model.requests).isEmpty();
    }

    @Test
    void theAskedForModelNameIsTranslatedAndAnAbsentOneIsLeftToTheModel() {
        ask(backend.openSession(AgentSessionInit.of("s", "small")), "one");
        ask(backend.openSession(AgentSessionInit.of("s")), "two");
        assertThat(model.requests.get(0).parameters().modelName()).isEqualTo("full-small");
        assertThat(model.requests.get(1).parameters().modelName()).isNull();
    }
}
