package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps {@code docs/research/STATUS.md} from rotting or getting lost. The file is the one place that says where
 * the needs-and-goals work stands; it is replaced when a result changes it, never added to.
 *
 * <p><b>What fails the build.</b>
 * <ul>
 *   <li>The file names, in backticks, a path that is not on disk or a class with no source file in the probe
 *       directories or the module {@code cognitive-tck}.</li>
 *   <li>A table row or a line cites a protocol section (in the "Protocol" column, or as "section N") that the
 *       protocol does not have.</li>
 *   <li>The protocol has a top-level section newer than the one the file says it covers ("Covers the motive
 *       protocol through section N"). Adding a protocol section therefore forces a look at this file.</li>
 *   <li>The file has no "Last revised" date, or is longer than {@link #MAX_LINES} lines.</li>
 *   <li>{@code CLAUDE.md} or {@code claude-md.yaml} no longer points to the file.</li>
 * </ul>
 *
 * <p>The test does not judge whether what the file says is right.
 */
class ResearchStatusTest {

    static final int MAX_LINES = 150;
    static final String STATUS = "docs/research/STATUS.md";
    static final String PROTOCOL = "docs/research/2026-12-13-motive-system-protocol.md";

    static Path root;
    static List<String> status;
    static Set<String> protocolSections;
    static int lastTopSection;

    @BeforeAll
    static void load() throws IOException {
        root = Path.of("").toAbsolutePath();
        while (root != null && !(Files.isDirectory(root.resolve("cognition-longitudinal"))
                && Files.exists(root.resolve("CLAUDE.md")))) {
            root = root.getParent();
        }
        assertThat(root).as("repository root").isNotNull();
        status = Files.readAllLines(root.resolve(STATUS), StandardCharsets.UTF_8);
        protocolSections = new LinkedHashSet<>();
        Pattern heading = Pattern.compile("^#{2,3} (\\d+(?:\\.\\d+)?)[. ]");
        for (String line : Files.readAllLines(root.resolve(PROTOCOL), StandardCharsets.UTF_8)) {
            Matcher m = heading.matcher(line);
            if (m.find()) {
                protocolSections.add(m.group(1));
                if (line.startsWith("## ")) {
                    lastTopSection = Math.max(lastTopSection, Integer.parseInt(m.group(1)));
                }
            }
        }
        assertThat(lastTopSection).as("top-level sections found in the protocol").isGreaterThan(0);
    }

    @Test
    void namesOnlyPathsAndClassesThatExist() throws IOException {
        Set<String> sources = new LinkedHashSet<>();
        try (Stream<Path> walk = Files.walk(root.resolve("cognition-longitudinal/src/test/java"))) {
            walk.filter(p -> p.toString().endsWith(".java"))
                    .forEach(p -> sources.add(p.getFileName().toString().replace(".java", "")));
        }
        for (String dir : List.of("cognition/src/main/java", "cognitive-tck/src")) {
            try (Stream<Path> walk = Files.walk(root.resolve(dir))) {
                walk.filter(p -> p.toString().endsWith(".java"))
                        .forEach(p -> sources.add(p.getFileName().toString().replace(".java", "")));
            }
        }
        List<String> missing = new ArrayList<>();
        Matcher m = Pattern.compile("`([^`]+)`").matcher(String.join("\n", status));
        while (m.find()) {
            String name = m.group(1);
            if (name.contains("/") || name.endsWith(".md") || name.endsWith(".yaml")) {
                if (!Files.exists(root.resolve(name))) {
                    missing.add(name);
                }
            } else if (name.matches("[A-Z][A-Za-z0-9]+")) {
                if (!sources.contains(name)) {
                    missing.add(name);
                }
            }
        }
        assertThat(missing).as("paths and classes named in " + STATUS + " that do not exist").isEmpty();
    }

    @Test
    void citesOnlyProtocolSectionsThatExist() {
        List<String> unknown = new ArrayList<>();
        Pattern number = Pattern.compile("\\d+(?:\\.\\d+)?");
        for (String line : status) {
            String cited = "";
            if (line.startsWith("|") && line.endsWith("|")) {
                String[] cells = line.split("\\|");
                String last = cells[cells.length - 1].trim();
                if (last.matches("[\\d., ]+")) {
                    cited = last;
                }
            }
            Matcher prose = Pattern.compile("section (\\d+(?:\\.\\d+)?)").matcher(line);
            while (prose.find()) {
                cited += " " + prose.group(1);
            }
            Matcher m = number.matcher(cited);
            while (m.find()) {
                if (!protocolSections.contains(m.group())) {
                    unknown.add(m.group());
                }
            }
        }
        assertThat(unknown).as("protocol sections cited in " + STATUS + " that the protocol does not have")
                .isEmpty();
    }

    @Test
    void coversTheNewestProtocolSection() {
        Matcher m = Pattern.compile("Covers the motive protocol through section (\\d+)\\.")
                .matcher(String.join("\n", status));
        assertThat(m.find()).as("'Covers the motive protocol through section N.' in " + STATUS).isTrue();
        assertThat(Integer.parseInt(m.group(1)))
                .as("the protocol has a newer section than " + STATUS + " covers: revise the status file "
                        + "(replace what changed, do not append) and move its section number and date")
                .isEqualTo(lastTopSection);
    }

    @Test
    void isDatedAndShort() {
        assertThat(status).as(STATUS + " has a 'Last revised: yyyy-mm-dd' line")
                .anyMatch(l -> l.matches("Last revised: \\d{4}-\\d{2}-\\d{2}\\..*"));
        assertThat(status.size()).as("lines in " + STATUS + " (it is replaced, not added to)")
                .isLessThanOrEqualTo(MAX_LINES);
    }

    @Test
    void isPointedToFromTheSessionInstructions() throws IOException {
        for (String file : List.of("CLAUDE.md", "claude-md.yaml")) {
            assertThat(Files.readString(root.resolve(file), StandardCharsets.UTF_8))
                    .as(file + " points to " + STATUS).contains(STATUS);
        }
    }
}
