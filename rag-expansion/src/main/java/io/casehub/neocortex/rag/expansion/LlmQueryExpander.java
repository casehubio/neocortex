package io.casehub.neocortex.rag.expansion;

import io.casehub.neocortex.rag.QueryExpander;
import io.casehub.neocortex.rag.RetrievalQuery;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@ApplicationScoped
@IfBuildProperty(name = "casehub.rag.expansion.mode", stringValue = "llm")
public class LlmQueryExpander implements QueryExpander {

    private static final Duration TIMEOUT = Duration.ofMinutes(1);

    static final String DEFAULT_SYSTEM_PROMPT =
            "You are a document author. Write a short passage (3-5 sentences) "
            + "that would directly answer the user's question. Write as if the passage "
            + "comes from an authoritative document. Do not include the question itself.";

    private final dev.langchain4j.model.chat.ChatModel chatModel;
    private final ExpansionConfig                      config;

    @Inject
    public LlmQueryExpander(dev.langchain4j.model.chat.ChatModel chatModel, ExpansionConfig config) {
        this.chatModel = chatModel;
        this.config    = config;
    }

    @Override
    public List<RetrievalQuery> expand(final RetrievalQuery query) {
        final int n = config.hypotheticalCount();
        final String systemPrompt = config.promptTemplate()
                                          .map(t -> t.contains("%s") ? t.formatted("the user's question") : t)
                                          .orElse(DEFAULT_SYSTEM_PROMPT);

        if (n == 1) {
            String hypothetical = callLlm(systemPrompt, query.text());
            return List.of(query.withExpansion(hypothetical));
        }

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<RetrievalQuery>> futures = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                futures.add(executor.submit(() -> {
                    String hypothetical = callLlm(systemPrompt, query.text());
                    return query.withExpansion(hypothetical);
                }));
            }
            List<RetrievalQuery> expansions = new ArrayList<>(n);
            for (var future : futures) {
                expansions.add(future.get());
            }
            return expansions;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException re) {
                throw re;
            }
            throw new RuntimeException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    private String callLlm(String systemPrompt, String userPrompt) {
        var messages = new java.util.ArrayList<dev.langchain4j.data.message.ChatMessage>();
        messages.add(dev.langchain4j.data.message.SystemMessage.from(systemPrompt));
        messages.add(dev.langchain4j.data.message.UserMessage.from(userPrompt));
        var response = chatModel.chat(dev.langchain4j.model.chat.request.ChatRequest.builder()
                                                                                    .messages(messages).build());
        return response.aiMessage().text();
    }
}
