package io.casehub.neocortex.cognitive.eidos;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentIdentityOverlay;
import io.casehub.neocortex.cognitive.index.PersonalityStateSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;

@ApplicationScoped
public class LivedPersonalityOverlay implements AgentIdentityOverlay {

    private final PersonalityStateSource stateSource;
    private final Clock clock;

    @Inject
    public LivedPersonalityOverlay(Instance<PersonalityStateSource> stateSource,
                                    Instance<Clock> clocks) {
        this.stateSource = stateSource.isResolvable() ? stateSource.get() : null;
        this.clock = clocks != null && clocks.isResolvable() ? clocks.get() : Clock.systemUTC();
    }

    LivedPersonalityOverlay(PersonalityStateSource stateSource, Clock clock) {
        this.stateSource = stateSource;
        this.clock = clock;
    }

    @Override
    public AgentDescriptor apply(AgentDescriptor authored) {
        if (stateSource == null) return authored;
        var snapshot = stateSource.find(authored.tenancyId(), authored.agentId(), clock.instant());
        if (snapshot.isEmpty()) return authored;
        var state = snapshot.get();
        var withProfile = EidosCognitiveProfileBridge.livedDescriptor(authored, state.livedProfile());
        var withFacets = withProfile.toBuilder()
                .disposition(EidosCognitiveProfileBridge.composeFacets(withProfile.disposition(), state))
                .build();
        return withFacets;
    }
}
