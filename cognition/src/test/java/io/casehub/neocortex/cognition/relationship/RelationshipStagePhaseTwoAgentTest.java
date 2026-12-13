package io.casehub.neocortex.cognition.relationship;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.neocortex.memory.relationship.RelationshipEvent;
import io.casehub.neocortex.memory.relationship.RelationshipEvents;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.OverlayRef;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Two observers of the same person: each one's familiarity counts only what that observer lived with them. */
class RelationshipStagePhaseTwoAgentTest {

    static final String T = "t1";

    @Test
    void familiarity_countsOnlyTheObserversOwnMemoriesOfTheTarget_neverAnotherObserversOrTheTargetsOwn() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(new CurrentPrincipal() {
            @Override public String actorId() { return "host"; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return T; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        });
        RelationalSchemaWriter.write(mindMap, "ava", "cat", T, RelationalTrust.prior(), null);
        RelationalSchemaWriter.write(mindMap, "ben", "cat", T, RelationalTrust.prior(), null);
        var sg = mindMap.listSubgraphs(T).get(0);

        for (int i = 0; i < 4; i++) remember(memory, "ava", "cat", "ava and cat talk " + i);
        // ben has met cat once; what he lived with dan, and what cat lived with others, is not evidence
        remember(memory, "ben", "cat", "ben and cat nod");
        for (int i = 0; i < 3; i++) remember(memory, "ben", "dan", "ben and dan talk " + i);
        for (int i = 0; i < 5; i++) remember(memory, "cat", "ava", "cat and ava talk " + i);
        for (int i = 0; i < 2; i++) remember(memory, "cat", "ben", "cat and ben talk " + i);

        new RelationshipStagePhase(mindMap, memory, agentId -> RelationshipStageConfig.defaults(), null,
                sg.name(), 300_000L).run(T, List.of());

        assertThat(count(mindMap, sg.id(), "ava")).isEqualTo("4");
        assertThat(count(mindMap, sg.id(), "ben")).isEqualTo("1");
    }

    private static String count(InMemoryMindMapStore store, String sgId, String observer) {
        return store.nodesIn(sgId, T).stream()
                .filter(n -> n.traits().contains("overlay"))
                .filter(n -> observer.equals(n.property(OverlayRef.AGENT_ID).orElse(null)))
                .map(MindMapNode::properties)
                .map(p -> p.get(OverlayFamiliarityPropertyModel.FAMILIARITY_INTERACTION_COUNT))
                .findFirst().orElseThrow();
    }

    private static void remember(InMemoryMemoryStore memory, String agent, String other, String text) {
        memory.store(RelationshipEvents.toMemoryInput(new RelationshipEvent(agent, other, T, null, null,
                Instant.parse("2026-01-01T00:00:00Z"), "talk", QualitySignal.POSITIVE, text, null, Map.of())));
    }
}
