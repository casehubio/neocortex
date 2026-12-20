package io.casehub.neocortex.cognitive.tck;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The kit as it is on disk: the module directory {@code cognitive-tck/} with its entries ({@code GB-nnn.yaml}),
 * characters ({@code characters/}), results ({@code results.yaml}), raw replies ({@code data/}) and documents.
 * Loading reads everything once; nothing here judges what it reads ({@link KitChecks} does).
 *
 * <p>Two things the kit points to are still outside the module, in the repository it sits in: the protocol, whose
 * section numbers results cite, and the proof matrix. Paths in {@code results.yaml} are from the repository root,
 * because some early results have their replies under {@code docs/research/data/}.
 */
public final class Kit {

    public static final String MODULE = "cognitive-tck";
    public static final String PROTOCOL = "docs/research/2026-12-13-motive-system-protocol.md";
    public static final String MATRIX = "docs/research/proof-matrix.yaml";
    public static final String TABLE = "COGNITIVE-TCK.md", RESULTS = "results.yaml", DATA = "data";

    private static final Pattern ENTRY_FILE = Pattern.compile("GB-\\d+\\.yaml");
    private static final Pattern SECTION = Pattern.compile("^#{2,3} (\\d+(?:\\.\\d+)?)[. ]");

    private final Path dir;
    private final SortedMap<String, Entry> entries = new TreeMap<>();
    private final SortedMap<String, Person> characters = new TreeMap<>();
    private final List<Result> results;

    private Kit(Path dir) {
        this.dir = dir.toAbsolutePath().normalize();
        var yaml = new YAMLMapper();
        try {
            for (Path p : files(this.dir, ENTRY_FILE)) {
                var e = new Entry(yaml.readValue(p.toFile(), new TypeReference<Map<String, Object>>() {}));
                if (!(e.id() + ".yaml").equals(p.getFileName().toString())) {
                    throw new IllegalStateException(p.getFileName() + ": an entry's id is its file name, and this one's id is '" + e.id() + "'");
                }
                entries.put(e.id(), e);
            }
            for (Path p : files(this.dir.resolve("characters"), Pattern.compile(".+\\.yaml"))) {
                String name = p.getFileName().toString().replaceFirst("\\.yaml$", "");
                characters.put(name, new Person(yaml.readValue(p.toFile(), new TypeReference<Map<String, Object>>() {})));
            }
            Map<String, List<Map<String, Object>>> r = yaml.readValue(this.dir.resolve(RESULTS).toFile(), new TypeReference<>() {});
            results = r.get("results").stream().map(Result::new).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Path> files(Path dir, Pattern name) throws IOException {
        if (!Files.isDirectory(dir)) {return List.of();}
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(f -> name.matcher(f.getFileName().toString()).matches()).sorted().toList();
        }
    }

    /** The kit in {@code dir}, the module directory. */
    public static Kit open(Path dir) {return new Kit(dir);}

    /** The kit of this checkout: see {@link #locate()}. */
    public static Kit open() {return open(locate());}

    /**
     * The module directory: {@code -Dtck.dir} when given; otherwise the nearest directory at or above the working
     * directory that is the module ({@code ORIENTATION.md} beside {@code results.yaml}) or has it as
     * {@code cognitive-tck/}. So the kit is found from the module, from the repository root and from a sibling module.
     */
    public static Path locate() {
        String given = System.getProperty("tck.dir");
        if (given != null) {return Path.of(given).toAbsolutePath().normalize();}
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            if (isModule(p)) {return p;}
            if (isModule(p.resolve(MODULE))) {return p.resolve(MODULE);}
        }
        throw new IllegalStateException("no " + MODULE + " directory at or above " + Path.of("").toAbsolutePath() + "; give -Dtck.dir");
    }

    private static boolean isModule(Path p) {return Files.exists(p.resolve("ORIENTATION.md")) && Files.exists(p.resolve(RESULTS));}

    /** The module directory. */
    public Path dir() {return dir;}

    /** The repository root: what the paths in {@code results.yaml}, {@link #PROTOCOL} and {@link #MATRIX} are from. */
    public Path root() {return dir.getParent();}

    /** Entries by id, in id order. */
    public SortedMap<String, Entry> entries() {return Collections.unmodifiableSortedMap(entries);}

    public Entry entry(String id) {
        var e = entries.get(id);
        if (e == null) {throw new IllegalArgumentException("no entry " + id + "; the kit has " + entries.keySet());}
        return e;
    }

    /** Characters by file name (without {@code .yaml}). */
    public SortedMap<String, Person> characters() {return Collections.unmodifiableSortedMap(characters);}

    /** Every row of {@code results.yaml}, in the file's order. */
    public List<Result> results() {return results;}

    /** The rows for one cell, in the file's order: the last is the newest. */
    public List<Result> results(String entry, String arm, String model) {
        return results.stream().filter(r -> r.entry().equals(entry) && r.arm().equals(arm) && r.model().equals(model)).toList();
    }

    public String read(String document) {
        try {
            return Files.readString(dir.resolve(document), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The numbers of the protocol's sections and subsections ("46", "46.4"), in order. */
    public Set<String> protocolSections() {
        var out = new LinkedHashSet<String>();
        try {
            for (String line : Files.readAllLines(root().resolve(PROTOCOL), StandardCharsets.UTF_8)) {
                var m = SECTION.matcher(line);
                if (m.find()) {out.add(m.group(1));}
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    /** The rows of the proof matrix, as read. */
    public List<Map<String, Object>> matrixRows() {
        try {
            Map<String, List<Map<String, Object>>> doc = new YAMLMapper().readValue(root().resolve(MATRIX).toFile(), new TypeReference<>() {});
            return doc.get("rows");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ reading a YAML map

    /** {@code map[key]} as stripped text; empty when absent. */
    public static String text(Map<String, ?> map, String key) {return map.get(key) == null ? "" : String.valueOf(map.get(key)).strip();}

    /** {@code map[key]} as a list of texts; empty when absent. */
    public static List<String> list(Map<String, ?> map, String key) {
        return map.get(key) == null ? List.of() : ((List<?>) map.get(key)).stream().map(String::valueOf).toList();
    }
}
