package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ImportQualityReport {

    public enum Severity { CRITICAL, WARNING, INFO }
    public enum Action { MERGED, RESOLVED, DEDUPED, REPORTED }
    public enum GateResult { PASS, WARN, BLOCK }

    public record Finding(
            String id,
            FindingCategory category,
            Severity severity,
            String phase,
            String description,
            Action action,
            Map<String, Object> detail
    ) {}

    private final List<Finding> findings = new ArrayList<>();

    public void addFinding(Finding finding) {
        findings.add(finding);
    }

    public List<Finding> findings() {
        return Collections.unmodifiableList(findings);
    }

    public List<Finding> findingsByCategory(FindingCategory category) {
        return findings.stream().filter(f -> f.category() == category).toList();
    }

    public GateResult gate() {
        if (findings.stream().anyMatch(f -> f.severity() == Severity.CRITICAL))
            return GateResult.BLOCK;
        if (findings.stream().anyMatch(f -> f.severity() == Severity.WARNING))
            return GateResult.WARN;
        return GateResult.PASS;
    }

    public String toJson() {
        try {
            return new ObjectMapper()
                    .enable(SerializationFeature.INDENT_OUTPUT)
                    .writeValueAsString(Map.of(
                            "format", "import-quality-report/v1",
                            "gate", gate().name(),
                            "findings", findings,
                            "summary", Map.of(
                                    "total", findings.size(),
                                    "critical", findings.stream().filter(f -> f.severity() == Severity.CRITICAL).count(),
                                    "warning", findings.stream().filter(f -> f.severity() == Severity.WARNING).count(),
                                    "info", findings.stream().filter(f -> f.severity() == Severity.INFO).count(),
                                    "autoFixed", findings.stream().filter(f -> f.action() != Action.REPORTED).count()
                            )));
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize quality report", e);
        }
    }
}
