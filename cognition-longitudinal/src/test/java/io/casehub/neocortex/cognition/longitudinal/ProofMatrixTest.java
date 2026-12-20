package io.casehub.neocortex.cognition.longitudinal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the proof matrix ({@code docs/research/proof-matrix.yaml}): one row per thing the needs-and-goals work has
 * to prove, how it is proved, what it rests on and where it stands. The matrix is what keeps the work to small steps
 * built on known successes.
 *
 * <p><b>What fails the build.</b>
 * <ul>
 *   <li>A row without {@code id}, {@code group}, {@code claim}, {@code how} or {@code status}; a repeated id; a
 *       {@code how} or {@code status} that is not one of the allowed words; a {@code depends_on} naming no row.</li>
 *   <li>A row with a result ({@code shown}, {@code not shown}, {@code unclear}, {@code measure failed}) without
 *       {@code numbers}, or without {@code evidence} naming protocol sections that exist.</li>
 *   <li>A row {@code ready} or {@code in progress} that rests on a row not {@code shown}: nothing is built on what
 *       has not held. A row {@code blocked} whose every dependency is shown (it is ready, say so).</li>
 *   <li>More than two rows {@code in progress}.</li>
 *   <li>A row not yet run that needs real-model calls and does not state how many ({@code calls}).</li>
 *   <li>{@code docs/research/PROOF-MATRIX.md} differing from the table generated from the matrix. Run this test with
 *       {@code -Dmatrix.write=true} to write it.</li>
 * </ul>
 *
 * <p>The test does not judge whether a status is right; it checks that each one comes with what it must record.
 */
class ProofMatrixTest {

    static final String MATRIX = "docs/research/proof-matrix.yaml", VIEW = "docs/research/PROOF-MATRIX.md";
    static final Set<String> RESULTS = Set.of("shown", "not shown", "unclear", "measure failed");
    static final Set<String> OPEN = Set.of("in progress", "ready", "blocked", "parked");
    static final Set<String> HOW = Set.of("scripted", "one-word", "passage", "derived", "reading");
    static final int MAX_IN_PROGRESS = 2;

    static Path root;
    static List<Map<String, Object>> rows;
    static Map<String, Map<String, Object>> byId = new LinkedHashMap<>();

    @BeforeAll
    static void load() throws IOException {
        ResearchStatusTest.load();
        root = ResearchStatusTest.root;
        Map<String, List<Map<String, Object>>> doc = new YAMLMapper().readValue(root.resolve(MATRIX).toFile(), new TypeReference<>() {});
        rows = doc.get("rows");
        for (var r : rows) {byId.put(String.valueOf(r.get("id")), r);}
    }

    static String s(Map<String, Object> r, String k) {return r.get(k) == null ? "" : String.valueOf(r.get(k)).strip();}

    @SuppressWarnings("unchecked")
    static List<String> list(Map<String, Object> r, String k) {
        return r.get(k) == null ? List.of() : ((List<Object>) r.get(k)).stream().map(String::valueOf).toList();
    }

    @Test
    void everyRowIsWellFormed() {
        var faults = new ArrayList<String>();
        assertThat(byId).as("ids are unique").hasSize(rows.size());
        for (var r : rows) {
            String id = s(r, "id");
            for (String k : List.of("id", "group", "claim", "how", "status")) {
                if (s(r, k).isEmpty()) {faults.add(id + ": no " + k);}
            }
            if (!HOW.contains(s(r, "how"))) {faults.add(id + ": how '" + s(r, "how") + "'");}
            if (!RESULTS.contains(s(r, "status")) && !OPEN.contains(s(r, "status"))) {faults.add(id + ": status '" + s(r, "status") + "'");}
            for (String d : list(r, "depends_on")) {
                if (!byId.containsKey(d)) {faults.add(id + ": depends on unknown row " + d);}
            }
        }
        assertThat(faults).isEmpty();
    }

    @Test
    void everyResultHasItsEvidence() {
        var faults = new ArrayList<String>();
        for (var r : rows) {
            if (!RESULTS.contains(s(r, "status"))) {continue;}
            String id = s(r, "id");
            if (s(r, "numbers").isEmpty()) {faults.add(id + ": a result without numbers");}
            if (list(r, "evidence").isEmpty()) {faults.add(id + ": a result without evidence");}
            for (String e : list(r, "evidence")) {
                if (!ResearchStatusTest.protocolSections.contains(e)) {faults.add(id + ": protocol has no section " + e);}
            }
        }
        assertThat(faults).isEmpty();
    }

