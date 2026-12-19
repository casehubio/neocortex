package io.casehub.neocortex.cognition.psyche.review;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FindingParserTest {

    @Test
    void parsesJsonArrayOfFindings() {
        var json = """
                [
                  {"severity": "CRITICAL", "description": "Orphan node X",
                   "affectedEntities": ["X"], "suggestedFix": "Add edge to Y"},
                  {"severity": "MINOR", "description": "Low confidence",
                   "affectedEntities": ["Z"], "suggestedFix": null}
                ]
                """;
        var findings = FindingParser.parse(json, "graph-structure");
        assertThat(findings).hasSize(2);
        assertThat(findings.get(0).severity()).isEqualTo(Severity.CRITICAL);
        assertThat(findings.get(0).dimension()).isEqualTo("graph-structure");
        assertThat(findings.get(0).affectedEntities()).containsExactly("X");
        assertThat(findings.get(1).severity()).isEqualTo(Severity.MINOR);
    }

    @Test
    void handlesEmptyArray() {
        var findings = FindingParser.parse("[]", "test");
        assertThat(findings).isEmpty();
    }

    @Test
    void handlesMalformedJsonGracefully() {
        var findings = FindingParser.parse("not json", "test");
        assertThat(findings).isEmpty();
    }

    @Test
    void handlesUnknownSeverityGracefully() {
        var json = """
                [{"severity": "UNKNOWN", "description": "test", "affectedEntities": []}]
                """;
        var findings = FindingParser.parse(json, "test");
        assertThat(findings).hasSize(1);
        assertThat(findings.get(0).severity()).isEqualTo(Severity.MINOR);
    }
}
