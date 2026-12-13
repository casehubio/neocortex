package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.mood.MoodEvents;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class CurrentStateHandler implements BiographyHandler {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    @Override
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private final CaseMemoryStore memoryStore;
    private final MindMapStore mindMapStore;

    @Inject
    public CurrentStateHandler(CaseMemoryStore memoryStore, MindMapStore mindMapStore) {
        this.memoryStore = memoryStore;
        this.mindMapStore = mindMapStore;
    }

    @Override public Set<String> handledTypes() { return Set.of(BiographyTemplateTypes.CURRENT_STATE); }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.currentStates()) {
            if (entry.mood() != null) {
                var moodState = new MoodState(
                    agentId, tenantId, clock.instant(),
                    entry.mood().pleasure(), entry.mood().arousal(), entry.mood().dominance(),
                    "biographical-import", null, Set.of(), Map.of());
                memoryStore.store(MoodEvents.toMemoryInput(moodState));
            }

            if (entry.recentContext() != null) {
                var attrs = new HashMap<String, String>();
                attrs.put("provenance", "biographical-import");
                attrs.put("template-ref", "current-state.yaml#" + entry.id());
                if (entry.sourceRef() != null) attrs.put("source-ref", entry.sourceRef());
                if (entry.timestamp() != null) attrs.put("timestamp", entry.timestamp());

                memoryStore.store(MemoryInput.of(
                    Subject.of("agent", agentId), MoodEvents.DOMAIN, tenantId,
                    entry.recentContext())
                    .withAttributes(attrs)
                .withPrincipalId(io.casehub.platform.api.identity.PrincipalId.agent(agentId)));
            }

            if (entry.activeGoals() != null) {
                String goalSubgraphId = BiographyUtils.ensureSubgraph(mindMapStore, SubgraphTypes.GOAL, tenantId);
                for (String goalName : entry.activeGoals()) {
                    MindMapNode goal = mindMapStore.resolveNode(goalName, goalSubgraphId, tenantId);
                    if (goal != null) {
                        mindMapStore.updateNode(goal.id(),
                            NodeUpdate.empty().withPropertiesToSet(Map.of("status", "active")),
                            tenantId);
                    }
                }
            }
        }
    }
}
