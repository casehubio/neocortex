/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognition.character;

import java.util.List;
import java.util.stream.Collectors;

/** What {@link EmergentLint} found. Report-only findings (seeded memories) never make it unclean. */
public record LintReport(List<LintFinding> findings) {

    public LintReport {
        findings = List.copyOf(findings);
    }

    public static LintReport of(List<LintFinding> findings) {return new LintReport(findings);}

    /** The findings that count against a check: everything except report-only ones. */
    public List<LintFinding> blocking() {
        return findings.stream().filter(f -> !f.reportOnly()).toList();
    }

    public boolean isClean() {return blocking().isEmpty();}

    /** Throws {@link EmergentLintException} listing the blocking findings, if there are any. */
    public void assertClean() {
        if (!isClean()) {throw new EmergentLintException(this);}
    }

    public LintReport merge(LintReport other) {
        var all = new java.util.ArrayList<>(findings);
        all.addAll(other.findings);
        return new LintReport(all);
    }

    @Override
    public String toString() {
        if (findings.isEmpty()) {return "no findings";}
        return findings.stream().map(f -> "  " + f).collect(Collectors.joining("\n"));
    }
}
