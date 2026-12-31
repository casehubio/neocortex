package io.casehub.neocortex.cognitive.index;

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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the provenance register ({@code docs/research/provenance-register.yaml}) against the code. The rule it
 * enforces is in {@code CLAUDE.md}, "Provenance of Cognitive Rules and Constants".
 *
 * <p><b>What counts as a personality derivation term.</b> Two things, both mechanical:
 * <ol>
 *   <li>every {@code PROVENANCE(<key>)} comment in the main sources of the cognitive modules
 *       ({@code cognitive-api}, {@code cognitive-index}, {@code cognition}, {@code mindmap-intelligence},
 *       {@code caps-engine}) and of {@code memory-seeding} (the cold-start seeding path; read by path, there is no
 *       Maven dependency on it); the key is the text between the brackets, joined into one line when the comment
 *       wraps;</li>
 *   <li>every term id in the census of {@code CognitiveDerivationEngine}
 *       ({@code docs/research/2026-12-13-personality-terms-evidence-2.md}, section 3). An id with braces stands for
 *       one id per alternative; an id ending in {@code .*} stands for every register key with that prefix.</li>
 * </ol>
 *
 * <p><b>What fails the build.</b>
 * <ul>
 *   <li>A term of either kind without a register entry of the same key.</li>
 *   <li>A census term without a {@code PROVENANCE} comment in {@code CognitiveDerivationEngine}.</li>
 *   <li>A {@code PROVENANCE} comment whose stated label differs from the label in the register.</li>
 *   <li>An entry without {@code key}, {@code where}, {@code does} or {@code human_measure}; with a label that is
 *       not one of the seven; or without what its label must record (see {@link #missingForLabel}).</li>
 *   <li>An entry whose {@code where} ({@code Class#member}) names a class that is not on disk or a member that the
 *       class does not mention; or, unless it is {@code status: removed}, an entry that no {@code PROVENANCE}
 *       comment refers to.</li>
 *   <li>A removed entry without {@code proof} and {@code removed_on}.</li>
 * </ul>
 *
 * <p>The test does not judge whether a label is right. It only checks that every term has one and that the label
 * comes with what the rule says it must record.
 */
class ProvenanceRegisterTest {

    static final List<String> LABELS = List.of("published model", "published finding", "first principles",
            "own experiment", "contested", "unsourced", "engineering choice");
    static final List<String> SEEN = List.of("full text", "abstract", "record only", "not recorded");
    static final List<String> SEARCH_HOW = List.of("browser", "metadata only", "not searched");
    static final List<String> MODULES = List.of("cognitive-api", "cognitive-index", "cognition",
            "mindmap-intelligence", "caps-engine", "memory-seeding");
    static final String REGISTER = "docs/research/provenance-register.yaml";
    static final String VALUES = "cognition/src/main/resources/cognitive-values.yaml";
    static final String CENSUS = "docs/research/2026-12-13-personality-terms-evidence-2.md";
    static final String ENGINE = "CognitiveDerivationEngine";

    private static final Pattern MARKER = Pattern.compile("PROVENANCE\\(([^)]*)\\)(?=([^\\n]*(?:\\n[^\\n]*)?))");
    private static final Pattern COMMENT_WRAP = Pattern.compile("\\s*\\n\\s*(?://|\\*)\\s*");

    /** A {@code PROVENANCE} comment: its key, the label it states (or null), and where it is. */
    record Marker(String key, String label, String file) {}

    static Path root;
    static List<Map<String, Object>> entries;
    static Map<String, Map<String, Object>> byKey;
    static List<Marker> markers;

    @BeforeAll
    static void load() throws IOException {
        root = Path.of("").toAbsolutePath();
        while (root != null && !(Files.isDirectory(root.resolve("cognitive-index")) && Files.exists(root.resolve("CLAUDE.md")))) {
            root = root.getParent();
        }
        assertThat(root).as("repository root (a directory holding cognitive-index and CLAUDE.md)").isNotNull();
        Path register = root.resolve(REGISTER);
        assertThat(register).as("the provenance register named in CLAUDE.md").exists();
        entries = new YAMLMapper().readValue(register.toFile(), new TypeReference<>() {});
        assertThat(entries).as("register entries").isNotEmpty();
        byKey = new LinkedHashMap<>();
        List<String> duplicates = new ArrayList<>();
        for (Map<String, Object> e : entries) {
            if (byKey.put(String.valueOf(e.get("key")), e) != null) {duplicates.add(String.valueOf(e.get("key")));}
        }
        assertThat(duplicates).as("register keys that appear twice").isEmpty();
        markers = new ArrayList<>();
        for (String module : MODULES) {
            Path main = root.resolve(module).resolve("src/main/java");
            if (!Files.isDirectory(main)) {continue;}
            try (Stream<Path> files = Files.walk(main)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    markers.addAll(markersIn(Files.readString(file, StandardCharsets.UTF_8), root.relativize(file).toString()));
                }
            }
        }
        assertThat(markers).as("PROVENANCE comments found in " + MODULES).isNotEmpty();
    }

    static List<Marker> markersIn(String source, String file) {
        List<Marker> found = new ArrayList<>();
        Matcher m = MARKER.matcher(source);
        while (m.find()) {
            String key = COMMENT_WRAP.matcher(m.group(1)).replaceAll(" ").replaceAll("\\s+", " ").trim();
            String after = COMMENT_WRAP.matcher(m.group(2)).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
            if (after.startsWith(":")) {after = after.substring(1).trim();}
            String label = null;
            for (String candidate : LABELS) {
                if (after.startsWith(candidate)) {label = candidate;}
            }
            found.add(new Marker(key, label, file));
        }
        return found;
    }

    @Test
    void everyProvenanceCommentHasARegisterEntryWithTheSameLabel() {
        List<String> problems = new ArrayList<>();
        for (Marker marker : markers) {
            Map<String, Object> entry = byKey.get(marker.key());
            if (entry == null) {
                problems.add(marker.file() + ": PROVENANCE(" + marker.key() + ") has no register entry");
            } else if (marker.label() != null && !marker.label().equals(entry.get("label"))) {
                problems.add(marker.file() + ": PROVENANCE(" + marker.key() + ") says '" + marker.label()
                             + "', the register says '" + entry.get("label") + "'");
            }
        }
        assertThat(problems).as("PROVENANCE comments against " + REGISTER).isEmpty();
    }

    @Test
    void everyEntryRecordsWhatItsLabelRequires() {
        List<String> problems = new ArrayList<>();
        for (Map<String, Object> entry : entries) {
            String key = String.valueOf(entry.get("key"));
            for (String field : List.of("key", "where", "does", "human_measure")) {
                if (blank(entry.get(field))) {problems.add(key + ": no " + field);}
            }
            boolean removed = "removed".equals(entry.get("status"));
            if (entry.get("status") != null && !removed) {problems.add(key + ": status must be 'removed' or absent");}
            if (removed) {
                if (blank(entry.get("proof"))) {problems.add(key + ": removed without proof");}
                if (blank(entry.get("removed_on"))) {problems.add(key + ": removed without removed_on");}
                if (entry.get("label") == null) {continue;}
            }
            Object label = entry.get("label");
            if (!(label instanceof String name) || !LABELS.contains(name)) {
                problems.add(key + ": label '" + label + "' is not one of " + LABELS);
                continue;
            }
            for (String missing : missingForLabel(name, entry)) {problems.add(key + " (" + name + "): " + missing);}
        }
        assertThat(problems).as("incomplete entries in " + REGISTER).isEmpty();
    }

    /**
     * What each label must record, after the table in CLAUDE.md:
     * published model — citation, seen; published finding — citation, seen, direction_only;
     * first principles — argument; own experiment — experiment with id, model, n and date;
     * contested — at least two sides, each with finding, citation and seen;
     * unsourced — searched with what, how (browser, metadata only or not searched) and when;
     * engineering choice — reason.
     */
    static List<String> missingForLabel(String label, Map<String, Object> entry) {
        List<String> missing = new ArrayList<>();
        switch (label) {
            case "published model", "published finding" -> {
                if (blank(entry.get("citation"))) {missing.add("no citation");}
                if (!SEEN.contains(entry.get("seen"))) {missing.add("seen must be one of " + SEEN);}
                if (label.equals("published finding") && !(entry.get("direction_only") instanceof Boolean)) {
                    missing.add("direction_only must be true or false");
                }
            }
            case "first principles" -> {
                if (blank(entry.get("argument"))) {missing.add("no argument");}
            }
            case "own experiment" -> {
                if (entry.get("experiment") instanceof Map<?, ?> experiment) {
                    for (String field : List.of("id", "model", "n", "date")) {
                        if (blank(experiment.get(field))) {missing.add("experiment has no " + field);}
                    }
                } else {
                    missing.add("no experiment (id, model, n, date)");
                }
            }
            case "contested" -> {
                if (entry.get("sides") instanceof List<?> sides && sides.size() >= 2) {
                    for (Object side : sides) {
                        if (!(side instanceof Map<?, ?> s) || blank(s.get("finding")) || blank(s.get("citation"))
                            || !SEEN.contains(s.get("seen"))) {
                            missing.add("each side needs finding, citation and seen (one of " + SEEN + "): " + side);
                        }
                    }
                } else {
                    missing.add("needs at least two sides");
                }
            }
            case "unsourced" -> {
                if (entry.get("searched") instanceof Map<?, ?> searched) {
                    if (blank(searched.get("what"))) {missing.add("searched has no what");}
                    if (!SEARCH_HOW.contains(searched.get("how"))) {missing.add("searched.how must be one of " + SEARCH_HOW);}
                    if (blank(searched.get("when"))) {missing.add("searched has no when");}
                } else {
                    missing.add("no searched (what, how, when); 'not searched' must be said explicitly");
                }
            }
            case "engineering choice" -> {
                if (blank(entry.get("reason"))) {missing.add("no reason");}
            }
            default -> missing.add("unknown label");
        }
        return missing;
    }


/** A value the code loads from {@code cognitive-values.yaml} is the value, and carries the label, that the register records. */
    @Test
    void everyValueInTheValuesFileIsInTheRegister() throws IOException {
        Map<String, Map<String, Object>> values =
                new YAMLMapper().readValue(root.resolve(VALUES).toFile(), new TypeReference<>() {});
        assertThat(values).as(VALUES).isNotEmpty();
        List<String> problems = new ArrayList<>();
        values.forEach((key, held) -> {
            Map<String, Object> entry = byKey.get(key);
            if (entry == null) {
                problems.add(key + ": no register entry");
                return;
            }
            for (String field : List.of("label", "value")) {
                if (held.get(field) == null || !held.get(field).equals(entry.get(field))) {
                    problems.add(key + ": " + field + " is " + held.get(field) + ", the register says " + entry.get(field));
                }
            }
            if (blank(held.get("source"))) {problems.add(key + ": no source");}
        });
        assertThat(problems).as(VALUES + " against " + REGISTER).isEmpty();
    }
@Test
    void everyEntryPointsAtCodeThatExists() throws IOException {
        Set<String> marked = new LinkedHashSet<>();
        markers.forEach(m -> marked.add(m.key()));
        Map<String, Path> classFiles = new LinkedHashMap<>();
        // The checked modules come first, so that a class name used twice in the repository (GenerationConfig)
        // resolves to the class that carries the comment, whatever order the directory listing has.
        List<Path> moduleDirs = new ArrayList<>();
        MODULES.forEach(m -> moduleDirs.add(root.resolve(m)));
        try (Stream<Path> modules = Files.list(root)) {
            modules.sorted().filter(p -> !moduleDirs.contains(p)).forEach(moduleDirs::add);
        }
        {
            for (Path module : moduleDirs.stream().filter(p -> Files.isDirectory(p.resolve("src/main/java"))).toList()) {
                try (Stream<Path> files = Files.walk(module.resolve("src/main/java"))) {
                    files.filter(p -> p.toString().endsWith(".java"))
                         .forEach(p -> classFiles.putIfAbsent(p.getFileName().toString().replace(".java", ""), p));
                }
            }
        }
        List<String> problems = new ArrayList<>();
        for (Map<String, Object> entry : entries) {
            String key = String.valueOf(entry.get("key"));
            String where = String.valueOf(entry.get("where"));
            String[] parts = where.split("#", 2);
            Path file = classFiles.get(parts[0]);
            if (file == null) {
                problems.add(key + ": where '" + where + "' names a class that is not on disk");
            } else if (parts.length == 2 && !Files.readString(file, StandardCharsets.UTF_8).contains(parts[1])) {
                problems.add(key + ": " + parts[0] + " does not mention '" + parts[1] + "'");
            }
            if (!"removed".equals(entry.get("status")) && !marked.contains(key)) {
                problems.add(key + ": no PROVENANCE(" + key + ") comment in the main sources of " + MODULES);
            }
        }
        assertThat(problems).as("register entries against the code").isEmpty();
    }

    @Test
    void everyCensusTermOfTheDerivationEngineIsRegisteredAndMarked() throws IOException {
        Set<String> markedInEngine = new LinkedHashSet<>();
        markers.stream().filter(m -> m.file().endsWith(ENGINE + ".java")).forEach(m -> markedInEngine.add(m.key()));
        List<String> census = censusTermIds(Files.readString(root.resolve(CENSUS), StandardCharsets.UTF_8));
        assertThat(census).as("term ids read from section 3 of " + CENSUS).hasSizeGreaterThan(200);
        List<String> problems = new ArrayList<>();
        for (String id : census) {
            if (id.endsWith(".*")) {
                String prefix = id.substring(0, id.length() - 1);
                if (byKey.keySet().stream().noneMatch(k -> k.startsWith(prefix))) {problems.add(id + ": no register entry with this prefix");}
                if (markedInEngine.stream().noneMatch(k -> k.startsWith(prefix))) {problems.add(id + ": no PROVENANCE comment with this prefix in " + ENGINE);}
                continue;
            }
            if (!byKey.containsKey(id)) {problems.add(id + ": census term without a register entry");}
            if (!markedInEngine.contains(id)) {problems.add(id + ": census term without a PROVENANCE comment in " + ENGINE);}
        }
        assertThat(problems).as("census terms against " + REGISTER + " and " + ENGINE).isEmpty();
    }

    /** Term ids in the first column of the section-3 table; {@code a.{x,y}.b} becomes {@code a.x.b} and {@code a.y.b}. */
    static List<String> censusTermIds(String note) {
        int from = note.indexOf("\n## 3. ");
        int to = note.indexOf("\n## 4. ");
        assertThat(from).as("section 3 of the census note").isGreaterThanOrEqualTo(0);
        assertThat(to).as("section 4 of the census note").isGreaterThan(from);
        List<String> ids = new ArrayList<>();
        Matcher row = Pattern.compile("(?m)^\\| `([^`]+)` \\|").matcher(note.substring(from, to));
        while (row.find()) {
            String id = row.group(1);
            Matcher braces = Pattern.compile("\\{([^}]*)}").matcher(id);
            if (braces.find()) {
                for (String alternative : braces.group(1).split(",")) {
                    ids.add(id.substring(0, braces.start()) + alternative.trim() + id.substring(braces.end()));
                }
            } else {
                ids.add(id);
            }
        }
        return ids;
    }

    private static boolean blank(Object value) {
        return value == null || value.toString().isBlank();
    }
}
