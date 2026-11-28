package io.casehub.neocortex.cognition.dissonance;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;

import java.util.List;

public class DissonanceTickParticipant implements CognitionTickParticipant {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private final DissonanceDetectionPhase phase;
    private final DissonanceDetectionConfig config;
    private final MoodOrchestrator moodOrchestrator;

    private final io.casehub.neocortex.cognition.core.@org.jspecify.annotations.Nullable CognitiveAttentionMediator attentionMediator;
    /** Tensions already brought to attention, per agent, so each is raised once. */
    private final java.util.Map<String, java.util.Set<String>> raised = new java.util.concurrent.ConcurrentHashMap<>();

    public DissonanceTickParticipant(DissonanceDetectionPhase phase,
                                     DissonanceDetectionConfig config,
                                     MoodOrchestrator moodOrchestrator) {
        this(phase, config, moodOrchestrator, null);
    }

    public DissonanceTickParticipant(DissonanceDetectionPhase phase,
                                     DissonanceDetectionConfig config,
                                     MoodOrchestrator moodOrchestrator,
                                     io.casehub.neocortex.cognition.core.@org.jspecify.annotations.Nullable CognitiveAttentionMediator attentionMediator) {
        this.phase = phase;
        this.config = config;
        this.moodOrchestrator = moodOrchestrator;
        this.attentionMediator = attentionMediator;
    }

    /**
     * A tension at or above the coping threshold is strong enough to demand resolution
     * (dissonance motivates its own reduction, Festinger 1957). It is brought to the agent's
     * attention once; from there the agent's own coping and goal machinery decides what to do.
     */
    private void raiseStrongTensions(CognitionTickContext context, List<TensionSnapshot> tensions) {
        if (attentionMediator == null) {return;}
        String key = context.agentId() + ":" + context.tenantId();
        var seen = raised.computeIfAbsent(key, k -> java.util.concurrent.ConcurrentHashMap.newKeySet());
        seen.retainAll(tensions.stream().map(TensionSnapshot::tensionNodeId).collect(java.util.stream.Collectors.toSet()));
        var signals = new java.util.ArrayList<io.casehub.neocortex.mindmap.AttentionSignal>();
        for (var tension : tensions) {
            if (tension.strength() >= config.copingTriggerThreshold() && seen.add(tension.tensionNodeId())) {
                signals.add(new io.casehub.neocortex.mindmap.AttentionSignal(
                        context.agentId(), context.tenantId(),
                        io.casehub.neocortex.mindmap.SignalCategory.COPING_FOCUS,
                        tension.tensionNodeId(),
                        tension.elementAText() + " vs " + tension.elementBText(),
                        tension.strength(), "unresolved contradiction"));
            }
        }
        if (!signals.isEmpty()) {
            attentionMediator.queueBriefing(new io.casehub.neocortex.mindmap.AttentionBriefing(
                    context.agentId(), context.tenantId(), signals, 0.0, clock.instant()));
        }
    }

    @Override
    public void tick(CognitionTickContext context) {
        var tensions = phase.activeTensionSnapshots(context.agentId(), context.tenantId());
        if (tensions.isEmpty()) {
            moodOrchestrator.clearStandingBias(BIAS_SOURCE, context.agentId(), context.tenantId());
            raised.remove(context.agentId() + ":" + context.tenantId());
            return;
        }
        raiseStrongTensions(context, tensions);

        // Dissonance is an aversive state that lasts until it is resolved (Festinger 1957;
        // Elliot & Devine 1994). It therefore shifts where mood settles while the tension
        // exists; it is not a fresh blow to mood on every tick.
        var deltas = computePadDeltas(tensions, config);
        moodOrchestrator.setStandingBias(BIAS_SOURCE, context.agentId(), context.tenantId(),
                                         deltas.pleasure(), deltas.arousal(), deltas.dominance());
    }

    /** The agent's dissonance state, or null when none is held. */
    public io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable DissonanceSnapshot snapshot(
            String agentId, String tenantId) {
        var tensions = phase.cachedTensionSnapshots(agentId, tenantId);
        var seen = raised.get(agentId + ":" + tenantId);
        if (tensions == null && seen == null) {return null;}
        return new io.casehub.neocortex.cognition.snapshot.DissonanceSnapshot(
                tensions, seen != null ? new java.util.TreeSet<>(seen) : java.util.Set.of());
    }

    /** Replaces the agent's dissonance state; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@org.jspecify.annotations.Nullable DissonanceSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        raised.remove(key);
        phase.restoreTensionSnapshots(agentId, tenantId, snapshot != null ? snapshot.tensions() : null);
        if (snapshot == null || snapshot.raised().isEmpty()) {return;}
        var set = java.util.concurrent.ConcurrentHashMap.<String>newKeySet();
        set.addAll(snapshot.raised());
        raised.put(key, set);
    }

    static final String BIAS_SOURCE = "dissonance-tension";

    record PadDelta(double arousal, double pleasure, double dominance) {}

    static PadDelta computePadDeltas(List<TensionSnapshot> tensions,
                                      DissonanceDetectionConfig config) {
        if (tensions.isEmpty()) return new PadDelta(0, 0, 0);

        double arousalSum = 0;
        double pleasureSum = 0;
        double maxStrength = 0;
        for (var t : tensions) {
            arousalSum += t.strength() * config.arousalWeight();
            pleasureSum += t.strength() * config.pleasureWeight();
            maxStrength = Math.max(maxStrength, t.strength());
        }

        double arousal = Math.min(config.arousalCap(), arousalSum);
        double pleasure = -Math.min(config.pleasureCap(), pleasureSum);
        double dominance = -Math.min(config.dominanceCap(),
            maxStrength * config.dominanceWeight());

        return new PadDelta(arousal, pleasure, dominance);
    }
}
