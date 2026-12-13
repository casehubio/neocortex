package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeRef;
import io.casehub.neocortex.mindmap.OverlayRef;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

class CognitiveProfileTest {

    private static final String TENANT = "test-tenant";
    private static final String SUBGRAPH = "test-subgraph";
    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");
    private static final Confidence CONF = new Confidence(ConfidenceOrigin.STATED, 0.8, NOW);
    private static final MemoryDomain EXPERIENCE = new MemoryDomain("experience");
    private static final MemoryDomain RELATIONSHIP = new MemoryDomain("relationship");
    private static final MemoryDomain AFFECT = new MemoryDomain("affect");

    private InMemoryMindMapStore mindMapStore;
    private TestMemoryStore memoryStore;
    private CognitiveProfile profile;

    @BeforeEach
    void setUp() {
        mindMapStore = new InMemoryMindMapStore();
        memoryStore = new TestMemoryStore();
        profile = new CognitiveProfile(mindMapStore, memoryStore);
        mindMapStore.createSubgraph(new SubgraphInput(SUBGRAPH, "general", null), TENANT);
    }

    @Test
    void resolveWithAsSeenByAppliesOverlayBeforeTrajectory() {
        String nodeId = mindMapStore.addNode(publicNode("Grandma"), TENANT);

        PrincipalId alice = PrincipalId.agent("alice");
        addOverlay(nodeId, "alice", 0.9, 0.3, 0.5);

        var query = CognitiveProfileQuery.byId(nodeId, TENANT)
                                         .withAsSeenBy(alice);
        var ek = profile.resolve(query);

        assertThat(ek).isPresent();
        assertThat(ek.get().node().pleasure()).isEqualTo(0.9);
        assertThat(ek.get().node().arousal()).isEqualTo(0.3);
        assertThat(ek.get().node().dominance()).isEqualTo(0.5);
        assertThat(ek.get().perceiver()).isEqualTo(alice);
    }

    @Test
    void resolveWithoutAsSeenByReturnsSharedView() {
        String nodeId = mindMapStore.addNode(node("Grandma"), TENANT);
        addOverlay(nodeId, "alice", 0.9, 0.3, 0.5);

        var query = CognitiveProfileQuery.byId(nodeId, TENANT);
        var ek    = profile.resolve(query);

        assertThat(ek).isPresent();
        assertThat(ek.get().node().pleasure()).isNull();
        assertThat(ek.get().perceiver()).isNull();
    }

    @Test
    void resolveWithAsSeenByNoOverlayReturnsSharedNodeWithPerceiverSet() {
        String nodeId = mindMapStore.addNode(publicNode("Grandma"), TENANT);

        PrincipalId bob = PrincipalId.agent("bob");
        var query = CognitiveProfileQuery.byId(nodeId, TENANT)
                                         .withAsSeenBy(bob);
        var ek = profile.resolve(query);

        assertThat(ek).isPresent();
        assertThat(ek.get().node().pleasure()).isNull();
        assertThat(ek.get().perceiver()).isEqualTo(bob);
    }

    @Test
    void compareReturnsPerspectivePerAgent() {
        String nodeId = mindMapStore.addNode(node("Grandma"), TENANT);

        PrincipalId alice = PrincipalId.agent("alice");
        PrincipalId bob   = PrincipalId.agent("bob");

        addOverlay(nodeId, "alice", 0.9, 0.3, 0.5);
        addOverlay(nodeId, "bob", -0.2, 0.7, 0.1);

        var                               query  = CognitiveProfileQuery.byId(nodeId, TENANT);
        Map<PrincipalId, EntityKnowledge> result = profile.compare(query, Set.of(alice, bob));

        assertThat(result).hasSize(2);
        assertThat(result.get(alice).node().pleasure()).isEqualTo(0.9);
        assertThat(result.get(bob).node().pleasure()).isEqualTo(-0.2);
        assertThat(result.get(alice).perceiver()).isEqualTo(alice);
        assertThat(result.get(bob).perceiver()).isEqualTo(bob);
    }

