package io.casehub.neocortex.cognition.psyche.review;

import java.util.List;
import java.util.stream.Collectors;

public final class GradeDerivation {

    private GradeDerivation() {}

    public static DimensionGrade derive(String dimension, List<Finding> findings) {
        if (findings.stream().anyMatch(f -> f.severity() == Severity.CRITICAL)) {
            return new DimensionGrade(dimension, Grade.CRITICAL, findings, summarize(findings));
        }
        long weakCount = findings.stream().filter(f -> f.severity() == Severity.WEAK).count();
        if (weakCount >= 2) {
            return new DimensionGrade(dimension, Grade.WEAK, findings, summarize(findings));
        }
        if (findings.isEmpty()) {
            return new DimensionGrade(dimension, Grade.STRONG, findings, "No issues found");
        }
        return new DimensionGrade(dimension, Grade.ADEQUATE, findings, summarize(findings));
    }

    private static String summarize(List<Finding> findings) {
        return findings.size() + " finding(s): " +
                findings.stream()
                        .map(Finding::description)
                        .limit(3)
                        .collect(Collectors.joining("; "));
    }
}
