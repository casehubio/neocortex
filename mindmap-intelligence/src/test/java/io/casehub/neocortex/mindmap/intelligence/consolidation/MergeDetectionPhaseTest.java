package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MergeDetectionPhaseTest {

    private InMemoryMindMapStore store;
    private MergeDetectionPhase phase;
    private String subgraphId;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        phase = new MergeDetectionPhase(store, null);
        subgraphId = store.createSubgraph(
            new SubgraphInput("People", SubgraphTypes.PERSON, null), "t1");
    }

    @Test
    void detectCandidates_similarNamesWithSharedNeighbor_returnsCandidate() {
        String id1 = store.addNode(NodeInput.of("Alice Smith", subgraphId), "t1");
        String id2 = store.addNode(NodeInput.of("Alice Smyth", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("Project X", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared, "works-on"), "t1");
        store.addEdge(EdgeInput.of(id2, shared, "works-on"), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");
        assertThat(candidates).isNotEmpty();
        assertThat(candidates.getFirst().score()).isGreaterThan(0.7);
        assertThat(candidates.getFirst().reason()).isEqualTo("name+neighbors");
    }

    // --- isolation between agents (audit U9) ---

    @Test
    void sameNamedNodesOfTwoAgents_areNotMerged() {
        String avas = store.addNode(NodeInput.of("The will", subgraphId)
            .withProperties(Map.of("agent-id", "ava", "note", "ava hid it")), "t1");
        String bens = store.addNode(NodeInput.of("The will", subgraphId)
            .withProperties(Map.of("agent-id", "ben", "note", "ben forged it")), "t1");
        String unowned = store.addNode(NodeInput.of("The will", subgraphId), "t1");

        assertThat(phase.detectCandidates(subgraphId, "t1")).isEmpty();
        phase.beginTick();
        phase.run("t1", List.of());

        assertThat(store.getNode(avas, "t1").properties()).containsEntry("note", "ava hid it");
        assertThat(store.getNode(bens, "t1").properties()).containsEntry("note", "ben forged it");
        assertThat(store.getNode(unowned, "t1")).isNotNull();
        assertThat(phase.signals()).isEmpty();
    }

    @Test
    void publicNodes_areNeverMergedOrFlagged_onlyTheHostWritesPublicContent() {
        String one = store.addNode(NodeInput.of("The will", subgraphId)
            .withProperties(Map.of("visibility", "public", "note", "first")), "t1");
        String two = store.addNode(NodeInput.of("The will", subgraphId)
            .withProperties(Map.of("visibility", "public", "note", "second")), "t1");

        assertThat(phase.detectCandidates(subgraphId, "t1")).isEmpty();
        phase.beginTick();
        phase.run("t1", List.of());

        assertThat(store.getNode(one, "t1").properties()).isEqualTo(Map.of("visibility", "public", "note", "first"));
        assertThat(store.getNode(two, "t1").properties()).isEqualTo(Map.of("visibility", "public", "note", "second"));
        assertThat(phase.signals()).isEmpty();
    }

    @Test
    void mergeOfOneAgentsOwnDuplicates_isAnnouncedToThatAgentOnly() {
        store.addNode(NodeInput.of("The will", subgraphId).withProperties(Map.of("agent-id", "ava")), "t1");
        store.addNode(NodeInput.of("The will", subgraphId).withProperties(Map.of("agent-id", "ava")), "t1");

        phase.beginTick();
        phase.run("t1", List.of());

        assertThat(store.nodesIn(subgraphId, "t1")).hasSize(1);
        assertThat(phase.signals()).isNotEmpty().allSatisfy(s -> assertThat(s.principalId()).isEqualTo("ava"));
    }

    @Test
    void detectCandidates_differentNames_noCandidates() {
        store.addNode(NodeInput.of("Alice Smith", subgraphId), "t1");
        store.addNode(NodeInput.of("Bob Jones", subgraphId), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");
        assertThat(candidates).isEmpty();
    }

    @Test
    void run_autoMergesHighConfidence() {
        String id1 = store.addNode(NodeInput.of("Alice Smith", subgraphId)
            .withProperties(Map.of("storageStrength", "10")), "t1");
        String id2 = store.addNode(NodeInput.of("Alice Smith", subgraphId)
            .withProperties(Map.of("storageStrength", "5")), "t1");
        String sharedNeighbor = store.addNode(NodeInput.of("Project X", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, sharedNeighbor, "works-on"), "t1");
        store.addEdge(EdgeInput.of(id2, sharedNeighbor, "works-on"), "t1");

        phase.run("t1", List.of());

        var nodes = store.nodesIn(subgraphId, "t1");
        long aliceCount = nodes.stream().filter(n -> n.name().equals("Alice Smith")).count();
        assertThat(aliceCount).isEqualTo(1);
    }

    @Test
    void autoMerge_blockedBySingleSharedNeighborWhenNameNotExact() {
        String john   = store.addNode(NodeInput.of("John Smith", subgraphId), "t1");
        String joan   = store.addNode(NodeInput.of("Joan Smith", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("Project X", subgraphId), "t1");
        store.addEdge(EdgeInput.of(john, shared, "works-on"), "t1");
        store.addEdge(EdgeInput.of(joan, shared, "works-on"), "t1");

        phase.run("t1", List.of());

        assertThat(store.getNode(john, "t1")).isNotNull();
        assertThat(store.getNode(joan, "t1")).isNotNull();
    }

    @Test
    void autoMerge_allowedForIdenticalNamesWithSingleNeighbor() {
        String id1    = store.addNode(NodeInput.of("Alice", subgraphId), "t1");
        String id2    = store.addNode(NodeInput.of("Alice", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("Project", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared, "works-on"), "t1");
        store.addEdge(EdgeInput.of(id2, shared, "works-on"), "t1");

        phase.run("t1", List.of());

        var  nodes      = store.nodesIn(subgraphId, "t1");
        long aliceCount = nodes.stream().filter(n -> n.name().equals("Alice")).count();
        assertThat(aliceCount).as("Identical names should still auto-merge").isEqualTo(1);
    }


    @Test
    void run_excludesSummaryTraitNodes() {
        store.addNode(NodeInput.of("Summary of cluster", subgraphId)
            .withTraits(Set.of("Summary")), "t1");
        store.addNode(NodeInput.of("Summary of cluster 2", subgraphId)
            .withTraits(Set.of("Summary")), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");
        assertThat(candidates).isEmpty();
    }


    @Test
    void detectCandidates_differentPrefix_noCandidates() {
        store.addNode(NodeInput.of("Alice Smith", subgraphId), "t1");
        store.addNode(NodeInput.of("Zelda Smith", subgraphId), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isEmpty();
    }

    @Test
    void detectCandidates_samePrefixSimilarNames_returnsCandidate() {
        String id1    = store.addNode(NodeInput.of("Machine Learning", subgraphId), "t1");
        String id2    = store.addNode(NodeInput.of("Machine Lerning", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("AI", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared, "related-to"), "t1");
        store.addEdge(EdgeInput.of(id2, shared, "related-to"), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isNotEmpty();
    }

    @Test
    void detectCandidates_shortNames_handledCorrectly() {
        String id1    = store.addNode(NodeInput.of("AI", subgraphId), "t1");
        String id2    = store.addNode(NodeInput.of("AI", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("Topic", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared, "related-to"), "t1");
        store.addEdge(EdgeInput.of(id2, shared, "related-to"), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isNotEmpty();
    }

    @Test
    void detectCandidates_largeSubgraph_doesNotSkip() {
        for (int i = 0; i < 10; i++) {
            store.addNode(NodeInput.of("Alpha-" + i, subgraphId), "t1");
        }
        String id1    = store.addNode(NodeInput.of("Alice Smith", subgraphId), "t1");
        String id2    = store.addNode(NodeInput.of("Alice Smyth", subgraphId), "t1");
        String shared = store.addNode(NodeInput.of("Project", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared, "works-on"), "t1");
        store.addEdge(EdgeInput.of(id2, shared, "works-on"), "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isNotEmpty();
    }


    @Test
    void aliasBucketing_placesNodeInAliasPrefixBucket() {
        String darwin1 = store.addNode(NodeInput.of("Charles Robert Darwin", subgraphId), "t1");
        String darwin2 = store.addNode(NodeInput.of("Darwin", subgraphId), "t1");
        store.addAlias(darwin1, "Darwin", "t1");

        var                      nodes     = store.nodesIn(subgraphId, "t1");
        Map<String, Set<String>> aliasSets = new java.util.HashMap<>();
        for (var n : nodes) {
            var a = store.getAliases(n.id(), "t1");
            if (!a.isEmpty()) {aliasSets.put(n.id(), a);}
        }
        assertThat(aliasSets).as("Alias sets").containsKey(darwin1);

        var buckets = MergeDetectionPhase.prefixBucketWithAliases(nodes, aliasSets);
        assertThat(buckets.get("dar")).as("dar bucket").hasSizeGreaterThanOrEqualTo(2);

        var result = MergeDetectionPhase.computeAliasSimilarity(
                "Charles Robert Darwin", aliasSets.getOrDefault(darwin1, Set.of()),
                "Darwin", Set.of());
        assertThat(result.bestSim()).as("best name similarity via alias").isGreaterThanOrEqualTo(0.9);
        assertThat(result.exactMatch()).as("exact alias match").isTrue();
    }


    @Test
    void detectCandidates_aliasMatchesDifferentPrefixNames() {
        String darwin1 = store.addNode(NodeInput.of("Charles Robert Darwin", subgraphId), "t1");
        String darwin2 = store.addNode(NodeInput.of("Darwin", subgraphId), "t1");
        store.addAlias(darwin1, "Darwin", "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isNotEmpty();
        assertThat(candidates.getFirst().score())
                .as("Shared alias should produce high score")
                .isGreaterThanOrEqualTo(0.6);
    }

    @Test
    void detectCandidates_aliasExactMatch_boostsScore() {
        String id1 = store.addNode(NodeInput.of("Charles Darwin", subgraphId), "t1");
        String id2 = store.addNode(NodeInput.of("Charles Robert Darwin", subgraphId), "t1");
        store.addAlias(id2, "Charles Darwin", "t1");

        List<MergeCandidate> candidates = phase.detectCandidates(subgraphId, "t1");

        assertThat(candidates).isNotEmpty();
        assertThat(candidates.getFirst().score())
                .as("Alias matching other node's name should produce auto-merge eligible score")
                .isGreaterThanOrEqualTo(0.9);
    }

    @Test
    void run_autoMergesViaDarwinAliasMatch() {
        String darwin1 = store.addNode(NodeInput.of("Charles Robert Darwin", subgraphId)
                                                .withProperties(Map.of("storageStrength", "10")), "t1");
        String darwin2 = store.addNode(NodeInput.of("Darwin", subgraphId)
                                                .withProperties(Map.of("storageStrength", "1")), "t1");
        store.addAlias(darwin1, "Darwin", "t1");

        String shared = store.addNode(NodeInput.of("Evolution", subgraphId), "t1");
        store.addEdge(EdgeInput.of(darwin1, shared, "related-to"), "t1");
        store.addEdge(EdgeInput.of(darwin2, shared, "related-to"), "t1");

        phase.run("t1", List.of());

        var nodes = store.nodesIn(subgraphId, "t1");
        long darwinCount = nodes.stream()
                                .filter(n -> n.name().contains("Darwin"))
                                .count();
        assertThat(darwinCount).as("Should auto-merge Darwin variants").isEqualTo(1);
    }

    @Test
    void aliasExactMatch_noSharedNeighbors_doesNotAutoMerge() {
        // Father's name matches son's alias, but they have different social circles.
        // The alias shortcut must not bypass the neighbor overlap check.
        String father = store.addNode(NodeInput.of("Robert Darwin", subgraphId), "t1");
        String son    = store.addNode(NodeInput.of("Charles Robert Darwin", subgraphId), "t1");
        store.addAlias(son, "Robert Darwin", "t1");

        // Different neighbors — no overlap
        String fatherFriend = store.addNode(NodeInput.of("Wedgwood Sr", subgraphId), "t1");
        String sonFriend    = store.addNode(NodeInput.of("HMS Beagle", subgraphId), "t1");
        store.addEdge(EdgeInput.of(father, fatherFriend, "knows"), "t1");
        store.addEdge(EdgeInput.of(son, sonFriend, "related-to"), "t1");

        phase.beginTick();
        phase.run("t1", List.of());

        assertThat(store.getNode(father, "t1")).as("Father node must survive").isNotNull();
        assertThat(store.getNode(son, "t1")).as("Son node must survive").isNotNull();
    }

    @Test
    void aliasExactMatch_withSharedNeighbors_stillAutoMerges() {
        // Name matches alias AND they share neighbors — genuinely the same entity.
        String id1 = store.addNode(NodeInput.of("Charles Darwin", subgraphId)
                                            .withProperties(Map.of("storageStrength", "10")), "t1");
        String id2 = store.addNode(NodeInput.of("C. R. Darwin", subgraphId)
                                            .withProperties(Map.of("storageStrength", "1")), "t1");
        store.addAlias(id2, "Charles Darwin", "t1");

        // Shared neighbors — strong evidence of same entity
        String shared1 = store.addNode(NodeInput.of("Evolution", subgraphId), "t1");
        String shared2 = store.addNode(NodeInput.of("HMS Beagle", subgraphId), "t1");
        store.addEdge(EdgeInput.of(id1, shared1, "related-to"), "t1");
        store.addEdge(EdgeInput.of(id2, shared1, "related-to"), "t1");
        store.addEdge(EdgeInput.of(id1, shared2, "related-to"), "t1");
        store.addEdge(EdgeInput.of(id2, shared2, "related-to"), "t1");

        phase.beginTick();
        phase.run("t1", List.of());

        var nodes = store.nodesIn(subgraphId, "t1");
        long darwinCount = nodes.stream()
                                .filter(n -> n.name().contains("Darwin"))
                                .count();
        assertThat(darwinCount).as("Shared alias + shared neighbors = merge").isEqualTo(1);
    }

    @Test
    void name_returnsMergeDetection() {
        assertThat(phase.name()).isEqualTo("merge-detection");
    }

    @Test
    void reRunProducesZeroDelta() {
        store.addNode(NodeInput.of("Charles Darwin", subgraphId), "t1");
        store.addNode(NodeInput.of("Charles Darwin", subgraphId), "t1");

        phase.beginTick();
        phase.run("t1", List.of());
        int nodesAfterFirst = store.search(MindMapQuery.of("t1", 1000)).size();

        phase.beginTick();
        var secondOutcome    = phase.runWithOutcome("t1", List.of());
        int nodesAfterSecond = store.search(MindMapQuery.of("t1", 1000)).size();

        assertThat(nodesAfterSecond).as("node count unchanged on re-run").isEqualTo(nodesAfterFirst);
        assertThat(secondOutcome.totalMutations()).as("zero mutations on re-run").isZero();
    }

}
