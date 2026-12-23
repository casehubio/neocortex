package io.casehub.neocortex.rag.augmentation;

import io.casehub.neocortex.rag.DocumentQueryAugmenter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

@ApplicationScoped
public class AgentQueryAugmenter implements DocumentQueryAugmenter {

    private static final Logger LOG                = Logger.getLogger(AgentQueryAugmenter.class.getName());
    private static final int    MIN_CONTENT_LENGTH = 50;

    private static final String SYSTEM_PROMPT = """
                                                You are a search query generator. Given a document title and body,
                                                generate 3-5 search queries that someone might type when looking for
                                                this document. Return ONLY the queries, one per line, no numbering,
                                                no explanations.""";

    private final Instance<dev.langchain4j.model.chat.ChatModel> chatModelInstance;

    public AgentQueryAugmenter(Instance<dev.langchain4j.model.chat.ChatModel> chatModelInstance) {
        this.chatModelInstance = chatModelInstance;
    }

    @Override
    public Optional<List<String>> generateQueries(String title, String body, String path) {
        if (chatModelInstance.isUnsatisfied()) {return Optional.empty();}

        String content = (title != null ? title : "") + "\n" + (body != null ? body : "");
        if (content.trim().length() < MIN_CONTENT_LENGTH) {return Optional.empty();}

        String userPrompt = "Title: " + (title != null ? title : "(untitled)") + "\n\nBody:\n" +
                            (body != null ? body.substring(0, Math.min(body.length(), 2000)) : "");

        try {
            var chatModel = chatModelInstance.get();
            var messages  = new java.util.ArrayList<dev.langchain4j.data.message.ChatMessage>();
            messages.add(dev.langchain4j.data.message.SystemMessage.from(SYSTEM_PROMPT));
            messages.add(dev.langchain4j.data.message.UserMessage.from(userPrompt));
            var response = chatModel.chat(dev.langchain4j.model.chat.request.ChatRequest.builder()
                                                                                        .messages(messages).build());
            String text = response.aiMessage().text();

            if (text == null || text.isBlank()) {return Optional.of(List.of());}

            List<String> queries = Arrays.stream(text.split("\n"))
                                         .map(String::trim)
                                         .filter(line -> !line.isEmpty())
                                         .filter(line -> !line.matches("^\\d+\\..*"))
                                         .toList();

            return Optional.of(queries);
        } catch (Exception e) {
            LOG.warning("Query generation failed: " + e.getMessage());
            return Optional.of(List.of());
        }
    }
}
