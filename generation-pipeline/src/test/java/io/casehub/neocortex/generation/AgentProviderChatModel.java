package io.casehub.neocortex.generation;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentProvider;
import io.casehub.platform.agent.AgentSessionConfig;

import java.time.Duration;
import java.util.stream.Collectors;

/**
 * Adapts an {@link AgentProvider} (for example the Vertex-backed ClaudeAgentProvider used by the
 * llm-eval tests) to the {@link ChatModel} that the extraction code takes since the ChatModel
 * migration.
 */
public final class AgentProviderChatModel implements ChatModel {

    private final AgentProvider provider;

    public AgentProviderChatModel(AgentProvider provider) {
        this.provider = provider;
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        String system = request.messages().stream()
                .filter(m -> m instanceof SystemMessage)
                .map(m -> ((SystemMessage) m).text())
                .collect(Collectors.joining("\n"));
        String user = request.messages().stream()
                .filter(m -> m instanceof UserMessage)
                .map(m -> ((UserMessage) m).singleText())
                .collect(Collectors.joining("\n"));
        String text = provider.invoke(AgentSessionConfig.of(system, user))
                .collect().asList()
                .await().atMost(Duration.ofMinutes(2))
                .stream()
                .filter(AgentEvent.TextDelta.class::isInstance)
                .map(e -> ((AgentEvent.TextDelta) e).text())
                .collect(Collectors.joining());
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).build();
    }
}
