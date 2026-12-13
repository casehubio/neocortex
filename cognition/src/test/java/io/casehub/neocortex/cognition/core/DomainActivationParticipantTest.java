package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.index.CorrelationStrength;
import io.casehub.neocortex.cognitive.index.DomainActivation;
import io.casehub.neocortex.cognitive.index.DomainActivationQuery;
import io.casehub.neocortex.cognitive.index.DomainActivationResult;
import io.casehub.neocortex.cognitive.index.DomainCorrelation;
import io.casehub.neocortex.cognitive.index.DomainPair;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The cross-domain picture is one agent's: which of its own domains move together. It is computed from
 * the subgraphs holding that agent's own (or public) nodes and kept per agent and tenant, so one agent's
 * picture is never rendered into another's prompt (isolation audit, U7).
 */
class DomainActivationParticipantTest {

    private static final String T = "t";

    private final InMemoryMindMapStore store = new InMemoryMindMapStore();
    private final List<DomainActivationQuery> asked = new ArrayList<>();
    private final DomainActivation everyPairMovesTogether =
            new DomainActivation((MindMapStore) null, (CaseMemoryStore) null) {
                @Override
                public Optional<DomainActivationResult> correlate(DomainActivationQuery q) {
                    asked.add(q);
                    var ids = new ArrayList<>(q.subgraphIds());
                    return Optional.of(new DomainActivationResult(Map.of(),
                            Map.of(new DomainPair(ids.get(0), ids.get(1)),
                                    new DomainCorrelation(0.9, List.of(), 5, CorrelationStrength.STRONG, Double.NaN, 0, 0)),
                            Map.of(), Map.of(), q.principal(), T, null, null));
                }
            };
    private final DomainActivationParticipant participant =
            new DomainActivationParticipant(everyPairMovesTogether, store, null, CognitionConfig.all());

    private String subgraph(String name, String ownerOrNull, boolean isPublic) {
        String sg = store.createSubgraph(new SubgraphInput(name, SubgraphTypes.COGNITIVE, null), T);
        var props = new java.util.HashMap<String, String>();
        if (ownerOrNull != null) props.put("agent-id", ownerOrNull);
        if (isPublic) props.put("visibility", "public");
        store.addNode(NodeInput.of("a node in " + name, sg).withProperties(props), T);
        return sg;
    }

    private static CognitionTickContext tick(String agent) {
        return new CognitionTickContext(agent, T, null, (a, t) -> Set.of());
    }

    @Test
    void oneAgentsPicture_isNotAnotherAgents() {
        subgraph("cognitive-ava", "ava", false);
        subgraph("work-ava", "ava", false);
        subgraph("cognitive-ben", "ben", false);

        participant.tick(tick("ava"));
        participant.tick(tick("ben"));

        assertThat(participant.lastSnapshot("ava", T)).isNotNull();
        assertThat(participant.lastSnapshot("ava", T).subgraphNames().values())
                .containsExactlyInAnyOrder("cognitive-ava", "work-ava");
        // Ben has one domain of his own: nothing to correlate, and Ava's picture is not his.
        assertThat(participant.lastSnapshot("ben", T)).isNull();
        assertThat(asked).extracting(DomainActivationQuery::principal).containsOnly(PrincipalId.agent("ava"));
    }

    @Test
    void anAgentIsAskedOnlyAboutSubgraphsHoldingItsOwnOrPublicNodes() {
        String mine = subgraph("cognitive-ava", "ava", false);
        String shared = subgraph("the-manor", null, true);
        subgraph("cognitive-ben", "ben", false);
        subgraph("work-ben", "ben", false);
        subgraph("nobody", null, false);

        participant.tick(tick("ava"));

        var askedAbout = new HashSet<String>();
        asked.forEach(q -> askedAbout.addAll(q.subgraphIds()));
        assertThat(askedAbout).containsExactlyInAnyOrder(mine, shared);
    }

    @Test
    void aLaterTickOfAnotherAgent_doesNotWipeTheFirstAgentsPicture() {
        subgraph("cognitive-ava", "ava", false);
        subgraph("work-ava", "ava", false);

        participant.tick(tick("ava"));
        participant.tick(tick("ben"));   // sees fewer than two domains

        assertThat(participant.lastSnapshot("ava", T)).isNotNull();
        assertThat(participant.lastSnapshot("ava", "another-tenant")).isNull();
    }
}
