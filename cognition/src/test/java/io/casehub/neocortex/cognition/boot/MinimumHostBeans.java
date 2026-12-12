package io.casehub.neocortex.cognition.boot;

import io.casehub.neocortex.cognitive.observability.SnapshotStore;
import io.casehub.neocortex.cognitive.observability.testing.InMemorySnapshotStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.platform.api.identity.CurrentPrincipal;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.util.Set;

import static org.mockito.Mockito.mock;

/**
 * What a host must provide for the default cognition beans to boot: the beans no module on a cognitive host's
 * classpath supplies by default. Each is the minimum (a stub or an in-memory store); a real host supplies its own.
 * Used only by {@link CognitionBootTest}.
 */
@ApplicationScoped
public class MinimumHostBeans {

    /** Platform identity: the in-memory memory store reads the current principal. */
    @Produces
    @ApplicationScoped
    CurrentPrincipal currentPrincipal() {
        return new CurrentPrincipal() {
            @Override public String actorId() {return "boot";}
            @Override public Set<String> groups() {return Set.of();}
            @Override public String tenancyId() {return CognitionBootTest.TENANT;}
            @Override public boolean isCrossTenantAdmin() {return false;}
        };
    }

    /** The model: appraisal requires one ("you cannot run a cognitive neocortex without an LLM"). Scripted here. */
    @Produces
    @ApplicationScoped
    io.casehub.platform.agent.session.SessionPipeline sessionPipeline() {
        return new io.casehub.neocortex.cognition.flow.FlowModel().pipeline();
    }

    /** Reflection (casehub-neocortex-memory provides one): inner life and strategy learning are built on it. */
    @Produces
    @ApplicationScoped
    ReflectionOrchestrator reflectionOrchestrator() {
        return mock(ReflectionOrchestrator.class);
    }

    /** Observability snapshots, needed once cognitive-observability-core (an optional dependency) is present. */
    @Produces
    @ApplicationScoped
    SnapshotStore snapshotStore() {
        return new InMemorySnapshotStore();
    }

    /** Eidos runtime services (casehub-eidos provides them): disposition evolution and signal recording. */
    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.AgentRegistry agentRegistry() {
        return mock(io.casehub.eidos.api.AgentRegistry.class);
    }

    @Produces
    @ApplicationScoped
    io.casehub.eidos.api.DispositionHealth dispositionHealth() {
        return mock(io.casehub.eidos.api.DispositionHealth.class);
    }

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
