package io.casehub.neocortex.cognition.relationship;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RelationalSchemaWriterTest {

    static final Instant AT = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void theSchemaCarriesTheUserModelTrustOnItsOwnScale() {
        var store = new InMemoryMindMapStore();
        var trust = RelationalTrust.prior();
        for (int i = 0; i < 10; i++) {
            trust = trust.after(QualitySignal.POSITIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
        }
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", trust, null);
        var schema = new RelationalSchemaResolver(store).resolve("ava", "sam", "t1");
        assertThat(schema).isNotNull();
        assertThat(schema.trust()).isEqualTo(trust.signed());

        var betrayed = trust.after(QualitySignal.NEGATIVE, 0.85, 0.7, ConflictInterpretation.NEUTRAL, AT);
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", betrayed, null);
        assertThat(new RelationalSchemaResolver(store).resolve("ava", "sam", "t1").trust()).isEqualTo(betrayed.signed());
        // one overlay, updated in place
        assertThat(store.search(io.casehub.neocortex.mindmap.MindMapQuery.of("t1", 100))
                        .stream().filter(n -> n.traits().contains("overlay")).count()).isEqualTo(1);
        // nobody else's view is written
        assertThat(new RelationalSchemaResolver(store).resolve("sam", "ava", "t1")).isNull();
    }

    /**
     * The overlay the pipeline writes is the overlay the entity-knowledge reader finds: one format for the
     * observer (the bare agent id), written here and read by {@code CognitiveProfile}. Each agent sees the
     * person through its own overlay and never through another agent's.
     */
    @Test
    void theOverlayThisWrites_isTheOneEntityKnowledgeReadsForThatObserver_andNoOtherObservers() {
        var store = new InMemoryMindMapStore();
        var warm = RelationalTrust.prior();
        var cold = RelationalTrust.prior();
        for (int i = 0; i < 10; i++) {
            warm = warm.after(QualitySignal.POSITIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
            cold = cold.after(QualitySignal.NEGATIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
        }
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", warm, null);
        RelationalSchemaWriter.write(store, "ben", "sam", "t1", cold, null);

        var profile = new io.casehub.neocortex.cognitive.index.CognitiveProfile(store,
                (io.casehub.neocortex.memory.CaseMemoryStore) null);
        var query = io.casehub.neocortex.cognitive.index.CognitiveProfileQuery.byName("sam", "t1");

        var asAva = profile.resolve(query.withAsSeenBy(io.casehub.platform.api.identity.PrincipalId.agent("ava")));
        var asBen = profile.resolve(query.withAsSeenBy(io.casehub.platform.api.identity.PrincipalId.agent("ben")));
        var asCat = profile.resolve(query.withAsSeenBy(io.casehub.platform.api.identity.PrincipalId.agent("cat")));

        assertThat(asAva).as("each observer reaches the person through its own anchor and overlay").isPresent();
        assertThat(io.casehub.neocortex.cognitive.index.RelationalSchema.fromProperties(asAva.get().node().properties()).trust())
                .isEqualTo(warm.signed());
        assertThat(io.casehub.neocortex.cognitive.index.RelationalSchema.fromProperties(asBen.orElseThrow().node().properties()).trust())
                .isEqualTo(cold.signed());
        assertThat(asCat).as("the writer creates no public content: an agent with no view of the person sees nothing")
                .isEmpty();
        assertThat(store.nodesIn(store.listSubgraphs("t1").get(0).id(), "t1"))
                .noneMatch(io.casehub.neocortex.mindmap.NodeOwnership::isPublic);
    }

    /** A host-seeded public person node is referred to by every observer's overlay and never rewritten. */
    @Test
    void aHostSeededPublicPersonNode_isReferredTo_andNeverRewritten() {
        var store = new InMemoryMindMapStore();
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", RelationalTrust.prior(), null);
        String sgId = store.listSubgraphs("t1").get(0).id();
        java.util.Map<String, String> props = java.util.Map.of("agentId", "tom", "visibility", "public");
        String tom = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("tom", sgId).withProperties(props), "t1");
        int before = store.nodesIn(sgId, "t1").size();

        RelationalSchemaWriter.write(store, "ava", "tom", "t1", RelationalTrust.prior(), null);
        RelationalSchemaWriter.write(store, "ben", "tom", "t1", RelationalTrust.prior(), null);

        assertThat(store.getNode(tom, "t1").properties()).isEqualTo(props);
        assertThat(store.nodesIn(sgId, "t1")).as("two overlays, no second person node").hasSize(before + 2);
        var profile = new io.casehub.neocortex.cognitive.index.CognitiveProfile(store,
                (io.casehub.neocortex.memory.CaseMemoryStore) null);
        assertThat(profile.resolve(io.casehub.neocortex.cognitive.index.CognitiveProfileQuery.byName("tom", "t1")
                .withAsSeenBy(io.casehub.platform.api.identity.PrincipalId.agent("cat")))).isPresent();
    }

    /** Each observer keeps its own node for the person: every reader finds the schema from the observer's side. */
    @Test
    void twoObserversOfOnePerson_eachResolveTheirOwnSchema() {
        var store = new InMemoryMindMapStore();
        var warm = RelationalTrust.prior().after(QualitySignal.POSITIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
        var cold = RelationalTrust.prior().after(QualitySignal.NEGATIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", warm, null);
        RelationalSchemaWriter.write(store, "ben", "sam", "t1", cold, null);
        var resolver = new RelationalSchemaResolver(store);
        assertThat(resolver.resolve("ava", "sam", "t1")).isNotNull();
        assertThat(resolver.resolve("ben", "sam", "t1")).isNotNull();
        assertThat(resolver.resolve("ava", "sam", "t1").trust()).isEqualTo(warm.signed());
        assertThat(resolver.resolve("ben", "sam", "t1").trust()).isEqualTo(cold.signed());
    }
}
