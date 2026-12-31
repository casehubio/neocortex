package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.CognitiveAttentionRequired;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

@ApplicationScoped
public class CognitiveAttentionMediator {

    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<AttentionBriefing>>
        attentionQueues = new ConcurrentHashMap<>();

    void onAttentionRequired(@Observes CognitiveAttentionRequired event) {
        queueBriefing(event.briefing());
    }

    public void queueBriefing(AttentionBriefing briefing) {
        attentionQueues
            .computeIfAbsent(briefing.principalId(),
                k -> new ConcurrentLinkedQueue<>())
            .add(briefing);
    }

    public Optional<AttentionBriefing> drainAttention(String principalId) {
        var queue = attentionQueues.get(principalId);
        if (queue == null || queue.isEmpty()) return Optional.empty();
        List<AttentionBriefing> drained = new ArrayList<>();
        AttentionBriefing b;
        while ((b = queue.poll()) != null) drained.add(b);
        if (drained.isEmpty()) return Optional.empty();
        if (drained.size() == 1) return Optional.of(drained.getFirst());
        return Optional.of(merge(drained));
    }

    /** What waits for the agent's next tick in this tenant, oldest first. It stays waiting. */
    public List<AttentionBriefing> waiting(String principalId, String tenantId) {
        var queue = attentionQueues.get(principalId);
        return queue == null ? List.of() : queue.stream().filter(b -> tenantId.equals(b.tenantId())).toList();
    }

    /** Replaces what waits for the agent in this tenant with what was saved. Other tenants are untouched. */
    public void restoreWaiting(String principalId, String tenantId, List<AttentionBriefing> saved) {
        var queue = attentionQueues.get(principalId);
        if (queue != null) {queue.removeIf(b -> tenantId.equals(b.tenantId()));}
        saved.forEach(this::queueBriefing);
    }

    private static AttentionBriefing merge(List<AttentionBriefing> briefings) {
        var last = briefings.getLast();
        var deduped = new LinkedHashMap<String, AttentionSignal>();
        for (var briefing : briefings) {
            for (var signal : briefing.signals()) {
                var key = signal.sourceNodeId() + ":" + signal.category().name();
                deduped.merge(key, signal, (existing, incoming) ->
                    incoming.significance() >= existing.significance() ? incoming : existing);
            }
        }
        var signals = new ArrayList<>(deduped.values());
        signals.sort(Comparator.comparingDouble(AttentionSignal::significance).reversed());
        return new AttentionBriefing(
            last.principalId(), last.tenantId(), signals, last.urgencyP75(), last.generatedAt());
    }
}
