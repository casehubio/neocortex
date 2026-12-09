package io.casehub.neocortex.cognition.world.review;

import java.util.List;

public interface ReviewDimension {
    String name();
    ReviewDocument extract(StoreContext ctx);
    String systemPrompt();
    List<Finding> parse(String llmResponse);
}
