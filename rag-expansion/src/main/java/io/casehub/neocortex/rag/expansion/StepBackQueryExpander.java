package io.casehub.neocortex.rag.expansion;

import io.casehub.neocortex.rag.QueryExpander;
import io.casehub.neocortex.rag.RetrievalQuery;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;

@ApplicationScoped
@IfBuildProperty(name = "casehub.rag.expansion.mode", stringValue = "step-back")
public class StepBackQueryExpander implements QueryExpander {

    static final String DEFAULT_SYSTEM_PROMPT =
            "Generate a more general, abstract version of the user's question "
            + "that captures the underlying concept. The step-back question should "
            + "be broader and help retrieve foundational knowledge. "
            + "Return only the step-back question, nothing else.";

    private final dev.langchain4j.model.chat.ChatModel chatModel;
    private final ExpansionConfig                      config;

    @Inject
    public StepBackQueryExpander(dev.langchain4j.model.chat.ChatModel chatModel, ExpansionConfig config) {
        this.chatModel = chatModel;
        this.config    = config;
    }

    @Override
    public List<RetrievalQuery> expand(RetrievalQuery query) {
        String systemPrompt = config.stepBackPromptTemplate()
                                    .map(t -> t.contains("%s") ? t.formatted("the user's question") : t)
                                    .orElse(DEFAULT_SYSTEM_PROMPT);
        var messages = new java.util.ArrayList<dev.langchain4j.data.message.ChatMessage>();
        messages.add(dev.langchain4j.data.message.SystemMessage.from(systemPrompt));
        messages.add(dev.langchain4j.data.message.UserMessage.from(query.text()));
        var response = chatModel.chat(dev.langchain4j.model.chat.request.ChatRequest.builder()
                                                                                    .messages(messages).build());
        String stepBack = response.aiMessage().text();
        return List.of(
                query,
                RetrievalQuery.of(stepBack)
                      );
    }
}
