package io.casehub.neocortex.mindmap.intelligence.consolidation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhaseOutcomeTest {

    @Test
    void zeroHasNoMutations() {
        assertThat(PhaseOutcome.ZERO.totalMutations()).isZero();
        assertThat(PhaseOutcome.ZERO.structuralMutations()).isZero();
    }

    @Test
    void totalMutationsSumsAllFields() {
        var outcome = new PhaseOutcome(1, 2, 3, 4, 5);
        assertThat(outcome.totalMutations()).isEqualTo(15);
    }

    @Test
    void structuralMutationsExcludesNodesUpdated() {
        var outcome = new PhaseOutcome(1, 200, 3, 4, 5);
        assertThat(outcome.structuralMutations()).isEqualTo(13);
        assertThat(outcome.totalMutations()).isEqualTo(213);
    }

    @Test
    void nodesUpdatedOnlyPassHasZeroStructuralMutations() {
        // SchemaDiscoveryPhase reports ~275 nodesUpdated per pass even when
        // values haven't changed (#1412). Convergence depends on structuralMutations
        // being zero for these update-only passes.
        var outcome = new PhaseOutcome(0, 275, 0, 0, 0);
        assertThat(outcome.structuralMutations()).isZero();
        assertThat(outcome.totalMutations()).isEqualTo(275);
    }

    @Test
    void plusCombinesOutcomes() {
        var a = new PhaseOutcome(1, 0, 2, 0, 0);
        var b = new PhaseOutcome(0, 3, 0, 1, 0);
        var sum = a.plus(b);
        assertThat(sum.nodesAdded()).isEqualTo(1);
        assertThat(sum.nodesUpdated()).isEqualTo(3);
        assertThat(sum.edgesAdded()).isEqualTo(2);
        assertThat(sum.nodesMerged()).isEqualTo(1);
        assertThat(sum.nodesRemoved()).isZero();
        assertThat(sum.totalMutations()).isEqualTo(7);
    }

    @Test
    void plusPreservesStructuralMutationInvariant() {
        var structural = new PhaseOutcome(5, 0, 3, 0, 0);
        var updateOnly = new PhaseOutcome(0, 100, 0, 0, 0);
        var combined = structural.plus(updateOnly);
        assertThat(combined.structuralMutations()).isEqualTo(8);
        assertThat(combined.totalMutations()).isEqualTo(108);
    }
}