    @Test
    void nothingIsBuiltOnWhatHasNotHeld() {
        var faults = new ArrayList<String>();
        int inProgress = 0;
        for (var r : rows) {
            String id = s(r, "id"), status = s(r, "status");
            var notShown = list(r, "depends_on").stream().filter(d -> byId.containsKey(d) && !"shown".equals(s(byId.get(d), "status"))).toList();
            if ((status.equals("ready") || status.equals("in progress")) && !notShown.isEmpty()) {
                faults.add(id + " is " + status + " but rests on " + notShown + ", not shown");
            }
            if (status.equals("blocked") && notShown.isEmpty()) {faults.add(id + " is blocked but everything it rests on is shown: it is ready");}
            if (status.equals("in progress")) {inProgress++;}
            if (OPEN.contains(status) && !status.equals("parked") && Set.of("one-word", "passage").contains(s(r, "how"))
                && !status.equals("blocked") && s(r, "calls").isEmpty()) {
                faults.add(id + ": a real-model row not yet run must state its calls");
            }
        }
        assertThat(faults).isEmpty();
        assertThat(inProgress).as("rows in progress at once").isLessThanOrEqualTo(MAX_IN_PROGRESS);
    }

    /** A row that ended as not shown or measure failed is written up among the dead ends, so it is not tried again unawares. */
    @Test
    void everyFailedRowIsAmongTheDeadEnds() throws IOException {
        String deadEnds = Files.readString(root.resolve("docs/research/cognitive-tck/DEAD-ENDS.md"), StandardCharsets.UTF_8);
        var missing = new ArrayList<String>();
        for (var r : rows) {
            if (Set.of("not shown", "measure failed").contains(s(r, "status")) && !deadEnds.matches("(?s).*\\brows? [A-Z0-9, ]*\\b" + s(r, "id") + "\\b.*")) {
                missing.add(s(r, "id"));
            }
        }
        assertThat(missing).as("rows not shown or measure failed that docs/research/cognitive-tck/DEAD-ENDS.md does not name").isEmpty();
    }

    /** Work that is ready is on the project's list, and the orientation page names every file a reader is sent to. */
    @Test
    void everyReadyRowIsOnTheTodoListAndTheOrientationNamesTheFiles() throws IOException {
        var dir = root.resolve("docs/research/cognitive-tck");
        String todo = Files.readString(dir.resolve("TODO.md"), StandardCharsets.UTF_8);
        var missing = new ArrayList<String>();
        for (var r : rows) {
            if (Set.of("ready", "in progress").contains(s(r, "status")) && !todo.contains("[" + s(r, "id") + "]")) {
                missing.add(s(r, "id"));
            }
        }
        assertThat(missing).as("matrix rows ready or in progress that docs/research/cognitive-tck/TODO.md does not list as [id]").isEmpty();
        String orientation = Files.readString(dir.resolve("ORIENTATION.md"), StandardCharsets.UTF_8);
        try (var files = Files.list(dir)) {
            var unnamed = files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".md") && !orientation.contains("`" + f + "`")).toList();
            assertThat(unnamed).as("markdown files in the cognitive TCK that ORIENTATION.md does not name").isEmpty();
        }
    }

    static String view() {
        var sb = new StringBuilder("# Proof matrix: needs and goals\n\n")
                .append("Generated from `").append(MATRIX).append("` by `ProofMatrixTest` (`-Dmatrix.write=true`). Do not edit by hand.\n")
                .append("What each status means, and the rule for reading the numbers, are at the top of that file.\n")
                .append("A row is built on only when it is shown.\n");
        var count = new LinkedHashMap<String, Integer>();
        rows.forEach(r -> count.merge(s(r, "status"), 1, Integer::sum));
        sb.append("\nRows: ").append(rows.size()).append(" (");
        sb.append(String.join(", ", count.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).toList())).append(").\n");
        String group = "";
        for (var r : rows) {
            if (!s(r, "group").equals(group)) {
                group = s(r, "group");
                sb.append("\n## ").append(group).append("\n\n| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |\n|---|---|---|---|---|---|---|\n");
            }
            String detail = RESULTS.contains(s(r, "status")) ? s(r, "numbers")
                    : (s(r, "calls").isEmpty() ? "" : s(r, "calls") + " calls. ") + s(r, "next");
            sb.append("| ").append(s(r, "id")).append(" | ").append(s(r, "claim")).append(" | ").append(s(r, "how")).append(" | ")
              .append(String.join(", ", list(r, "depends_on"))).append(" | **").append(s(r, "status")).append("** | ").append(detail)
              .append(" | ").append(String.join(", ", list(r, "evidence"))).append(" |\n");
        }
        return sb.toString();
    }

    @Test
    void theReadableTableMatchesTheMatrix() throws IOException {
        Path view = root.resolve(VIEW);
        if (Boolean.getBoolean("matrix.write")) {Files.writeString(view, view(), StandardCharsets.UTF_8);}
        assertThat(Files.exists(view)).as(VIEW + " exists (write it with -Dmatrix.write=true)").isTrue();
        assertThat(Files.readString(view, StandardCharsets.UTF_8)).as(VIEW + " is the table generated from " + MATRIX).isEqualTo(view());
    }
}
