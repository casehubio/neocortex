package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;

/**
 * Foundation-phase participant: brings the standing mood bias from persisting irritation up to
 * date every tick, so it fades as irritation leaks away even when nothing new happens.
 */
public final class InteractionDynamicsTickParticipant implements CognitionTickParticipant {

    private final InteractionDynamics dynamics;
    private final CognitionConfig config;

    public InteractionDynamicsTickParticipant(InteractionDynamics dynamics, CognitionConfig config) {
        this.dynamics = dynamics;
        this.config = config;
    }

    @Override
    public void tick(CognitionTickContext context) {
        if (!config.interactionDynamicsEnabled()) {return;}
        dynamics.noteTick(context.agentId(), context.tenantId());
        dynamics.refreshMoodBias(context.agentId(), context.tenantId());
    }
}
