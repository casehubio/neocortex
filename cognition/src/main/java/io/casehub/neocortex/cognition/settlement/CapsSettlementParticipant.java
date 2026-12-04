package io.casehub.neocortex.cognition.settlement;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.journal.CapsSettlingResult;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognition.prompt.observation.RegulationTracker;
import io.casehub.neocortex.cognition.regulation.SocialContextInputComputer;
import io.casehub.neocortex.cognitive.index.RelationalSchema;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.OverlayRef;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class CapsSettlementParticipant implements CognitionTickParticipant {

    private static final Logger LOG = Logger.getLogger(CapsSettlementParticipant.class.getName());

    private final AppraisalTickParticipant appraisalParticipant;
    private final CapsEngine capsEngine;
    private final CognitiveJournal journal;
    private final CognitionConfig config;
    private final @Nullable MindMapStore mindMapStore;
    private final @Nullable RegulationTracker regulationTracker;
    private final io.casehub.neocortex.cognition.mood.@Nullable MoodOrchestrator moodOrchestrator;
    private volatile io.casehub.neocortex.cognition.interaction.@Nullable InteractionDynamics interactionDynamics;
    private volatile io.casehub.neocortex.cognition.social.@Nullable SocialBeliefs socialBeliefs;
    private volatile Clock clock;

    private final ConcurrentHashMap<String, TickCapsSettlement> settlements = new ConcurrentHashMap<>();

    public CapsSettlementParticipant(AppraisalTickParticipant appraisalParticipant,
                                     CapsEngine capsEngine,
                                     CognitiveJournal journal) {
        this(appraisalParticipant, capsEngine, journal, CognitionConfig.none(), null, null, null);
    }

    public CapsSettlementParticipant(AppraisalTickParticipant appraisalParticipant,
                                     CapsEngine capsEngine,
                                     CognitiveJournal journal,
                                     CognitionConfig config,
                                     @Nullable MindMapStore mindMapStore,
                                     @Nullable RegulationTracker regulationTracker,
                                     io.casehub.neocortex.cognition.mood.@Nullable MoodOrchestrator moodOrchestrator) {
        this.appraisalParticipant = appraisalParticipant;
        this.capsEngine = capsEngine;
        this.journal = journal;
        this.config = config;
        this.mindMapStore = mindMapStore;
        this.regulationTracker = regulationTracker;
        this.moodOrchestrator = moodOrchestrator;
        this.clock = Clock.systemUTC();
    }

    public void setClock(Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public void setInteractionDynamics(io.casehub.neocortex.cognition.interaction.@Nullable InteractionDynamics dynamics) {
        this.interactionDynamics = dynamics;
    }

    public void setSocialBeliefs(io.casehub.neocortex.cognition.social.@Nullable SocialBeliefs beliefs) {
        this.socialBeliefs = beliefs;
    }

    @Override
    public void tick(CognitionTickContext context) {
        var key = context.agentId() + ":" + context.tenantId();
        settlements.remove(key);

        var appraisal = appraisalParticipant.freshResult(context.agentId(), context.tenantId());
        if (appraisal.isEmpty()) {return;}

        var state = capsEngine.loadState(context.tenantId(), context.agentId());
        if (state == null) {return;}

        var inputs = assembleSituationInputs(context);
        var settled = capsEngine.settle(state, inputs);
        var restResult = capsEngine.settle(state, Map.of());

        var eventRef = context.tickEventRef() != null
                ? context.tickEventRef()
                : EventRef.tick(0);

        var artifact = new TickCapsSettlement(
                eventRef, Map.copyOf(inputs),
                settled.activations() != null ? settled.activations() : Map.of(),
                restResult.activations() != null ? restResult.activations() : Map.of(),
                settled.attractors() != null ? settled.attractors() : List.of(),
                settled.iterations(),
                settled.convergence() != null ? settled.convergence().name() : "UNKNOWN",
                settled.saturationRatio());
        settlements.put(key, artifact);

        journal.record(new CognitiveEntry.CapsSettled(
                context.tenantId(), context.agentId(), eventRef, clock.instant(),
                artifact.inputs(),
                new CapsSettlingResult(artifact.activations(), artifact.iterations(),
                        artifact.convergenceType(), artifact.saturationRatio())));
    }

    public Optional<TickCapsSettlement> currentSettlement(String agentId, String tenantId) {
        return Optional.ofNullable(settlements.get(agentId + ":" + tenantId));
    }

    private Map<String, Double> assembleSituationInputs(CognitionTickContext context) {
        var    regCtx         = context.regulationContext();
        double maxTrust       = 0.0;
        double targetDistress = 0.0;
        RegulationTracker.Trajectory worstTrajectory = null;

        if (regCtx != null && regCtx.interactingAgents() != null) {
            for (var targetId : regCtx.interactingAgents()) {
                double trust = Double.NaN;
                var social = this.socialBeliefs;
                if (social != null) {
                    var earned = social.trust(context.agentId(), targetId);
                    if (earned.isPresent()) {trust = earned.getAsDouble();}
                }
                if (Double.isNaN(trust) && mindMapStore != null) {
                    var schema = resolveRelationalSchema(context.agentId(), targetId, context.tenantId());
                    if (schema != null) {trust = (schema.trust() + 1.0) / 2.0;}
                }
                if (!Double.isNaN(trust)) {maxTrust = Math.max(maxTrust, trust);}
                if (regulationTracker != null) {
                    targetDistress = Math.max(targetDistress,
                            regulationTracker.latestDistress(context.agentId(), targetId).orElse(0.0));
                    var trajectory = regulationTracker.computeTrajectory(context.agentId(), targetId)
                            .map(RegulationTracker.TrajectoryResult::trajectory).orElse(null);
                    if (trajectory != null
                            && (worstTrajectory == null || trajectory.ordinal() > worstTrajectory.ordinal())) {
                        worstTrajectory = trajectory;
                    }
                }
            }
        }
        double ownDominance = moodOrchestrator != null
                ? moodOrchestrator.currentMood(context.agentId(), context.tenantId())
                        .map(m -> m.dominance()).orElse(0.0)
                : 0.0;

        var inputs = new HashMap<String, Double>(
                appraisalParticipant.currentInputActivations(context.agentId(), context.tenantId()));
        SocialContextInputComputer.computeFromReadings(regCtx, maxTrust, worstTrajectory, targetDistress, ownDominance)
                .forEach((node, value) -> inputs.merge(node, value, Math::max));
        var dynamics = this.interactionDynamics;
        if (dynamics != null && config.interactionDynamicsEnabled()) {
            dynamics.capsInputs(context.agentId(), context.tenantId(), context.targetAgentId())
                    .forEach((node, value) -> inputs.merge(node, value, Math::max));
        }
        var social = this.socialBeliefs;
        if (social != null) {
            social.capsInputs(context.agentId()).forEach((node, value) -> inputs.merge(node, value, Math::max));
        }
        return Map.copyOf(inputs);
    }

    private @Nullable RelationalSchema resolveRelationalSchema(
            String observerAgentId, String targetAgentId, String tenantId) {
        var peopleSg = mindMapStore.listSubgraphs(tenantId).stream()
                .filter(sg -> SubgraphTypes.PERSON.equals(sg.type())
                        || SubgraphTypes.PERSON.equals(sg.name()))
                .findFirst();
        if (peopleSg.isEmpty()) {return null;}

        var nodes = mindMapStore.nodesIn(peopleSg.get().id(), tenantId);

        String targetNodeId = null;
        for (var node : nodes) {
            if (node.traits().contains("overlay")) {continue;}
            if (targetAgentId.equals(node.property("agentId").orElse(null))) {
                targetNodeId = node.id();
                break;
            }
        }
        if (targetNodeId == null) {return null;}

        for (var overlay : nodes) {
            if (!overlay.traits().contains("overlay")) {continue;}
            if (!observerAgentId.equals(overlay.property(OverlayRef.AGENT_ID).orElse(null))) {
                continue;
            }
            var sharedId = OverlayRef.sharedNodeId(overlay).orElse(null);
            if (targetNodeId.equals(sharedId)) {
                return RelationalSchema.fromProperties(overlay.properties());
            }
        }
        return null;
    }
}