    @Test
    void compareThreeAgentsAllPairwiseCorrect() {
        String nodeId = mindMapStore.addNode(node("Entity"), TENANT);

        PrincipalId a = PrincipalId.agent("a");
        PrincipalId b = PrincipalId.agent("b");
        PrincipalId c = PrincipalId.agent("c");

        addOverlay(nodeId, "a", 0.1, 0.2, 0.3);
        addOverlay(nodeId, "b", 0.4, 0.5, 0.6);
        addOverlay(nodeId, "c", 0.7, 0.8, 0.9);

        var result = profile.compare(CognitiveProfileQuery.byId(nodeId, TENANT), Set.of(a, b, c));

        assertThat(result).hasSize(3);
        assertThat(result.keySet()).containsExactlyInAnyOrder(a, b, c);
        assertThat(result.get(a).node().pleasure()).isEqualTo(0.1);
        assertThat(result.get(c).node().pleasure()).isEqualTo(0.7);
    }

    @Test
    void compareAgentWithNoOverlayGetsSharedNode() {
        String nodeId = mindMapStore.addNode(node("Grandma"), TENANT);

        PrincipalId alice = PrincipalId.agent("alice");
        PrincipalId bob   = PrincipalId.agent("bob");

        addOverlay(nodeId, "alice", 0.9, 0.3, 0.5);

        var result = profile.compare(CognitiveProfileQuery.byId(nodeId, TENANT), Set.of(alice, bob));

        assertThat(result).hasSize(2);
        assertThat(result.get(alice).node().pleasure()).isEqualTo(0.9);
        assertThat(result.get(bob).node().pleasure()).isNull();
        assertThat(result.get(bob).perceiver()).isEqualTo(bob);
    }

    @Test
    void compareEmptyAgentsReturnsEmptyMap() {
        String nodeId = mindMapStore.addNode(node("Grandma"), TENANT);

        var result = profile.compare(CognitiveProfileQuery.byId(nodeId, TENANT), Set.of());

        assertThat(result).isEmpty();
    }

    @Test
    void compareNonexistentNodeReturnsEmptyMap() {
        PrincipalId alice = PrincipalId.agent("alice");

        var result = profile.compare(CognitiveProfileQuery.byId("nonexistent", TENANT), Set.of(alice));

        assertThat(result).isEmpty();
    }


    private void addOverlay(String sharedNodeId, String agentId,
                            double p, double a, double d) {
        // the bare observer id, the form RelationalSchemaWriter writes (OverlayRef.AGENT_ID)
        String principalValue = agentId;
        mindMapStore.addNode(new NodeInput(
                "overlay-" + sharedNodeId + "-" + agentId, SUBGRAPH, null, null,
                Set.of("overlay"), Set.of(OverlayRef.of(sharedNodeId)),
                null, null, p, a, d,
                Map.of(OverlayRef.AGENT_ID, principalValue)), TENANT);
    }


