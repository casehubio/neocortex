package io.casehub.neocortex.generation.orchestrator;

public record ContentBrief(String contentType, String systemPrompt, String userPrompt) {

    public ContentBrief {
        if (contentType == null || contentType.isBlank())
            throw new IllegalArgumentException("contentType required");
        if (systemPrompt == null || systemPrompt.isBlank())
            throw new IllegalArgumentException("systemPrompt required");
        if (userPrompt == null || userPrompt.isBlank())
            throw new IllegalArgumentException("userPrompt required");
    }
}
