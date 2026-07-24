package io.casehub.neocortex.memory.cbr;

import io.smallrye.mutiny.Uni;

import java.util.OptionalDouble;

@FunctionalInterface
public interface ReactiveAgentTrustProvider {
    Uni<OptionalDouble> currentTrustScore(String agentId);
}
