package io.casehub.neocortex.caps.llm.boot;

import io.casehub.neocortex.cognitive.observability.SnapshotStore;
import io.casehub.neocortex.cognitive.observability.testing.InMemorySnapshotStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.session.SessionPipeline;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.Mockito.mock;

/**
 * The minimum host beans of cognition's {@code MinimumHostBeans}, with a scripted model that also answers the
 * situation classifier: every classification is {@code social_threat} at 0.7. No real model is called.
 */
@ApplicationScoped
public class ClassifierBootHostBeans {

    static final String TENANT = "boot";
    /** Classification calls the scripted model answered. */
    static final AtomicInteger CLASSIFICATIONS = new AtomicInteger();

    @Produces
    @ApplicationScoped
    CurrentPrincipal currentPrincipal() {
        return new CurrentPrincipal() {
            @Override public String actorId() {return "boot";}
            @Override public Set<String> groups() {return Set.of();}
            @Override public String tenancyId() {return TENANT;}
            @Override public boolean isCrossTenantAdmin() {return false;}
        };
    }

    @Produces
    @ApplicationScoped
    SessionPipeline sessionPipeline() {
        var flow = new io.casehub.neocortex.cognition.flow.FlowModel().pipeline();
        return StubPipelines.create(init -> {
            String system = init.systemPrompt() != null ? init.systemPrompt() : "";
            if (!system.contains("situation classifier")) {return flow.openSession("delegate", init);}
            return new AgentSession() {
                @Override
                public Multi<AgentEvent> query(String prompt) {
                    CLASSIFICATIONS.incrementAndGet();
                    return Multi.createFrom().item(new AgentEvent.TextDelta(
                            "{\"activations\":[{\"node\":\"social_threat\",\"confidence\":0.7}]}"));
                }

                @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

                @Override public void close(Duration timeout) {}
            };
        });
    }

    @Produces
    @ApplicationScoped
    ReflectionOrchestrator reflectionOrchestrator() {return mock(ReflectionOrchestrator.class);}

    @Produces
    @ApplicationScoped
    SnapshotStore snapshotStore() {return new InMemorySnapshotStore();}

    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.AgentRegistry agentRegistry() {return mock(io.casehub.eidos.api.AgentRegistry.class);}

    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.DispositionHealth dispositionHealth() {return mock(io.casehub.eidos.api.DispositionHealth.class);}

    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.DispositionEvolution dispositionEvolution() {
        return mock(io.casehub.eidos.api.DispositionEvolution.class);
    }

    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.DispositionSignalStore dispositionSignalStore() {
        return mock(io.casehub.eidos.api.DispositionSignalStore.class);
    }
}
