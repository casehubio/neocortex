package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.inspection.FindingCategory;
import io.casehub.neocortex.cognition.inspection.InspectionFinding;
import io.casehub.neocortex.cognition.inspection.InspectionReport;
import io.casehub.neocortex.cognition.inspection.InspectionSeverity;
import io.casehub.neocortex.cognition.inspection.RemediationOutcome;
import io.casehub.neocortex.cognition.inspection.RemediationReport;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class QualityRemediationPhaseTest {

    private static final String TENANT = "test-tenant";

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private InMemoryMindMapStore store;
    private InMemoryMemoryStore memoryStore;
    private QualityInspectionPhase inspectionPhase;
    private QualityRemediationPhase phase;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        memoryStore = new InMemoryMemoryStore(principal);
        inspectionPhase = new QualityInspectionPhase(store, memoryStore,
                new QualityInspectionConfig(0.2, 0.3, 0.5, 50, 0.5, 2, 100));
        phase = new QualityRemediationPhase(inspectionPhase, store, null,
                new QualityRemediationConfig(20, InspectionSeverity.MEDIUM));
    }

    @Test
    void nameIsQualityRemediation() {
        assertThat(phase.name()).isEqualTo("quality-remediation");
    }

    @Test
    void noOpWithoutExtractor() {
        String sgId = store.createSubgraph(new SubgraphInput("persons", "person", null), TENANT);
        store.addNode(NodeInput.of("Orphan", sgId)
                .withConfidence(Confidence.inferred(0.1, Instant.now())), TENANT);

        phase.run(TENANT, List.of());
    }

    @Test
    void remediateReturnsEmptyReportForEmptyGraph() {
        var report = new InspectionReport(TENANT, Instant.now(), List.of(), Map.of(), null);
        RemediationReport result = phase.remediate(report, TENANT);

        assertThat(result.results()).isEmpty();
        assertThat(result.outcomeSummary()).isEmpty();
    }

    @Test
    void filtersOutInfoSeverityFindings() {
        var infoFinding = new InspectionFinding(
                FindingCategory.CONFIDENCE_CLUSTERING, InspectionSeverity.INFO,
                "clustering", List.of("n1"), "question?",
                Map.of("entityName", "test", "clusterSize", "5", "totalNodes", "10"));
        var medFinding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "orphan", List.of("n2"), "Who is X?",
                Map.of("entityName", "X", "subgraphType", "person", "subgraphId", "sg1"));
        var report = new InspectionReport(TENANT, Instant.now(),
                List.of(infoFinding, medFinding), Map.of(), null);

        RemediationReport result = phase.remediate(report, TENANT);

        assertThat(result.results()).hasSize(1);
        assertThat(result.results().getFirst().finding().severity())
                .isEqualTo(InspectionSeverity.MEDIUM);
    }

    @Test
    void promptIncludesFindingQuestionAndContext() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "Node 'Darwin' has no edges",
                List.of("node-1"),
                "Who is Darwin? What is their relationship to the subject?",
                Map.of("entityName", "Darwin", "subgraphType", "person"));

        String prompt = phase.buildRemediationPrompt(
                FindingCategory.ORPHANED_NODE, List.of(finding), TENANT);

        assertThat(prompt).contains("Darwin");
        assertThat(prompt).contains("Who is Darwin?");
        assertThat(prompt).contains("INFERRED");
        assertThat(prompt).contains("quality-remediation");
    }

    @Test
    void promptIncludesGraphNeighbourhood() {
        String sgId = store.createSubgraph(new SubgraphInput("persons", "person", null), TENANT);
        String darwinId = store.addNode(NodeInput.of("Darwin", sgId), TENANT);
        String beagleId = store.addNode(NodeInput.of("Beagle", sgId), TENANT);
        store.addEdge(EdgeInput.of(darwinId, beagleId, "sailed-on"), TENANT);

        var finding = new InspectionFinding(
                FindingCategory.WEAK_EDGE, InspectionSeverity.LOW,
                "Weak edge",
                List.of(darwinId),
                "Is the relationship supported?",
                Map.of("entityName", "Darwin", "edgeType", "sailed-on"));

        String prompt = phase.buildRemediationPrompt(
                FindingCategory.WEAK_EDGE, List.of(finding), TENANT);

        assertThat(prompt).contains("Beagle");
        assertThat(prompt).contains("sailed-on");
    }

    @Test
    void classifyOutcomeResolved() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "orphan", List.of("n1"), "q?", Map.of("entityName", "X"));

        var outcome = QualityRemediationPhase.classifyOutcome(
                finding, 1, 2, false);

        assertThat(outcome).isEqualTo(RemediationOutcome.RESOLVED);
    }

    @Test
    void classifyOutcomeUnresolvable() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "orphan", List.of("n1"), "q?", Map.of("entityName", "X"));

        var outcome = QualityRemediationPhase.classifyOutcome(
                finding, 0, 0, false);

        assertThat(outcome).isEqualTo(RemediationOutcome.UNRESOLVABLE);
    }

    @Test
    void classifyOutcomeRemovalRecommended() {
        var finding = new InspectionFinding(
                FindingCategory.NOISE_NODE, InspectionSeverity.LOW,
                "noise", List.of("n1"), "q?", Map.of("entityName", "X"));

        var outcome = QualityRemediationPhase.classifyOutcome(
                finding, 0, 0, true);

        assertThat(outcome).isEqualTo(RemediationOutcome.REMOVAL_RECOMMENDED);
    }

    @Test
    void producesRemediationCompletedArtifact() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "orphan", List.of("n1"), "q?", Map.of("entityName", "X"));
        var report = new InspectionReport(TENANT, Instant.now(),
                List.of(finding), Map.of(), null);

        phase.beginTick();
        phase.remediate(report, TENANT);

        var artifacts = phase.artifacts();
        assertThat(artifacts).hasSize(1);
        assertThat(artifacts.getFirst()).isInstanceOf(
                io.casehub.neocortex.mindmap.ConsolidationArtifact.RemediationCompleted.class);
    }

    @Test
    void factoryCreatesPhase() {
        var phase = InceptionConsolidationFactory.qualityRemediation(
                inspectionPhase, store, null);
        assertThat(phase).isNotNull();
        assertThat(phase.name()).isEqualTo("quality-remediation");
    }

}
