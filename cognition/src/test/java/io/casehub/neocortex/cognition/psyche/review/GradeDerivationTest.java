package io.casehub.neocortex.cognition.psyche.review;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GradeDerivationTest {

    @Test
    void criticalFindingProducesCriticalGrade() {
        var findings = List.of(
                new Finding("test", Severity.CRITICAL, "broken", List.of("entity1"), null));
        var grade = GradeDerivation.derive("test", findings);
        assertThat(grade.grade()).isEqualTo(Grade.CRITICAL);
    }

    @Test
    void twoWeakFindingsProduceWeakGrade() {
        var findings = List.of(
                new Finding("test", Severity.WEAK, "thin A", List.of("a"), null),
                new Finding("test", Severity.WEAK, "thin B", List.of("b"), null));
        var grade = GradeDerivation.derive("test", findings);
        assertThat(grade.grade()).isEqualTo(Grade.WEAK);
    }

    @Test
    void singleWeakFindingProducesAdequateGrade() {
        var findings = List.of(
                new Finding("test", Severity.WEAK, "thin A", List.of("a"), null));
        var grade = GradeDerivation.derive("test", findings);
        assertThat(grade.grade()).isEqualTo(Grade.ADEQUATE);
    }

    @Test
    void onlyMinorFindingsProducesAdequateGrade() {
        var findings = List.of(
                new Finding("test", Severity.MINOR, "note", List.of(), null));
        var grade = GradeDerivation.derive("test", findings);
        assertThat(grade.grade()).isEqualTo(Grade.ADEQUATE);
    }

    @Test
    void noFindingsProducesStrongGrade() {
        var grade = GradeDerivation.derive("test", List.of());
        assertThat(grade.grade()).isEqualTo(Grade.STRONG);
    }

    @Test
    void gatePassesWhenNoCriticalAndAtMostOneWeak() {
        var grades = List.of(
                new DimensionGrade("d1", Grade.STRONG, List.of(), "good"),
                new DimensionGrade("d2", Grade.ADEQUATE, List.of(), "ok"),
                new DimensionGrade("d3", Grade.WEAK, List.of(), "thin"));
        var crossCutting = new DimensionGrade("cross", Grade.ADEQUATE, List.of(), "ok");
        var gate = GateResult.evaluate(grades, crossCutting);
        assertThat(gate.passed()).isTrue();
    }

    @Test
    void gateFailsWhenAnyCritical() {
        var grades = List.of(
                new DimensionGrade("d1", Grade.CRITICAL, List.of(), "broken"));
        var crossCutting = new DimensionGrade("cross", Grade.STRONG, List.of(), "ok");
        var gate = GateResult.evaluate(grades, crossCutting);
        assertThat(gate.passed()).isFalse();
    }

    @Test
    void gateFailsWhenTwoWeak() {
        var grades = List.of(
                new DimensionGrade("d1", Grade.WEAK, List.of(), "thin1"),
                new DimensionGrade("d2", Grade.WEAK, List.of(), "thin2"));
        var crossCutting = new DimensionGrade("cross", Grade.ADEQUATE, List.of(), "ok");
        var gate = GateResult.evaluate(grades, crossCutting);
        assertThat(gate.passed()).isFalse();
    }
}
