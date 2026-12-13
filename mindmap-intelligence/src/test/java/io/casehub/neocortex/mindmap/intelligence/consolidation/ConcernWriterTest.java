package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.inspection.ConcernRecommendation;
import io.casehub.neocortex.cognition.inspection.ConcernStatus;
import io.casehub.neocortex.cognition.inspection.FindingCategory;
import io.casehub.neocortex.cognition.inspection.InspectionFinding;
import io.casehub.neocortex.cognition.inspection.InspectionSeverity;
import io.casehub.neocortex.cognition.inspection.RemediationOutcome;
import io.casehub.neocortex.cognition.inspection.RemediationResult;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConcernWriterTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore store;
    private ConcernWriter writer;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        writer = new ConcernWriter(store,
                new ConcernSnapshotConfig(ConcernSnapshotDepth.FULL, 10));
    }

    @Test
    void writesNewConcernForUnresolvableResult() {
        var finding = new InspectionFinding(
                FindingCategory.KNOWLEDGE_GAP, InspectionSeverity.MEDIUM,
                "Missing birth date for Darwin",
                List.of("node-1"), "What is Darwin's birth date?",
                Map.of("entityName", "Darwin"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "LLM could not resolve");

        var report = writer.writeConcerns(List.of(result), TENANT, Instant.now());

        assertThat(report.newConcerns()).isEqualTo(1);
        var concerns = writer.loadExistingConcerns(TENANT);
        assertThat(concerns).hasSize(1);
        var concern = concerns.values().iterator().next();
        assertThat(concern.status()).isEqualTo(ConcernStatus.OPEN);
        assertThat(concern.recommendation()).isEqualTo(ConcernRecommendation.KEEP_WITH_CAVEAT);
    }

    @Test
    void writesRemoveNodeForRemovalRecommendedNoise() {
        var finding = new InspectionFinding(
                FindingCategory.NOISE_NODE, InspectionSeverity.LOW,
                "Noise node",
                List.of("node-1"), "Is X a distinct entity?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.REMOVAL_RECOMMENDED, 0, 0, "Flagged");

        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        var concerns = writer.loadExistingConcerns(TENANT);
        assertThat(concerns.values().iterator().next().recommendation())
                .isEqualTo(ConcernRecommendation.REMOVE_NODE);
    }

    @Test
    void deduplicatesExistingOpenConcern() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "LLM could not resolve");

        var now = Instant.now();
        writer.writeConcerns(List.of(result), TENANT, now);
        var later = now.plusSeconds(3600);
        var report = writer.writeConcerns(List.of(result), TENANT, later);

        assertThat(report.newConcerns()).isEqualTo(0);
        assertThat(report.updatedConcerns()).isEqualTo(1);
        var concerns = writer.loadExistingConcerns(TENANT);
        assertThat(concerns).hasSize(1);
    }

    @Test
    void skipsResolvedOutcomes() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.RESOLVED, 1, 2, "Applied");

        var report = writer.writeConcerns(List.of(result), TENANT, Instant.now());

        assertThat(report.newConcerns()).isEqualTo(0);
        assertThat(report.skippedConcerns()).isEqualTo(1);
    }

    @Test
    void skipsTerminalConcerns() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "LLM could not resolve");

        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        var concerns = writer.loadExistingConcerns(TENANT);
        var concern = concerns.values().iterator().next();
        var nodes = store.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.CONCERN_REGISTRY));
        for (var node : nodes) {
            if (node.name().equals("concern:" + concern.concernId())) {
                store.updateNode(node.id(),
                        NodeUpdate.empty()
                                .withPropertiesToSet(Map.of("status", "REJECTED")),
                        TENANT);
            }
        }

        var report = writer.writeConcerns(List.of(result), TENANT, Instant.now());
        assertThat(report.skippedConcerns()).isEqualTo(1);
    }

    @Test
    void writesSnapshotSentinelInFullMode() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "Cannot resolve");

        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        var allNodes = store.search(MindMapQuery.of(TENANT, 1000)
                .withType(SubgraphTypes.CONCERN_REGISTRY));
        var sentinels = allNodes.stream()
                .filter(n -> n.name().startsWith("_concern-snapshot-"))
                .toList();
        assertThat(sentinels).hasSize(1);
    }

    @Test
    void noSnapshotInCurrentOnlyMode() {
        store = new InMemoryMindMapStore();
        writer = new ConcernWriter(store,
                new ConcernSnapshotConfig(ConcernSnapshotDepth.CURRENT_ONLY, 10));

        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "Cannot resolve");

        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        var allNodes = store.search(MindMapQuery.of(TENANT, 1000)
                .withType(SubgraphTypes.CONCERN_REGISTRY));
        var sentinels = allNodes.stream()
                .filter(n -> n.name().startsWith("_concern-snapshot-"))
                .toList();
        assertThat(sentinels).isEmpty();
    }

    @Test
    void mapRecommendationRemovalRecommendedNoise() {
        assertThat(ConcernWriter.mapRecommendation(
                RemediationOutcome.REMOVAL_RECOMMENDED, FindingCategory.NOISE_NODE))
                .isEqualTo(ConcernRecommendation.REMOVE_NODE);
    }

    @Test
    void mapRecommendationRemovalRecommendedOrphan() {
        assertThat(ConcernWriter.mapRecommendation(
                RemediationOutcome.REMOVAL_RECOMMENDED, FindingCategory.ORPHANED_NODE))
                .isEqualTo(ConcernRecommendation.REMOVE_NODE);
    }

    @Test
    void mapRecommendationUnresolvableKnowledgeGap() {
        assertThat(ConcernWriter.mapRecommendation(
                RemediationOutcome.UNRESOLVABLE, FindingCategory.KNOWLEDGE_GAP))
                .isEqualTo(ConcernRecommendation.KEEP_WITH_CAVEAT);
    }

    @Test
    void mapRecommendationUnresolvableContradiction() {
        assertThat(ConcernWriter.mapRecommendation(
                RemediationOutcome.UNRESOLVABLE, FindingCategory.UNRESOLVED_CONTRADICTION))
                .isEqualTo(ConcernRecommendation.NEEDS_HUMAN_JUDGMENT);
    }

    @Test
    void prunesOldSnapshotsBeyondRetention() {
        store  = new InMemoryMindMapStore();
        writer = new ConcernWriter(store,
                                   new ConcernSnapshotConfig(ConcernSnapshotDepth.FULL, 2));

        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Orphan", List.of("node-1"), "Who is X?",
                Map.of("entityName", "X"));
        var result = new RemediationResult(finding,
                                           RemediationOutcome.UNRESOLVABLE, 0, 0, "Cannot resolve");

        var t1 = Instant.parse("2026-01-01T00:00:00Z");
        var t2 = Instant.parse("2026-01-02T00:00:00Z");
        var t3 = Instant.parse("2026-01-03T00:00:00Z");

        writer.writeConcerns(List.of(result), TENANT, t1);
        writer.writeConcerns(List.of(result), TENANT, t2);
        writer.writeConcerns(List.of(result), TENANT, t3);

        var allNodes = store.search(MindMapQuery.of(TENANT, 1000)
                                                .withType(SubgraphTypes.CONCERN_REGISTRY));
        var sentinels = allNodes.stream()
                                .filter(n -> n.name().startsWith("_concern-snapshot-"))
                                .toList();
        assertThat(sentinels).hasSize(2);
        assertThat(sentinels.stream().map(n -> n.name()).toList())
                .noneMatch(name -> name.contains("2026-01-01"));
    }
}
