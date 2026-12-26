package io.casehub.neocortex.mindmap.intelligence.consolidation;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConvergenceResultTest {

    @Test
    void passResultReportsTotalMutations() {
        var outcome = new PhaseOutcome(5, 3, 10, 2, 1);
        var pass = new PassResult(0, outcome, Map.of("test", outcome), Instant.now());
        assertThat(pass.totalMutations()).isEqualTo(21);
    }

    @Test
    void convergedResultReportsTrue() {
        var pass0 = new PassResult(0, new PhaseOutcome(10, 0, 5, 0, 0), Map.of(), Instant.now());
        var pass1 = new PassResult(1, PhaseOutcome.ZERO, Map.of(), Instant.now());
        var result = new ConvergenceResult(List.of(pass0, pass1), true, 2, "threshold_reached");
        assertThat(result.converged()).isTrue();
        assertThat(result.totalPasses()).isEqualTo(2);
    }

    @Test
    void notConvergedWhenMaxPassesReached() {
        var pass = new PassResult(0, new PhaseOutcome(10, 0, 5, 0, 0), Map.of(), Instant.now());
        var result = new ConvergenceResult(List.of(pass), false, 1, "max_passes");
        assertThat(result.converged()).isFalse();
        assertThat(result.reason()).isEqualTo("max_passes");
    }

    @Test
    void convergenceUsesStructuralMutationsNotTotal() {
        // Pass 0: structural work (nodes added, edges added)
        var pass0 = new PassResult(0, new PhaseOutcome(10, 50, 5, 0, 0), Map.of(), Instant.now());
        // Pass 1: only nodesUpdated (e.g. SchemaDiscoveryPhase rewriting unchanged properties)
        var pass1 = new PassResult(1, new PhaseOutcome(0, 275, 0, 0, 0), Map.of(), Instant.now());

        // structuralMutations is the convergence signal, not totalMutations
        assertThat(pass1.totalMutations()).isEqualTo(275);
        assertThat(pass1.totalOutcome().structuralMutations()).isZero();

        var result = new ConvergenceResult(List.of(pass0, pass1), true, 2, "threshold_reached");
        assertThat(result.converged()).isTrue();
    }

    @Test
    void perPhaseOutcomeTracksStructuralContributions() {
        var schemaOutcome = new PhaseOutcome(0, 275, 0, 0, 0);
        var mergeOutcome = new PhaseOutcome(0, 0, 0, 3, 0);
        var perPhase = Map.of("schema-discovery", schemaOutcome, "merge-detection", mergeOutcome);
        var combined = schemaOutcome.plus(mergeOutcome);
        var pass = new PassResult(0, combined, perPhase, Instant.now());

        assertThat(pass.totalOutcome().structuralMutations()).isEqualTo(3);
        assertThat(perPhase.get("schema-discovery").structuralMutations()).isZero();
        assertThat(perPhase.get("merge-detection").structuralMutations()).isEqualTo(3);
    }
}
