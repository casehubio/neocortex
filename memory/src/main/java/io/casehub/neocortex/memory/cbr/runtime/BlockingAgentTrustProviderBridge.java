package io.casehub.neocortex.memory.cbr.runtime;

import io.casehub.neocortex.memory.cbr.AgentTrustProvider;
import io.casehub.neocortex.memory.cbr.ReactiveAgentTrustProvider;
import io.quarkus.arc.DefaultBean;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.OptionalDouble;

@DefaultBean
@ApplicationScoped
public class BlockingAgentTrustProviderBridge implements ReactiveAgentTrustProvider {

    private final AgentTrustProvider delegate;

    @Inject
    BlockingAgentTrustProviderBridge(Instance<AgentTrustProvider> delegateInstance) {
        this.delegate = delegateInstance.isResolvable() ? delegateInstance.get() : null;
    }

    @Override
    public Uni<OptionalDouble> currentTrustScore(String agentId) {
        if (delegate == null) return Uni.createFrom().item(OptionalDouble.empty());
        return Uni.createFrom().item(() -> delegate.currentTrustScore(agentId))
                .runSubscriptionOn(Infrastructure.getDefaultWorkerPool());
    }
}
