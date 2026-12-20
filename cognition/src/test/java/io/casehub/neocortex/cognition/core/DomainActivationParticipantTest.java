package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.psyche.PsycheJson;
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

    /**
     * The picture is saved, not recomputed: it is computed only after a consolidation, over a window
     * ending at that moment. A restored agent holds the same picture as the one that was never saved,
     * and its next tick does the same (nothing, until the next consolidation).
     */
    @Test
    void thePictureAndItsGate_roundTripThroughTheSavePointAsJson_andTheRestoredAgentCarriesOnAsTheOriginal()
            throws Exception {
        subgraph("cognitive-ava", "ava", false);
        subgraph("work-ava", "ava", false);
        var t1 = java.time.Instant.parse("2026-12-01T10:00:00Z");
        var mediator = new ConsolidationMediator();
        mediator.setClock(java.time.Clock.fixed(t1.minusSeconds(60), java.time.ZoneOffset.UTC));
        mediator.onConsolidation(new io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationCompleted(
                T, List.of(), List.of(new io.casehub.neocortex.mindmap.ConsolidationArtifact.MergeFlagged(
                        T, "n1", "n2", 0.8, "test", t1))));
        var original = new DomainActivationParticipant(richPictures, store, mediator, CognitionConfig.all());
        original.setClock(java.time.Clock.fixed(t1, java.time.ZoneOffset.UTC));
        original.tick(tick("ava"));
        var picture = original.lastSnapshot("ava", T);
        assertThat(picture).isNotNull();
        assertThat(picture.moodCorrelations()).isNotEmpty();
        assertThat(picture.experienceImpacts()).isNotEmpty();

        var mapper = PsycheJson.mapper();
        var saved = mapper.readValue(mapper.writeValueAsString(original.snapshot("ava", T)),
                io.casehub.neocortex.cognition.snapshot.DomainActivationStateSnapshot.class);
        assertThat(saved).isEqualTo(original.snapshot("ava", T));

        // an hour later, in another pipeline that has seen the same consolidation
        var later = java.time.Clock.fixed(t1.plusSeconds(3600), java.time.ZoneOffset.UTC);
        var restored = new DomainActivationParticipant(richPictures, store, mediator, CognitionConfig.all());
        restored.setClock(later);
        original.setClock(later);
        restored.restore("ava", T, saved);
        assertThat(restored.lastSnapshot("ava", T)).isEqualTo(picture);
        assertThat(restored.lastSnapshot("ben", T)).isNull();

        int askedBefore = asked.size();
        restored.tick(tick("ava"));
        original.tick(tick("ava"));
        assertThat(asked).as("no consolidation since: neither recomputes").hasSize(askedBefore);
        assertThat(restored.lastSnapshot("ava", T)).isEqualTo(original.lastSnapshot("ava", T));
        assertThat(restored.snapshot("ava", T)).isEqualTo(original.snapshot("ava", T));

        restored.restore("ava", T, null);
        assertThat(restored.snapshot("ava", T)).isNull();
    }

    /** As {@link #everyPairMovesTogether}, with the per-pair detail (mood, experience impact, signals). */
    private final DomainActivation richPictures =
            new DomainActivation((MindMapStore) null, (CaseMemoryStore) null) {
                @Override
                public Optional<DomainActivationResult> correlate(DomainActivationQuery q) {
                    asked.add(q);
                    var ids = new ArrayList<>(q.subgraphIds());
                    var corr = new DomainCorrelation(0.9, List.of(new io.casehub.neocortex.cognitive.index.DtwAlignment(0, 1)),
                            5, CorrelationStrength.STRONG, Double.NaN, 1, 2);
                    var impact = new io.casehub.neocortex.cognitive.index.EventImpact(
                            Map.of(io.casehub.neocortex.cognitive.index.PadDimension.PLEASURE, -0.25),
                            Map.of(io.casehub.neocortex.cognitive.index.PadDimension.PLEASURE,
                                    new io.casehub.neocortex.cognitive.index.ConfidenceInterval(-0.5, 0.0)),
                            2, 3, Map.of("insult", new io.casehub.neocortex.cognitive.index.EventTypeImpact(
                                    Map.of(io.casehub.neocortex.cognitive.index.PadDimension.AROUSAL, 0.5), Map.of(), 2)));
                    var signal = new io.casehub.neocortex.cognitive.index.DomainSignal(ids.get(0),
                            new io.casehub.neocortex.cognitive.index.AffectTrajectory(0.1, 0.2, 0.3, 0.4,
                                    io.casehub.neocortex.cognitive.index.TrendDirection.values()[0], 0.5, 6), 1, 2, 3);
                    return Optional.of(new DomainActivationResult(Map.of(ids.get(0), signal),
                            Map.of(new DomainPair(ids.get(0), ids.get(1)), corr),
                            Map.of(io.casehub.neocortex.memory.mood.MoodEvents.DOMAIN, Map.of("pleasure", corr)),
                            Map.of(io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN, Map.of("insult", impact)),
                            q.principal(), T, null, null));
                }
            };
}
