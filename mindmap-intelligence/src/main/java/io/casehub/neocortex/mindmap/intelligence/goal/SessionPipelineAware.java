package io.casehub.neocortex.mindmap.intelligence.goal;

import io.casehub.platform.agent.session.SessionPipeline;

/**
 * A bean that calls an LLM through a {@link SessionPipeline} supplied after construction, for
 * example by the consolidation scheduler forwarding its pipeline through the phase that uses it.
 */
public interface SessionPipelineAware {
    void setSessionPipeline(SessionPipeline pipeline);
}
