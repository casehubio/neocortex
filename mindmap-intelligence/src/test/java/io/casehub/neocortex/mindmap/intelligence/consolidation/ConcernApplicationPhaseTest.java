package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.inspection.ConcernStatus;
import io.casehub.neocortex.cognition.inspection.FindingCategory;
import io.casehub.neocortex.cognition.inspection.InspectionFinding;
import io.casehub.neocortex.cognition.inspection.InspectionSeverity;
import io.casehub.neocortex.cognition.inspection.RemediationOutcome;
import io.casehub.neocortex.cognition.inspection.RemediationResult;
import io.casehub.neocortex.mindmap.ConsolidationArtifact;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConcernApplicationPhaseTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore store;
    private ConcernWriter writer;
    private ConcernApplicationPhase phase;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        var config = new ConcernSnapshotConfig(ConcernSnapshotDepth.CURRENT_ONLY, 10);
        writer = new ConcernWriter(store, config);
        phase = new ConcernApplicationPhase(store, writer);
    }

    @Test
    void nameIsConcernApplication() {
        assertThat(phase.name()).isEqualTo("concern-application");
    }

    @Test
    void appliesAcceptedRemoveNodeConcern() {
        String sgId = store.createSubgraph(
                new SubgraphInput("persons", "person", null), TENANT);
        String nodeId = store.addNode(NodeInput.of("NoiseEntity", sgId), TENANT);

        var finding = new InspectionFinding(
                FindingCategory.NOISE_NODE, InspectionSeverity.LOW,
                "Noise", List.of(nodeId), "Is X distinct?",
                Map.of("entityName", "NoiseEntity"));
        var result = new RemediationResult(finding,
                RemediationOutcome.REMOVAL_RECOMMENDED, 0, 0, "Flagged");
        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        setConcernStatus(nodeId, ConcernStatus.ACCEPTED);

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(store.getNode(nodeId, TENANT)).isNull();

        var concerns = writer.loadExistingConcerns(TENANT);
        var concern = concerns.values().iterator().next();
        assertThat(concern.status()).isEqualTo(ConcernStatus.APPLIED);

        var artifacts = phase.artifacts();
        assertThat(artifacts).hasSize(1);
        assertThat(artifacts.getFirst())
                .isInstanceOf(ConsolidationArtifact.ConcernApplied.class);
    }

    @Test
    void appliesKeepWithCaveat() {
        String sgId = store.createSubgraph(
                new SubgraphInput("persons", "person", null), TENANT);
        String nodeId = store.addNode(NodeInput.of("GapEntity", sgId), TENANT);

        var finding = new InspectionFinding(
                FindingCategory.KNOWLEDGE_GAP, InspectionSeverity.MEDIUM,
                "Missing birth date", List.of(nodeId), "What is the birth date?",
                Map.of("entityName", "GapEntity"));
        var result = new RemediationResult(finding,
                RemediationOutcome.UNRESOLVABLE, 0, 0, "Cannot resolve");
        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        setConcernStatus(nodeId, ConcernStatus.ACCEPTED);

        phase.beginTick();
        phase.run(TENANT, List.of());

        var node = store.getNode(nodeId, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.property("caveat")).isPresent();
        assertThat(node.property("caveat").get()).contains("KNOWLEDGE_GAP");
    }

    @Test
    void skipsOpenConcerns() {
        String sgId = store.createSubgraph(
                new SubgraphInput("persons", "person", null), TENANT);
        String nodeId = store.addNode(NodeInput.of("Entity", sgId), TENANT);

        var finding = new InspectionFinding(
                FindingCategory.NOISE_NODE, InspectionSeverity.LOW,
                "Noise", List.of(nodeId), "Is X distinct?",
                Map.of("entityName", "Entity"));
        var result = new RemediationResult(finding,
                RemediationOutcome.REMOVAL_RECOMMENDED, 0, 0, "Flagged");
        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        phase.beginTick();
        phase.run(TENANT, List.of());

        assertThat(store.getNode(nodeId, TENANT)).isNotNull();
    }

    @Test
    void skipsStaleAcceptedConcerns() {
        var finding = new InspectionFinding(
                FindingCategory.NOISE_NODE, InspectionSeverity.LOW,
                "Noise", List.of("deleted-node-id"), "Is X distinct?",
                Map.of("entityName", "Deleted"));
        var result = new RemediationResult(finding,
                RemediationOutcome.REMOVAL_RECOMMENDED, 0, 0, "Flagged");
        writer.writeConcerns(List.of(result), TENANT, Instant.now());

        var concerns = writer.loadExistingConcerns(TENANT);
        var concernId = concerns.values().iterator().next().concernId();
        var nodes = store.search(MindMapQuery.of(TENANT, 100)
                .withType(SubgraphTypes.CONCERN_REGISTRY));
        for (var node : nodes) {
            if (node.name().equals("concern:" + concernId)) {
                store.updateNode(node.id(),
                        NodeUpdate.empty().withPropertiesToSet(
                                Map.of("status", "ACCEPTED")),
                        TENANT);
            }
        }

        phase.beginTick();
        phase.run(TENANT, List.of());

        var updatedConcerns = writer.loadExistingConcerns(TENANT);
        var updated = updatedConcerns.values().iterator().next();
        assertThat(updated.status()).isEqualTo(ConcernStatus.ACCEPTED);
    }

    @Test
    void producesArtifactEvenWithNoConcerns() {
        phase.beginTick();
        phase.run(TENANT, List.of());

        var artifacts = phase.artifacts();
        assertThat(artifacts).hasSize(1);
        var applied = (ConsolidationArtifact.ConcernApplied) artifacts.getFirst();
        assertThat(applied.applied()).isEqualTo(0);
        assertThat(applied.skipped()).isEqualTo(0);
    }

    private void setConcernStatus(String affectedNodeId, ConcernStatus status) {
        var concerns = writer.loadExistingConcerns(TENANT);
        for (var concern : concerns.values()) {
            if (concern.affectedEntityIds().contains(affectedNodeId)) {
                var nodes = store.search(MindMapQuery.of(TENANT, 100)
                        .withType(SubgraphTypes.CONCERN_REGISTRY));
                for (var node : nodes) {
                    if (node.name().equals("concern:" + concern.concernId())) {
                        store.updateNode(node.id(),
                                NodeUpdate.empty().withPropertiesToSet(
                                        Map.of("status", status.name())),
                                TENANT);
                    }
                }
            }
        }
    }
}
