package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "casehub.mindmap.consolidation.mcadams-classification")
public interface McAdamsClassificationCdiConfig {
    @WithDefault("true")
    boolean enabled();

    @WithDefault("20")
    int maxPerPass();

    @WithDefault("10")
    int contextWindow();
}
