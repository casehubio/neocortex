package io.casehub.neocortex.cognition.psyche.review;

import java.util.List;
import java.util.Objects;

public record QualityReport(
        List<DimensionGrade> dimensions,
        DimensionGrade crossCutting,
        GateResult gate,
        int iteration,
        String subjectName
) {
    public QualityReport {
        dimensions = List.copyOf(dimensions);
        Objects.requireNonNull(crossCutting, "crossCutting");
        Objects.requireNonNull(gate, "gate");
        Objects.requireNonNull(subjectName, "subjectName");
    }
}