    @Test
    void resolveById_returnsEntityKnowledge() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().node().name()).isEqualTo("Alice");
        assertThat(result.get().tenantId()).isEqualTo(TENANT);
    }

    @Test
    void resolveByName_returnsEntityKnowledge() {
        mindMapStore.addNode(node("Alice"), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byName("Alice", SUBGRAPH, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().node().name()).isEqualTo("Alice");
    }

    @Test
    void resolveById_notFound_returnsEmpty() {
        var result = profile.resolve(CognitiveProfileQuery.byId("nonexistent", TENANT));
        assertThat(result).isEmpty();
    }

    @Test
    void resolveByName_notFound_returnsEmpty() {
        var result = profile.resolve(CognitiveProfileQuery.byName("Nobody", SUBGRAPH, TENANT));
        assertThat(result).isEmpty();
    }

    @Test
    void includesDirectEdges() {
        String aliceId = mindMapStore.addNode(node("Alice"), TENANT);
        String bobId = mindMapStore.addNode(node("Bob"), TENANT);
        mindMapStore.addEdge(new EdgeInput(aliceId, bobId, "knows", CONF, null, null, null, null, null, null, Map.of()), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(aliceId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().edges()).hasSize(1);
        assertThat(result.get().edges().getFirst().edgeType()).isEqualTo("knows");
    }

    @Test
    void excludesEdges_whenIncludeEdgesFalse() {
        String aliceId = mindMapStore.addNode(node("Alice"), TENANT);
        String bobId = mindMapStore.addNode(node("Bob"), TENANT);
        mindMapStore.addEdge(new EdgeInput(aliceId, bobId, "knows", CONF, null, null, null, null, null, null, Map.of()), TENANT);

        var query = CognitiveProfileQuery.byId(aliceId, TENANT).withIncludeEdges(false);
        var result = profile.resolve(query);

        assertThat(result).isPresent();
        assertThat(result.get().edges()).isEmpty();
    }

    @Test
    void queriesMemoriesByDomain() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        memoryStore.store(new MemoryInput(nodeId, EXPERIENCE, TENANT, null, "Alice had an experience", Map.of(), CONF, null, null, null));
        memoryStore.store(new MemoryInput("Alice", RELATIONSHIP, TENANT, null, "Alice relates to Bob", Map.of(), CONF, null, null, null));

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().memories()).containsKey(EXPERIENCE);
        assertThat(result.get().memories()).containsKey(RELATIONSHIP);
        assertThat(result.get().memories().get(EXPERIENCE)).hasSize(1);
        assertThat(result.get().memories().get(RELATIONSHIP)).hasSize(1);
    }

    @Test
    void domainSelection_onlyQueriesRequestedDomains() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        memoryStore.store(new MemoryInput(nodeId, EXPERIENCE, TENANT, null, "experience fact", Map.of(), CONF, null, null, null));
        memoryStore.store(new MemoryInput(nodeId, RELATIONSHIP, TENANT, null, "relationship fact", Map.of(), CONF, null, null, null));

        var query = CognitiveProfileQuery.byId(nodeId, TENANT)
            .withDomains(Set.of(EXPERIENCE));
        var result = profile.resolve(query);

        assertThat(result).isPresent();
        assertThat(result.get().memories()).containsKey(EXPERIENCE);
        assertThat(result.get().memories()).doesNotContainKey(RELATIONSHIP);
    }

    @Test
    void dualEntityId_findsMemoriesStoredUnderBothNodeIdAndName() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        memoryStore.store(new MemoryInput(nodeId, EXPERIENCE, TENANT, null, "stored by nodeId", Map.of(), CONF, null, null, null));
        memoryStore.store(new MemoryInput("Alice", EXPERIENCE, TENANT, null, "stored by name", Map.of(), CONF, null, null, null));

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().memories().get(EXPERIENCE)).hasSize(2);
    }

    @Test
    void computesAffectTrajectory() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        memoryStore.store(new MemoryInput(nodeId, AFFECT, TENANT, null, "PAD update", Map.of(), CONF, -0.5, 0.3, 0.1));
        memoryStore.store(new MemoryInput(nodeId, AFFECT, TENANT, null, "PAD update", Map.of(), CONF, -0.7, 0.5, -0.1));

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().trajectory()).isNotNull();
        assertThat(result.get().trajectory().trend()).isEqualTo(TrendDirection.WORSENING);
        assertThat(result.get().trajectory().sampleCount()).isEqualTo(2);
    }

    @Test
    void trajectoryComputed_evenWhenAffectDomainNotRequested() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        memoryStore.store(new MemoryInput(nodeId, AFFECT, TENANT, null, "PAD update", Map.of(), CONF, 0.5, 0.3, 0.1));
        memoryStore.store(new MemoryInput(nodeId, AFFECT, TENANT, null, "PAD update", Map.of(), CONF, 0.7, 0.2, 0.2));

        var query = CognitiveProfileQuery.byId(nodeId, TENANT)
            .withDomains(Set.of(EXPERIENCE));
        var result = profile.resolve(query);

        assertThat(result).isPresent();
        assertThat(result.get().trajectory()).isNotNull();
        assertThat(result.get().memories()).doesNotContainKey(AFFECT);
    }

    @Test
    void nodeRefMemory_followsSchemeMemory() {
        String linkedEntityId = "external-entity-123";
        var refs = Set.of(new NodeRef("memory", linkedEntityId, null));
        String nodeId = mindMapStore.addNode(nodeWithRefs("Alice", refs), TENANT);
        memoryStore.store(new MemoryInput(linkedEntityId, EXPERIENCE, TENANT, null, "linked memory", Map.of(), CONF, null, null, null));

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().memories().get(EXPERIENCE))
            .anyMatch(m -> m.text().equals("linked memory"));
    }

    @Test
    void nodeRefCbr_recordedAsUnresolved() {
        var refs = Set.of(new NodeRef("cbr", "case-42", null));
        String nodeId = mindMapStore.addNode(nodeWithRefs("Alice", refs), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().unresolvedRefs())
            .containsExactly(new NodeRef("cbr", "case-42", null));
    }

    @Test
    void gracefulDegradation_noMemoryStore() {
        var profileNoMemory = new CognitiveProfile(mindMapStore, null);
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);

        var result = profileNoMemory.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().node().name()).isEqualTo("Alice");
        assertThat(result.get().memories()).isEmpty();
        assertThat(result.get().trajectory()).isNull();
    }

    @Test
    void gracefulDegradation_noMindMapStore() {
        var profileNoMindMap = new CognitiveProfile(null, memoryStore);

        var result = profileNoMindMap.resolve(CognitiveProfileQuery.byId("any-id", TENANT));

        assertThat(result).isEmpty();
    }

    @Test
    void memoryLimit_appliedPerDomain() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);
        for (int i = 0; i < 10; i++) {
            memoryStore.store(new MemoryInput(nodeId, EXPERIENCE, TENANT, null, "fact-" + i, Map.of(), CONF, null, null, null));
        }

        var query = CognitiveProfileQuery.byId(nodeId, TENANT).withMemoryLimit(3);
        var result = profile.resolve(query);

        assertThat(result).isPresent();
        assertThat(result.get().memories().get(EXPERIENCE)).hasSize(3);
    }

    @Test
    void emptyEntity_nodeExistsButNoMemoriesOrEdges() {
        String nodeId = mindMapStore.addNode(node("Alice"), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().edges()).isEmpty();
        assertThat(result.get().memories()).isEmpty();
        assertThat(result.get().trajectory()).isNull();
        assertThat(result.get().unresolvedRefs()).isEmpty();
    }

    @Test
    void resolveIncludesPersonaMemories() {
        String bowieId = mindMapStore.addNode(node("David Bowie"), TENANT);
        String ziggyId = mindMapStore.addNode(node("Ziggy Stardust"), TENANT);
        mindMapStore.addEdge(new EdgeInput(ziggyId, bowieId, "persona-of", CONF,
                null, null, null, null, null, null, Map.of()), TENANT);

        memoryStore.store(new MemoryInput(bowieId, EXPERIENCE, TENANT, null,
                "Bowie composed Heroes", Map.of(), CONF, null, null, null));
        memoryStore.store(new MemoryInput(ziggyId, EXPERIENCE, TENANT, null,
                "Ziggy performed at Hammersmith", Map.of(), CONF, null, null, null));

        var result = profile.resolve(CognitiveProfileQuery.byId(bowieId, TENANT));

        assertThat(result).isPresent();
        var experienceMemories = result.get().memories().get(EXPERIENCE);
        assertThat(experienceMemories).hasSize(2);
        assertThat(experienceMemories).extracting(Memory::text)
                .containsExactlyInAnyOrder("Bowie composed Heroes", "Ziggy performed at Hammersmith");
    }

    @Test
    void resolveIncludesPersonaEdges() {
        String bowieId = mindMapStore.addNode(node("David Bowie"), TENANT);
        String ziggyId = mindMapStore.addNode(node("Ziggy Stardust"), TENANT);
        String venueId = mindMapStore.addNode(node("Hammersmith Odeon"), TENANT);
        mindMapStore.addEdge(new EdgeInput(ziggyId, bowieId, "persona-of", CONF,
                null, null, null, null, null, null, Map.of()), TENANT);
        mindMapStore.addEdge(new EdgeInput(ziggyId, venueId, "performed-at", CONF,
                null, null, null, null, null, null, Map.of()), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(bowieId, TENANT));

        assertThat(result).isPresent();
        assertThat(result.get().edges()).anyMatch(e -> "performed-at".equals(e.edgeType()));
    }

    @Test
    void resolveExcludesPersonaOfEdgeFromPersonaEdges() {
        String bowieId = mindMapStore.addNode(node("David Bowie"), TENANT);
        String ziggyId = mindMapStore.addNode(node("Ziggy Stardust"), TENANT);
        mindMapStore.addEdge(new EdgeInput(ziggyId, bowieId, "persona-of", CONF,
                null, null, null, null, null, null, Map.of()), TENANT);

        var result = profile.resolve(CognitiveProfileQuery.byId(bowieId, TENANT));

        assertThat(result).isPresent();
        var personaOfEdges = result.get().edges().stream()
                .filter(e -> "persona-of".equals(e.edgeType())).toList();
        assertThat(personaOfEdges).hasSize(1);
    }

    // --- isolation between agents (docs/research/2026-12-13-agent-isolation-audit.md U2, U4, U12) ---

    private static NodeInput publicNode(String name) {
        return node(name).withProperties(Map.of("visibility", "public"));
    }

    private static NodeInput ownedNode(String name, String agentId) {
        return node(name).withProperties(Map.of("agent-id", agentId));
    }

    @Test
    void entityKnowledge_skipsNodeOwnedByAnotherAgent() {
        String bens = mindMapStore.addNode(ownedNode("ben suspects ava", "ben"), TENANT);
        String other = mindMapStore.addNode(publicNode("The library"), TENANT);
        mindMapStore.addEdge(EdgeInput.of(bens, other, "about"), TENANT);

        assertThat(profile.resolve(CognitiveProfileQuery.byId(bens, TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")))).isEmpty();
        assertThat(profile.resolve(CognitiveProfileQuery.byName("ben suspects ava", TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")))).isEmpty();
        assertThat(profile.resolve(CognitiveProfileQuery.byId(bens, TENANT)
                .withAsSeenBy(PrincipalId.agent("ben")))).isPresent();
    }

    @Test
    void entityKnowledge_skipsNodeWithNoOwner_unlessMarkedPublic() {
        String unowned = mindMapStore.addNode(node("Somebody's thought"), TENANT);
        String shared = mindMapStore.addNode(publicNode("The library"), TENANT);

        assertThat(profile.resolve(CognitiveProfileQuery.byId(unowned, TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")))).isEmpty();
        assertThat(profile.resolve(CognitiveProfileQuery.byId(shared, TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")))).isPresent();
        // no perspective: a tenant-level reader, not an agent
        assertThat(profile.resolve(CognitiveProfileQuery.byId(unowned, TENANT))).isPresent();
    }

    @Test
    void entityKnowledge_dropsEdgesToNodesTheViewerMayNotSee() {
        String shared = mindMapStore.addNode(publicNode("The library"), TENANT);
        String bens = mindMapStore.addNode(ownedNode("ben's hiding place", "ben"), TENANT);
        String avas = mindMapStore.addNode(ownedNode("ava's reading chair", "ava"), TENANT);
        mindMapStore.addEdge(EdgeInput.of(shared, bens, "contains"), TENANT);
        mindMapStore.addEdge(EdgeInput.of(shared, avas, "contains"), TENANT);

        var ek = profile.resolve(CognitiveProfileQuery.byId(shared, TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")));

        assertThat(ek).isPresent();
        assertThat(ek.get().edges()).extracting(e -> e.targetNodeId()).containsExactly(avas);
    }

    @Test
    void entityKnowledge_ofAnotherAgent_doesNotListMemoriesWithNoOwner() {
        mindMapStore.addNode(publicNode("ben"), TENANT);
        Subject ben = Subject.of("agent", "ben");
        memoryStore.storeAtDomain(ben, EXPERIENCE, TENANT, "Ben stole the will in 1987", Map.of(),
                NOW, null, null, null, null);
        memoryStore.storeAtDomain(ben, EXPERIENCE, TENANT, "Ben's own secret", Map.of(),
                NOW, null, null, null, PrincipalId.agent("ben"));
        memoryStore.storeAtDomain(ben, EXPERIENCE, TENANT, "Ava saw Ben in the hall", Map.of(),
                NOW, null, null, null, PrincipalId.agent("ava"));
        memoryStore.storeAtDomain(ben, EXPERIENCE, TENANT, "Ben is the butler", Map.of("visibility", "public"),
                NOW, null, null, null, null);

        var ek = profile.resolve(CognitiveProfileQuery.byName("ben", TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")));

        assertThat(ek).isPresent();
        assertThat(ek.get().memories().get(EXPERIENCE)).extracting(Memory::text)
                .containsExactlyInAnyOrder("Ava saw Ben in the hall", "Ben is the butler");
    }

    @Test
    void entityKnowledge_trajectoryIgnoresAffectRecordsWithNoOwner() {
        String nodeId = mindMapStore.addNode(publicNode("The library"), TENANT);
        memoryStore.storeAt(nodeId, -0.9, 0.9, 0.0, NOW, TENANT);

        var ek = profile.resolve(CognitiveProfileQuery.byId(nodeId, TENANT)
                .withAsSeenBy(PrincipalId.agent("ava")));

        assertThat(ek).isPresent();
        assertThat(ek.get().trajectory()).isNull();
    }

    @Test
    void compareForViewer_doesNotReadRecordsOwnedByOtherAgents() {
        String nodeId = mindMapStore.addNode(publicNode("The will"), TENANT);
        addOverlay(nodeId, "ben", -0.8, 0.9, 0.1);
        addOverlay(nodeId, "cat", 0.8, 0.1, 0.9);
        memoryStore.storeAtDomain(Subject.of("unknown", nodeId), EXPERIENCE, TENANT, "Ben forged it", Map.of(),
                NOW, null, null, null, PrincipalId.agent("ben"));

        var result = profile.compare(CognitiveProfileQuery.byId(nodeId, TENANT),
                Set.of(PrincipalId.agent("ben"), PrincipalId.agent("cat")), PrincipalId.agent("ava"));

        assertThat(result.values()).allSatisfy(ek -> {
            assertThat(ek.node().pleasure()).isNull();
            assertThat(ek.memories()).isEmpty();
            assertThat(ek.trajectory()).isNull();
        });
    }

    // --- helpers ---

    private static NodeInput node(String name) {
        return new NodeInput(name, SUBGRAPH, CONF, null, null, null, null, null, null, null, null, Map.of());
    }

    private static NodeInput nodeWithRefs(String name, Set<NodeRef> refs) {
        return new NodeInput(name, SUBGRAPH, CONF, null, null, refs, null, null, null, null, null, Map.of());
    }

    static class TestMemoryStore implements CaseMemoryStore {
        private final List<Memory>                           memories = new CopyOnWriteArrayList<>();
        private final java.util.concurrent.atomic.AtomicLong tick     = new java.util.concurrent.atomic.AtomicLong();

        @Override
        public String store(MemoryInput input) {
            String  id = UUID.randomUUID().toString();
            Instant ts = Instant.parse("2026-01-01T00:00:00Z").plusSeconds(tick.getAndIncrement() * 3600);
            memories.add(new Memory(id, input.entityId(), input.domain(), input.tenantId(),
                                    input.caseId(), input.text(), input.attributes(), ts,
                                    input.confidence(), input.pleasure(), input.arousal(), input.dominance()));
            return id;
        }

        @Override
        public List<Memory> query(MemoryQuery query) {
            return memories.stream()
                           .filter(m -> query.entityIds().contains(m.entityId()))
                           .filter(m -> m.domain().equals(query.domain()))
                           .filter(m -> m.tenantId().equals(query.tenantId()))
                           .filter(m -> query.since() == null || !m.createdAt().isBefore(query.since()))
                           .limit(query.limit())
                           .toList();
        }

        @Override
        public int erase(EraseRequest request) {
            return 0;
        }

        void storeAt(String entityId, double pleasure, double arousal, double dominance,
                     Instant timestamp, String tenantId) {
            String id = java.util.UUID.randomUUID().toString();
            memories.add(new Memory(id, entityId, new MemoryDomain("affect"), tenantId,
                                    null, "PAD update", Map.of(), timestamp,
                                    CONF, pleasure, arousal, dominance));
        }

        void storeAtDomain(Subject subject, MemoryDomain domain, String tenantId,
                           String text, Map<String, String> attributes, Instant timestamp,
                           Double pleasure, Double arousal, Double dominance, PrincipalId principalId) {
            String id = java.util.UUID.randomUUID().toString();
            memories.add(new Memory(id, subject, domain, tenantId,
                                    null, text, attributes, timestamp,
                                    null, pleasure, arousal, dominance, principalId, null));
        }

    }
}
